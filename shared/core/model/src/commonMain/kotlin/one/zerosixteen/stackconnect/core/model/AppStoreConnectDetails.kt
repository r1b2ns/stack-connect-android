package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

// What App Store Connect answers for the screens of one app and of the team. States stay raw strings: Apple adds
// new ones, and the catalogs of core/providers turn the known ones into texts.

@Serializable
data class CustomerReviewResponseModel(
    val id: String,
    val body: String? = null,
    val state: String? = null,
    val date: Instant? = null,
)

fun CustomerReviewModel.withResponse(response: CustomerReviewResponseModel?): CustomerReviewModel = copy(
    responseId = response?.id,
    responseBody = response?.body,
    responseState = response?.state,
    responseDate = response?.date,
)

/** The public rating of an app over all storefronts. With [isComplete] off some did not answer and the count is too low. */
@Serializable
data class AppRatingSummary(val average: Double?, val ratingCount: Int, val isComplete: Boolean, val fetchedAt: Instant)

/** One page of a list; [nextPageToken] is opaque. */
data class Page<T>(val items: List<T>, val nextPageToken: String? = null) {
    val hasNextPage: Boolean get() = nextPageToken != null
}

/** `1.2.0 (345)`, or the part that is known. */
val BuildModel.displayVersion: String
    get() = when {
        marketingVersion != null && version != null -> "$marketingVersion ($version)"
        else -> marketingVersion ?: version ?: "–"
    }

@Serializable
data class BetaBuildLocalizationModel(val id: String, val locale: String, val whatsNew: String? = null)

@Serializable
data class BetaGroupModel(
    val id: String,
    val name: String,
    val isInternalGroup: Boolean = false,
    val createdDate: Instant? = null,
    val hasAccessToAllBuilds: Boolean = false,
    val isPublicLinkEnabled: Boolean = false,
    val publicLink: String? = null,
    val isFeedbackEnabled: Boolean = false,
    val testerCount: Int? = null,
)

@Serializable
data class BetaTesterModel(
    val id: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
    val inviteType: String? = null,
    val state: String? = null,
) {
    val displayName: String get() = personName(firstName, lastName, email)
}

/** A person of the team who can be added to an internal group. */
@Serializable
data class TeamMemberModel(
    val id: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val username: String? = null,
    val roles: List<String> = emptyList(),
) {
    val displayName: String get() = personName(firstName, lastName, username)
}

data class BuildDetailModel(
    val build: BuildModel,
    val betaGroups: List<BetaGroupModel>,
    val localizations: List<BetaBuildLocalizationModel>,
)

@Serializable
data class BetaAppLocalizationModel(
    val id: String,
    val locale: String,
    val feedbackEmail: String? = null,
    val description: String? = null,
)

/** Who Apple's reviewers contact and how they sign in; for the App Store and for TestFlight. */
@Serializable
data class ReviewContactModel(
    val id: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val demoAccountName: String? = null,
    val demoAccountPassword: String? = null,
    val isDemoAccountRequired: Boolean? = null,
    val notes: String? = null,
) {
    // The password of a demo account is still a password.
    override fun toString(): String = "ReviewContactModel($id)"
}

enum class BetaFeedbackKind { CRASH, SCREENSHOT }

@Serializable
data class BetaFeedbackScreenshotModel(
    val url: String,
    val width: Int? = null,
    val height: Int? = null,
    val expirationDate: Instant? = null,
) {
    fun isExpired(now: Instant): Boolean = expirationDate != null && expirationDate <= now
}

@Serializable
data class BetaFeedbackModel(
    val id: String,
    val kind: BetaFeedbackKind,
    val createdDate: Instant? = null,
    val comment: String? = null,
    val email: String? = null,
    val testerFirstName: String? = null,
    val testerLastName: String? = null,
    val deviceModel: String? = null,
    val osVersion: String? = null,
    val deviceFamily: String? = null,
    val devicePlatform: String? = null,
    val appPlatform: String? = null,
    val locale: String? = null,
    val timeZone: String? = null,
    val architecture: String? = null,
    val connectionType: String? = null,
    val pairedAppleWatch: String? = null,
    val batteryPercentage: Int? = null,
    val appUptimeMillis: Long? = null,
    val diskBytesAvailable: Long? = null,
    val diskBytesTotal: Long? = null,
    val screenWidthInPoints: Int? = null,
    val screenHeightInPoints: Int? = null,
    val buildBundleId: String? = null,
    val buildId: String? = null,
    val buildNumber: String? = null,
    val buildUploadedDate: Instant? = null,
    val screenshots: List<BetaFeedbackScreenshotModel> = emptyList(),
) {
    /** `null` for a tester who sent neither a name nor an address. */
    val testerDisplayName: String? get() = personName(testerFirstName, testerLastName, email).takeIf { it != "–" }
}

@Serializable
data class AppCategoryModel(val id: String, val subcategoryIds: List<String> = emptyList())

@Serializable
data class AppInfoLocalizationModel(
    val id: String,
    val locale: String,
    val name: String? = null,
    val subtitle: String? = null,
    val privacyPolicyUrl: String? = null,
    val privacyChoicesUrl: String? = null,
    val privacyPolicyText: String? = null,
)

/** App Store age rating answers. The strings are `NONE`, `INFREQUENT_OR_MILD` or `FREQUENT_OR_INTENSE`. */
@Serializable
data class AgeRatingDeclarationModel(
    val id: String,
    val alcoholTobaccoOrDrugUseOrReferences: String? = null,
    val contests: String? = null,
    val gamblingSimulated: String? = null,
    val gunsOrOtherWeapons: String? = null,
    val medicalOrTreatmentInformation: String? = null,
    val profanityOrCrudeHumor: String? = null,
    val sexualContentGraphicAndNudity: String? = null,
    val sexualContentOrNudity: String? = null,
    val horrorOrFearThemes: String? = null,
    val matureOrSuggestiveThemes: String? = null,
    val violenceCartoonOrFantasy: String? = null,
    val violenceRealistic: String? = null,
    val violenceRealisticProlongedGraphicOrSadistic: String? = null,
    val isAdvertising: Boolean? = null,
    val isGambling: Boolean? = null,
    val isUnrestrictedWebAccess: Boolean? = null,
    val isUserGeneratedContent: Boolean? = null,
    val ageRatingOverride: String? = null,
)

@Serializable
data class AppInformationModel(
    val id: String,
    val appId: String,
    val sku: String? = null,
    val primaryLocale: String? = null,
    val contentRightsDeclaration: String? = null,
    val primaryCategoryId: String? = null,
    val primarySubcategoryId: String? = null,
    val secondaryCategoryId: String? = null,
    val secondarySubcategoryId: String? = null,
    val appStoreAgeRating: String? = null,
    val localizations: List<AppInfoLocalizationModel> = emptyList(),
    val ageRating: AgeRatingDeclarationModel? = null,
)

/** The texts of one version in one language. */
@Serializable
data class AppStoreLocalizationModel(
    val id: String,
    val locale: String? = null,
    val description: String? = null,
    val keywords: String? = null,
    val promotionalText: String? = null,
    val supportUrl: String? = null,
    val marketingUrl: String? = null,
    val whatsNew: String? = null,
)

@Serializable
data class ScreenshotModel(
    val id: String,
    val imageUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
)

@Serializable
data class ScreenshotSetModel(val id: String, val displayType: String? = null, val screenshots: List<ScreenshotModel> = emptyList())

@Serializable
data class ReviewSubmissionModel(
    val id: String,
    val appId: String,
    val platform: String? = null,
    val submittedDate: Instant? = null,
    val state: String? = null,
    val versionString: String? = null,
    val versionId: String? = null,
    val submittedByName: String? = null,
    val submittedByEmail: String? = null,
)

@Serializable
data class AccessibilityDeclarationModel(
    val id: String,
    val deviceFamily: String,
    val state: String? = null,
    val supportsAudioDescriptions: Boolean = false,
    val supportsCaptions: Boolean = false,
    val supportsDarkInterface: Boolean = false,
    val supportsDifferentiateWithoutColor: Boolean = false,
    val supportsLargerText: Boolean = false,
    val supportsReducedMotion: Boolean = false,
    val supportsSufficientContrast: Boolean = false,
    val supportsVoiceControl: Boolean = false,
    val supportsVoiceover: Boolean = false,
)

/** A person of the team, or an invitation that waits ([isPending]). */
@Serializable
data class UserModel(
    val id: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
    val roles: List<String> = emptyList(),
    val allAppsVisible: Boolean = false,
    val provisioningAllowed: Boolean = false,
    val isPending: Boolean = false,
    val expirationDate: Instant? = null,
) {
    val displayName: String get() = personName(firstName, lastName, email)
}

@Serializable
data class DeviceModel(
    val id: String,
    val name: String,
    val udid: String? = null,
    val platform: String? = null,
    val deviceClass: String? = null,
    val model: String? = null,
    val status: String,
    val addedDate: Instant? = null,
) {
    val isEnabled: Boolean get() = status == "ENABLED"
}

@Serializable
data class BundleIdentifierModel(
    val id: String,
    val identifier: String,
    val name: String,
    val platform: String,
    val seedId: String? = null,
)

@Serializable
data class BundleCapabilityModel(val id: String, val capabilityType: String)

fun CertificateModel.isExpired(now: Instant): Boolean = expirationDate != null && expirationDate < now

fun ProvisioningProfileModel.isExpired(now: Instant): Boolean = expirationDate != null && expirationDate < now

/** The seven days of a phased release. */
object PhasedReleaseSchedule {
    val percentages: List<Int> = listOf(1, 2, 5, 10, 20, 50, 100)

    enum class Progress { DONE, CURRENT, UPCOMING }

    data class Step(val day: Int, val percentage: Int, val progress: Progress)

    fun percentage(day: Int): Int = if (day in 1..<percentages.size) percentages[day - 1] else 100

    fun steps(phased: PhasedReleaseModel?): List<Step> {
        val current = when (phased?.state) {
            PhasedReleaseStatus.COMPLETE -> percentages.size + 1
            PhasedReleaseStatus.ACTIVE, PhasedReleaseStatus.PAUSED -> phased.currentDayNumber?.coerceIn(1, percentages.size)
            else -> null
        }
        return percentages.mapIndexed { index, percentage ->
            val day = index + 1
            val progress = when {
                current == null || day > current -> Progress.UPCOMING
                day == current -> Progress.CURRENT
                else -> Progress.DONE
            }
            Step(day, percentage, progress)
        }
    }
}

/** An App Store state that waits for Apple, or that Apple refused. */
val AppStoreState.isReviewPending: Boolean
    get() = this in setOf(
        AppStoreState.WAITING_FOR_REVIEW,
        AppStoreState.IN_REVIEW,
        AppStoreState.READY_FOR_REVIEW,
        AppStoreState.REJECTED,
        AppStoreState.METADATA_REJECTED,
        AppStoreState.INVALID_BINARY,
        AppStoreState.PENDING_DEVELOPER_RELEASE,
        AppStoreState.PENDING_APPLE_RELEASE,
    )

/** Listed under "In review" on the Home. */
val AppStoreState.isInReviewBucket: Boolean
    get() = this in setOf(
        AppStoreState.WAITING_FOR_REVIEW,
        AppStoreState.IN_REVIEW,
        AppStoreState.READY_FOR_REVIEW,
        AppStoreState.PENDING_APPLE_RELEASE,
        AppStoreState.PROCESSING_FOR_APP_STORE,
        AppStoreState.REJECTED,
        AppStoreState.METADATA_REJECTED,
        AppStoreState.INVALID_BINARY,
    )

val AppStoreState.isAwaitingReleaseEligible: Boolean
    get() = this == AppStoreState.PENDING_DEVELOPER_RELEASE || this == AppStoreState.ACCEPTED || this == AppStoreState.READY_FOR_SALE

private fun personName(first: String?, last: String?, fallback: String?): String =
    listOfNotNull(first?.trim(), last?.trim()).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { fallback?.ifEmpty { null } ?: "–" }
