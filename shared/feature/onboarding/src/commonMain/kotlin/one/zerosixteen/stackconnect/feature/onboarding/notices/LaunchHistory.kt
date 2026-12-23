package one.zerosixteen.stackconnect.feature.onboarding.notices

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import kotlin.time.Clock
import kotlin.time.Instant

/** @param count the launches with a screen so far, this one included */
data class Launch(val count: Int, val firstSeenAt: Instant)

/** Counts the launches that the user saw. One in the background, as for a push, never asks. */
class LaunchHistory(private val preferences: PreferenceStore, private val clock: Clock) {
    private val lock = Mutex()
    private var current: Launch? = null

    /** The first call of the process counts it. Call it once the app is on screen. */
    suspend fun current(): Launch = lock.withLock {
        current ?: count().also { current = it }
    }

    private suspend fun count(): Launch {
        preferences.update(PreferenceKeys.reviewPromptLaunchCount) { it + 1 }
        val now = clock.now().toEpochMilliseconds()
        preferences.update(PreferenceKeys.supportSheetsFirstSeenAt) { if (it == 0L) now else it }
        return Launch(
            preferences.get(PreferenceKeys.reviewPromptLaunchCount),
            Instant.fromEpochMilliseconds(preferences.get(PreferenceKeys.supportSheetsFirstSeenAt)),
        )
    }
}
