package one.zerosixteen.stackconnect.feature.firebase.history

import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigHistory
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigSource
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import java.util.concurrent.ConcurrentHashMap

/** @param versions newest first, `null` until they are read. */
data class VersionList(val versions: List<RemoteConfigVersionInfo>? = null, val nextPage: String? = null) {
    val current: String? get() = versions?.firstOrNull()?.number
}

/** The published versions of the projects, shared by the screens of the history. Nothing is stored. */
class RemoteConfigVersions(private val connections: AccountConnections, private val scope: CoroutineScope) {
    private class Project {
        val list = MutableStateFlow(VersionList())
        val lock = Mutex()
        var source: RemoteConfigSource? = null
        var history: RemoteConfigHistory? = null
    }

    private val projects = ConcurrentHashMap<String, Project>()

    private fun project(accountId: String, projectId: String): Project = projects.computeIfAbsent("$accountId/$projectId") { Project() }

    private suspend fun history(accountId: String, projectId: String): RemoteConfigHistory {
        val project = project(accountId, projectId)
        val source = connections.firebase(accountId).getOrThrow()
        // A new connection comes with new credentials.
        project.history?.takeIf { project.source === source }?.let { return it }
        return RemoteConfigHistory(source, projectId).also {
            project.source = source
            project.history = it
        }
    }

    fun observe(accountId: String, projectId: String): StateFlow<VersionList> = project(accountId, projectId).list.asStateFlow()

    suspend fun refresh(accountId: String, projectId: String): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            val page = history(accountId, projectId).versions().getOrThrow()
            project.list.value = VersionList(page.versions, page.nextPageToken)
        }
    }

    /** [refresh] for a screen that closes at once: it goes on without it. */
    fun reload(accountId: String, projectId: String) {
        val _ = scope.launch { refresh(accountId, projectId) }
    }

    suspend fun loadMore(accountId: String, projectId: String): Outcome<Unit> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock { if (project.list.value.versions != null) readNext(accountId, projectId, project) }
    }

    /** `false` when there is no other page. */
    private suspend fun readNext(accountId: String, projectId: String, project: Project): Boolean {
        val list = project.list.value
        if (list.versions != null && list.nextPage == null) return false
        val page = history(accountId, projectId).versions(list.nextPage).getOrThrow()
        project.list.value = VersionList((list.versions.orEmpty() + page.versions).distinctBy { it.number }, page.nextPageToken)
        return true
    }

    /** The version with this number, reading older pages until it shows up. Firebase drops the old ones. */
    suspend fun find(accountId: String, projectId: String, number: String): Outcome<RemoteConfigVersionInfo> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            var found: RemoteConfigVersionInfo?
            do {
                found = project.list.value.versions
                    ?.firstOrNull { it.number == number }
            } while (found == null && readNext(accountId, projectId, project))
            found ?: throw AppError.Refused(Reason.VERSION_EXPIRED)
        }
    }

    /** The one published before [number]. Not always number minus one: Firebase drops versions. `null` when it was the first kept. */
    suspend fun before(accountId: String, projectId: String, number: String): Outcome<RemoteConfigVersionInfo?> = storageOutcome {
        val project = project(accountId, projectId)
        project.lock.withLock {
            fun next() = project.list.value.versions
                .orEmpty()
                .let { all -> all.getOrNull(all.indexOfFirst { it.number == number } + 1) }
            if (next() == null) {
                val _ = readNext(accountId, projectId, project)
            }
            next()
        }
    }

    suspend fun snapshot(accountId: String, projectId: String, number: String): Outcome<RemoteConfigSnapshotInfo> = storageOutcome {
        val version = find(accountId, projectId, number).getOrThrow()
        history(accountId, projectId).snapshot(version).getOrThrow()
    }
}
