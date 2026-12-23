package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

/** What a backup brought while the onboarding was open. The onboarding shows it, also after the app was closed. */
@Serializable
data class OnboardingBackup(
    val accountIds: List<String> = emptyList(),
    val projectIds: List<String> = emptyList(),
    val profile: String? = null,
    val turnedOnAppLock: Boolean = false,
) {
    val isEmpty: Boolean get() = this == OnboardingBackup()

    /** A second backup adds to the first. */
    operator fun plus(other: OnboardingBackup) = OnboardingBackup(
        (accountIds + other.accountIds).distinct(),
        (projectIds + other.projectIds).distinct(),
        other.profile ?: profile,
        turnedOnAppLock || other.turnedOnAppLock,
    )
}

fun BackupImportReport.forOnboarding() = OnboardingBackup(
    accounts.filter { it.outcome == ImportOutcome.IMPORTED }.mapNotNull { it.account?.id },
    importedProjectIds,
    restoredProfile,
    turnedOnAppLock,
)

/** Keeps [OnboardingBackup] until the onboarding ends. */
class OnboardingBackupStore(private val preferences: PreferenceStore) {
    suspend fun read(): OnboardingBackup {
        val text = preferences.get(PreferenceKeys.onboardingImportedBackup)
        if (text.isEmpty()) return OnboardingBackup()
        return try {
            StackJson.decodeFromString(text)
        } catch (error: SerializationException) {
            StackLog.tag("Onboarding").w(error) { "What the backup brought could not be read" }
            OnboardingBackup()
        }
    }

    /** Does nothing once the onboarding is over. */
    suspend fun add(report: BackupImportReport) {
        if (preferences.get(PreferenceKeys.hasSeenWelcome)) return
        val all = read() + report.forOnboarding()
        if (!all.isEmpty) preferences.set(PreferenceKeys.onboardingImportedBackup, StackJson.encodeToString(all))
    }

    suspend fun clear() = preferences.remove(PreferenceKeys.onboardingImportedBackup)
}
