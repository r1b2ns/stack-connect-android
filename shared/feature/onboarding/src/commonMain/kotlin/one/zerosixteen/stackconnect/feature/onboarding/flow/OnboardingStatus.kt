package one.zerosixteen.stackconnect.feature.onboarding.flow

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotesStatus
import kotlin.concurrent.Volatile

/** Whether the onboarding is still to do, and what it leaves behind. */
class OnboardingStatus(private val preferences: PreferenceStore, private val releaseNotes: ReleaseNotesStatus) {
    /** Another number after each "Delete All Accounts", which starts the onboarding over. */
    @Volatile
    internal var resets = 0
        private set

    val changes: Flow<Unit> = preferences.observe(PreferenceKeys.hasSeenWelcome).map { }

    suspend fun isDue(): Boolean = !preferences.get(PreferenceKeys.hasSeenWelcome)

    /** A new user has nothing to compare: the notes of this version count as seen. */
    internal suspend fun complete() {
        preferences.remove(PreferenceKeys.onboardingSession)
        preferences.remove(PreferenceKeys.onboardingImportedBackup)
        preferences.set(PreferenceKeys.pushUpdatePromptShown, true)
        releaseNotes.markSeen()
        // The last one: it is what says that the onboarding is over.
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
    }

    internal suspend fun startOver() {
        resets++
        preferences.set(PreferenceKeys.hasSeenWelcome, false)
    }
}

/** After "Delete All Accounts" the app is as just installed. */
internal class OnboardingReset(private val status: OnboardingStatus) : ResetStep {
    override val phase = ResetStep.Phase.LOCAL

    override suspend fun run() = status.startOver()
}
