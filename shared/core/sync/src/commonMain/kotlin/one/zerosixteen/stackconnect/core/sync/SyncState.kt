package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.time.Duration
import kotlin.time.Instant

/** [LIGHTWEIGHT] is the background one: it asks for less and tells the user what changed. */
enum class SyncMode { FULL, LIGHTWEIGHT }

/** With a [timeout] the sync keeps what finished in time and leaves the rest to the next one. */
data class SyncRequest(
    val mode: SyncMode = SyncMode.FULL,
    val trigger: SyncTrigger = if (mode == SyncMode.LIGHTWEIGHT) SyncTrigger.BACKGROUND else SyncTrigger.FOREGROUND,
    val screen: AnalyticsScreen? = if (mode == SyncMode.LIGHTWEIGHT) null else AnalyticsScreen.HOME,
    val timeout: Duration? = null,
)

/** What the sync is doing and how the last one ended. The counts of [lastRun] are about store accounts only. */
data class SyncState(
    val isSyncing: Boolean = false,
    val accountsInProgress: Set<String> = emptySet(),
    val providers: Map<String, ProviderType> = emptyMap(),
    val lastSyncedAt: Instant? = null,
    val lastRun: LastRun? = null,
    val accountCount: Int = 0,
    val completedAccountCount: Int = 0,
) {
    /** From 0 to 1. */
    val progress: Float get() = if (accountCount == 0) 0f else (completedAccountCount.toFloat() / accountCount).coerceAtMost(1f)

    val inProgressCounts: Map<ProviderType, Int> get() = accountsInProgress.mapNotNull(providers::get).groupingBy { it }.eachCount()

    /** [error] is about the sync itself; the failure of one account is in its `SyncMetadata`. */
    data class LastRun(
        val mode: SyncMode,
        val accountCount: Int = 0,
        val failedAccountCount: Int = 0,
        val unfinishedAccountCount: Int = 0,
        val hasTimedOut: Boolean = false,
        val errorCategory: AnalyticsErrorCategory? = null,
        val error: AppError? = null,
    ) {
        val hasSucceeded: Boolean get() = error == null && failedAccountCount == 0 && !hasTimedOut

        val syncedAccountCount: Int get() = (accountCount - failedAccountCount - unfinishedAccountCount).coerceAtLeast(0)
    }
}
