package one.zerosixteen.stackconnect.core.push.live

import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.AppStoreDao
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.push.hooks.PushHookStore
import one.zerosixteen.stackconnect.core.push.messages.child
import one.zerosixteen.stackconnect.core.push.messages.text
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The last message about something followed, and what the user did with its notification. */
@Serializable
internal data class LiveRecord(
    val key: String,
    val category: String,
    val attempt: Int,
    val seq: Long,
    val payload: JsonObject,
    val updatedAt: Long,
    val isFinal: Boolean = false,
    /** The user swiped it away, or it was taken away: it does not come back. */
    val isDismissed: Boolean = false,
    val isStale: Boolean = false,
    val submitting: CodeDeploymentDecision? = null,
) {
    companion object {
        val type = CacheType("PushLiveRecord", serializer())
    }
}

/**
 * The notifications that follow a CI run or the review of an app until its end. The push service starts, changes and ends
 * them; the app only draws what the last message says.
 */
class LiveNotifications(
    private val notifier: LiveNotifier,
    private val caches: CacheStore,
    private val hooks: PushHookStore,
    private val appStore: AppStoreDao,
    private val clock: Clock,
) {
    private val log = StackLog.tag("PushLive")
    private val changes = Mutex()

    suspend fun onMessage(category: String, payload: JsonObject) = changes.withLock {
        val message = LiveMessage.of(payload) ?: return@withLock log.w { "A live message without a key" }
        val known = caches.find(LiveRecord.type, cacheId(message.key))
        val news = known?.newsOf(message) ?: News.FIRST
        if (news == News.LATE) return@withLock log.d { "A live message came too late" }
        val isShown = isShown(message, news, isOnScreen = known?.isDismissed == false)
        val record = LiveRecord(
            key = message.key,
            category = category,
            attempt = message.attempt,
            seq = message.seq,
            payload = payload,
            updatedAt = clock.now().toEpochMilliseconds(),
            isFinal = message.isEnd,
            isDismissed = !isShown,
        )
        if (news == News.NEW_ATTEMPT || !isShown) notifier.cancel(message.key)
        if (isShown && !draw(record)) return@withLock log.w { "A live message this version cannot show" }
        save(record)
        if (isShown && !message.isEnd) message.staleAt?.let { notifier.scheduleStale(message.key, it) }
        forgetOld()
    }

    /** The end of something that never showed is no news. A run started again is, whatever the user did with the one before. */
    private fun isShown(message: LiveMessage, news: News, isOnScreen: Boolean): Boolean = when {
        message.dismisses -> false
        news == News.UPDATE -> isOnScreen
        else -> !message.isEnd
    }

    private enum class News { FIRST, NEW_ATTEMPT, UPDATE, LATE }

    private fun LiveRecord.newsOf(message: LiveMessage): News = when {
        message.attempt > attempt -> News.NEW_ATTEMPT
        message.attempt < attempt || message.seq <= seq -> News.LATE
        else -> News.UPDATE
    }

    /** The user took it away. */
    suspend fun onDismissed(key: String) = change(key, redraws = false) { it.copy(isDismissed = true) }

    /** Nothing was heard of it for too long. A message that came meanwhile has moved the time on. */
    suspend fun onStale(key: String) = change(key) { record ->
        val staleAt = record.payload.instant("staleAt")
        record.takeIf { !it.isFinal && !it.isStale && staleAt != null && staleAt <= clock.now() }?.copy(isStale = true)
    }

    /** Shows that an answer is on its way. */
    suspend fun onSubmitting(key: String, decision: CodeDeploymentDecision) = change(key) { it.copy(submitting = decision) }

    /** The answer did not go through: the buttons again, unless the push service told more meanwhile. */
    suspend fun onNotSubmitted(key: String) = change(key) { record ->
        record.takeIf { it.submitting != null }?.copy(submitting = null)
    }

    /** The CI runs with a notification that still go on: `account|repository|run`. */
    suspend fun followedRuns(): Set<String> = all()
        .filter { it.category == CI_RUN && !it.isFinal && !it.isDismissed }
        .map { it.key }
        .toSet()

    /** @param accountId `null` for every account */
    suspend fun endAll(accountId: String? = null) = changes.withLock {
        all().filter { accountId == null || accountOf(it) == accountId }.forEach {
            notifier.cancel(it.key)
            caches.delete(LiveRecord.type, cacheId(it.key))
        }
    }

    private suspend fun change(key: String, redraws: Boolean = true, block: (LiveRecord) -> LiveRecord?) = changes.withLock {
        val record = caches.find(LiveRecord.type, cacheId(key))?.takeIf { !it.isDismissed } ?: return@withLock
        val changed = block(record) ?: return@withLock
        save(changed)
        if (redraws) {
            val _ = draw(changed)
        }
    }

    private suspend fun draw(record: LiveRecord): Boolean {
        val now = clock.now()
        val notification = if (record.category == APP_REVIEW) {
            ReviewPresentation.of(record.payload)?.notification(record.key, reviewedApp(record.payload), now)
        } else {
            RunPresentation.of(record.payload)?.notification(record.key, record.isStale, record.submitting, now)
        } ?: return false
        notifier.show(notification)
        return true
    }

    private suspend fun reviewedApp(payload: JsonObject): ReviewedApp? {
        val attributes = payload.child("attributes") ?: return null
        val hook = attributes.text("hookId")?.let { hooks.find(it) } ?: return null
        val app = hook.apps.firstOrNull() ?: return null
        val versionId = attributes.text("versionId")
        val version = appStore
            .versions(hook.accountId, app.appId)
            .map { it.toModel() }
            .find { it.id == versionId }
            ?.versionString
        return ReviewedApp(hook.accountId, app.appId, app.name, version)
    }

    private suspend fun accountOf(record: LiveRecord): String? {
        val attributes = record.payload.child("attributes") ?: return null
        return attributes.text("accountId") ?: attributes.text("hookId")?.let { hooks.find(it) }?.accountId
    }

    private suspend fun save(record: LiveRecord) {
        val _ = caches.save(LiveRecord.type, cacheId(record.key), record, accountId = null)
    }

    private suspend fun all(): List<LiveRecord> = caches.observeAll(LiveRecord.type).first()

    /** Kept for a while after the end: a late message must not bring the notification back. */
    private suspend fun forgetOld() {
        val now = clock.now()
        all().forEach {
            val age = now - Instant.fromEpochMilliseconds(it.updatedAt)
            if (age > (if (it.isFinal) KEPT_ENDED else KEPT_OPEN)) caches.delete(LiveRecord.type, cacheId(it.key))
        }
    }

    private fun cacheId(key: String) = "push.live.$key"

    companion object {
        const val CI_RUN = "ci_run"
        const val APP_REVIEW = "app_review"
        private val KEPT_ENDED = 2.days

        /** A review can take long. */
        private val KEPT_OPEN = 30.days
    }
}
