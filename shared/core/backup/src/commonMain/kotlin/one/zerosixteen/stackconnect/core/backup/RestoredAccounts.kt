package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The accounts that came from a backup in the last days, for their "From backup" badge. */
class RestoredAccounts(private val preferences: PreferenceStore, private val clock: Clock) {
    val recentIds: Flow<Set<String>> = preferences.observe(PreferenceKeys.backupRestoredAccounts).map { stored ->
        val now = clock.now()
        stored.mapNotNullTo(mutableSetOf()) { entry -> entry.accountId.takeIf { entry.isRecent(now) } }
    }

    internal suspend fun record(accountId: String) {
        val now = clock.now()
        preferences.update(PreferenceKeys.backupRestoredAccounts) { stored ->
            stored.filterTo(mutableSetOf()) { it.isRecent(now) && it.accountId != accountId } + "$accountId=${now.toEpochMilliseconds()}"
        }
    }

    private val String.accountId: String get() = substringBeforeLast('=')

    private fun String.isRecent(now: Instant): Boolean {
        val date = substringAfterLast('=').toLongOrNull()?.let(Instant::fromEpochMilliseconds) ?: return false
        return now - date in 0.days..<BADGE_DAYS
    }

    private companion object {
        val BADGE_DAYS = 7.days
    }
}
