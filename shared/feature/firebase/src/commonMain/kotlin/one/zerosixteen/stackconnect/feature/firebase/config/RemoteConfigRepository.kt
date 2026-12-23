package one.zerosixteen.stackconnect.feature.firebase.config

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraft
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigSource
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import java.util.concurrent.ConcurrentHashMap

/**
 * The Remote Config of the projects while they are edited. The screens of a project share its draft, which is also stored:
 * Android may close the app before the user publishes.
 */
class RemoteConfigRepository(
    private val connections: AccountConnections,
    private val caches: CacheStore,
    private val scope: CoroutineScope,
) {
    /** @property lock one call to Google at a time. Editing goes on meanwhile. */
    private class Project(val accountId: String, val projectId: String) {
        val edit = MutableStateFlow<RemoteConfigEdit?>(null)
        val lock = Mutex()
        val storing = Mutex()
        val cacheId = draftId(accountId, projectId)
    }

    private val projects = ConcurrentHashMap<String, Project>()

    private fun project(accountId: String, projectId: String): Project =
        projects.computeIfAbsent("$accountId/$projectId") { Project(accountId, projectId) }

    /** `null` until it is read. */
    fun observe(accountId: String, projectId: String): StateFlow<RemoteConfigEdit?> = project(accountId, projectId).edit.asStateFlow()

    /** Makes sure there is something to edit: what is open, the draft of before or, without both, what Google has. */
    suspend fun open(accountId: String, projectId: String): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock { if (!restore(project)) read(project) }
    }

    /** Reads what is published now. Pending changes are put on top of it. */
    suspend fun refresh(accountId: String, projectId: String): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            val _ = restore(project)
            read(project)
        }
    }

    private suspend fun restore(project: Project): Boolean {
        if (project.edit.value != null) return true
        project.edit.value = caches.find(draftCache, project.cacheId)?.toEdit() ?: return false
        return true
    }

    private suspend fun read(project: Project) {
        val latest = source(project).template(project.projectId).getOrThrow()
        project.edit.update { it?.onTopOf(latest) ?: RemoteConfigEdit(latest) }
        store(project)
    }

    private suspend fun source(project: Project): RemoteConfigSource = connections.firebase(project.accountId).getOrThrow()

    /** Changes the draft. Nothing reaches Google. */
    fun edit(accountId: String, projectId: String, change: (RemoteConfigDraft) -> RemoteConfigDraft) {
        val project = project(accountId, projectId)
        project.edit.update { edit -> edit?.let { RemoteConfigEdit(it.published, change(it.draft)) } }
        val _ = scope.launch { store(project) }
    }

    /** Throws the pending changes away. */
    fun discard(accountId: String, projectId: String) {
        val project = project(accountId, projectId)
        project.edit.update { edit -> edit?.let { RemoteConfigEdit(it.published) } }
        val _ = scope.launch { store(project) }
    }

    private suspend fun store(project: Project) = project.storing.withLock {
        val edit = project.edit.value
        if (edit == null || edit.pending.isEmpty) {
            caches.delete(draftCache, project.cacheId)
        } else {
            val _ = caches.save(draftCache, project.cacheId, StoredDraft(edit), project.accountId)
        }
    }

    /**
     * Publishes the draft. What is edited while it runs stays pending. When the answer gets lost the template is read again:
     * if it says what was sent, it was published; if not, the result stays unknown.
     */
    suspend fun publish(accountId: String, projectId: String): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            val sent = project.edit.value?.takeIf { it.canPublish } ?: throw AppError.Refused(Reason.CHANGED_ELSEWHERE)
            val source = source(project)
            val outcome = source.publish(projectId, sent.draft.toTemplate(sent.published.template), sent.published.etag)
            val published = outcome.orFound(source, projectId) { latest ->
                latest.etag != sent.published.etag && RemoteConfigDraft(latest.template).pendingChanges(sent.draft).isEmpty
            }
            project.edit.update { edit -> (edit ?: sent).onTopOf(published, base = sent.draft) }
            store(project)
        }
    }

    /**
     * Publishes one condition at once, on top of what Google has now. The pending changes are not published with it.
     *
     * @param originalName `null` for a new one.
     */
    suspend fun saveCondition(
        accountId: String,
        projectId: String,
        originalName: String?,
        condition: RemoteConfigConditionInfo,
    ): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            val before = project.edit.value ?: throw AppError.NotFound()
            val source = source(project)
            // A copy that was not published yet is new for Google.
            val replaced = originalName?.takeIf { name -> before.publishedDraft.conditions.any { it.name == name } }
            val outcome = if (replaced != null) {
                source.replaceCondition(projectId, replaced, condition)
            } else {
                source.addCondition(projectId, condition)
            }
            val published = outcome.orFound(source, projectId) { latest -> latest.template.conditions.any { it.says(condition) } }
            val base = before.publishedDraft.withCondition(replaced, condition)
            project.edit.update { edit ->
                val current = edit ?: before
                current.copy(draft = current.draft.withCondition(originalName, condition)).onTopOf(published, base)
            }
            store(project)
        }
    }

    /** What was published, also when only its answer got lost. */
    private suspend fun Outcome<RemoteConfigRevision>.orFound(
        source: RemoteConfigSource,
        projectId: String,
        isDone: (RemoteConfigRevision) -> Boolean,
    ): RemoteConfigRevision {
        val error = errorOrNull() ?: return getOrThrow()
        if (!error.isUncertain) throw error
        return source.template(projectId).getOrNull()?.takeIf(isDone) ?: throw AppError.Refused(Reason.RESULT_UNKNOWN)
    }

    internal companion object {
        val draftCache = CacheType<StoredDraft>("FirebaseRemoteConfigDraft", serializer())

        fun draftId(accountId: String, projectId: String) = "firebase-remoteconfig-draft.$accountId.$projectId"
    }
}
