package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AnalyticsReport
import io.github.r1b2ns.stackcore.AnalyticsReportData
import io.github.r1b2ns.stackcore.AnalyticsReportInstance
import io.github.r1b2ns.stackcore.AnalyticsReportRequest
import io.github.r1b2ns.stackcore.AnalyticsReportSegment
import io.github.r1b2ns.stackcore.AppServerNotificationUrls
import io.github.r1b2ns.stackcore.AppServerNotificationUrlsUpdate
import io.github.r1b2ns.stackcore.BuildUploadInfo
import io.github.r1b2ns.stackcore.WebhookCreate
import io.github.r1b2ns.stackcore.WebhookDeliveryInfo
import io.github.r1b2ns.stackcore.WebhookInfo
import io.github.r1b2ns.stackcore.WebhookUpdate
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BetaAppLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaBuildLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.BundleCapabilityModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewResponseModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.TeamMemberModel
import one.zerosixteen.stackconnect.core.model.UserModel
import kotlin.time.Instant

// Changes answer `AppError.Offline` without a connection. Reads are always tried.

/** The account itself and its apps. */
interface AppStoreApps {
    suspend fun validate(): Outcome<Unit>

    suspend fun apps(accountId: String): Outcome<List<AppModel>>

    suspend fun iconUrl(appId: String): Outcome<String?>
}

/** Versions of an app, their review and their release. */
interface AppStoreVersions {
    suspend fun versions(appId: String, limit: Int = 20): Outcome<List<AppStoreVersionModel>>

    suspend fun createVersion(appId: String, platform: AppPlatform, version: String): Outcome<AppStoreVersionModel>

    suspend fun updateVersion(
        id: String,
        versionString: String? = null,
        copyright: String? = null,
        releaseType: String? = null,
        earliestReleaseDate: Instant? = null,
    ): Outcome<Unit>

    suspend fun deleteVersion(id: String): Outcome<Unit>

    suspend fun submitForReview(appId: String, versionId: String, platform: AppPlatform? = null): Outcome<Unit>

    suspend fun cancelReview(appId: String): Outcome<Unit>

    suspend fun cancelSubmission(appId: String): Outcome<Unit>

    suspend fun releaseVersion(versionId: String): Outcome<Unit>

    suspend fun rejectVersion(versionId: String): Outcome<Unit>

    suspend fun phasedRelease(versionId: String): Outcome<PhasedReleaseModel?>

    suspend fun createPhasedRelease(versionId: String, state: PhasedReleaseStatus): Outcome<PhasedReleaseModel>

    suspend fun updatePhasedRelease(id: String, state: PhasedReleaseStatus): Outcome<PhasedReleaseModel>

    suspend fun deletePhasedRelease(id: String): Outcome<Unit>

    suspend fun currentBuild(versionId: String): Outcome<BuildModel?>

    suspend fun attachBuild(versionId: String, buildId: String): Outcome<Unit>

    suspend fun reviewContact(versionId: String): Outcome<ReviewContactModel?>

    /** For a version whose [reviewContact] is `null`; App Store Connect refuses a second one. The id of [contact] is not used. */
    suspend fun createReviewContact(versionId: String, contact: ReviewContactModel): Outcome<ReviewContactModel>

    suspend fun updateReviewContact(contact: ReviewContactModel): Outcome<Unit>
}

/** Texts, screenshots, categories, age rating and accessibility of an app. */
interface AppStoreMetadata {
    suspend fun localizations(versionId: String): Outcome<List<AppStoreLocalizationModel>>

    /** `null` leaves a text as it is, an empty address removes the one that was set. */
    suspend fun updateLocalization(localization: AppStoreLocalizationModel): Outcome<Unit>

    suspend fun screenshotSets(localizationId: String): Outcome<List<ScreenshotSetModel>>

    suspend fun deleteScreenshotSet(id: String): Outcome<Unit>

    suspend fun deleteScreenshot(id: String): Outcome<Unit>

    suspend fun appInformation(appId: String): Outcome<AppInformationModel>

    suspend fun updateApp(id: String, contentRightsDeclaration: String? = null, primaryLocale: String? = null): Outcome<Unit>

    suspend fun updateCategories(appInfoId: String, categories: AppCategorySelection): Outcome<Unit>

    suspend fun categories(): Outcome<List<AppCategoryModel>>

    suspend fun appInfoLocalizations(appInfoId: String): Outcome<List<AppInfoLocalizationModel>>

    suspend fun createAppInfoLocalization(
        appInfoId: String,
        locale: String,
        name: String,
        subtitle: String?,
    ): Outcome<AppInfoLocalizationModel>

    suspend fun updateAppInfoLocalization(id: String, name: String, subtitle: String?): Outcome<AppInfoLocalizationModel>

    /** `null` leaves a value as it is, an empty one removes it. */
    suspend fun updatePrivacy(id: String, policyUrl: String?, choicesUrl: String?, policyText: String?): Outcome<AppInfoLocalizationModel>

    suspend fun deleteAppInfoLocalization(id: String): Outcome<Unit>

    suspend fun updateAgeRating(rating: AgeRatingDeclarationModel): Outcome<Unit>

    suspend fun accessibilityDeclarations(appId: String): Outcome<List<AccessibilityDeclarationModel>>

    suspend fun createAccessibilityDeclaration(appId: String, deviceFamily: String): Outcome<AccessibilityDeclarationModel>

    suspend fun updateAccessibilityDeclaration(declaration: AccessibilityDeclarationModel, publishes: Boolean = false): Outcome<Unit>

    suspend fun deleteAccessibilityDeclaration(id: String): Outcome<Unit>
}

/** Customer reviews, and the submissions to App Review. */
interface AppStoreReviews {
    suspend fun customerReviews(
        appId: String,
        sort: String = NEWEST_REVIEWS_FIRST,
        rating: Int? = null,
        limit: Int = 50,
        pageToken: String? = null,
    ): Outcome<Page<CustomerReviewModel>>

    suspend fun replyToReview(reviewId: String, body: String): Outcome<CustomerReviewResponseModel>

    suspend fun deleteReviewResponse(responseId: String): Outcome<Unit>

    suspend fun reviewSubmissions(appId: String): Outcome<List<ReviewSubmissionModel>>

    suspend fun submitReviewSubmission(id: String): Outcome<Unit>

    suspend fun discardReviewSubmission(id: String): Outcome<Unit>
}

/** Builds, test groups, testers and their feedback. */
interface AppStoreTestFlight {
    suspend fun builds(appId: String, limit: Int = 50): Outcome<List<BuildModel>>

    suspend fun buildsPage(
        appId: String,
        platform: String? = null,
        processingStates: List<String> = emptyList(),
        limit: Int = 25,
        pageToken: String? = null,
    ): Outcome<Page<BuildModel>>

    suspend fun buildDetail(buildId: String): Outcome<BuildDetailModel>

    suspend fun expireBuild(buildId: String): Outcome<Unit>

    suspend fun submitBuildForBetaReview(buildId: String): Outcome<Unit>

    suspend fun buildsOfGroup(groupId: String): Outcome<List<BuildModel>>

    suspend fun addBuildToGroups(buildId: String, groupIds: List<String>): Outcome<Unit>

    suspend fun removeBuildFromGroup(buildId: String, groupId: String): Outcome<Unit>

    suspend fun buildLocalizations(buildId: String): Outcome<List<BetaBuildLocalizationModel>>

    suspend fun createBuildLocalization(buildId: String, locale: String, whatsNew: String): Outcome<BetaBuildLocalizationModel>

    suspend fun updateBuildLocalization(id: String, whatsNew: String): Outcome<BetaBuildLocalizationModel>

    suspend fun betaGroups(appId: String): Outcome<List<BetaGroupModel>>

    suspend fun createBetaGroup(appId: String, group: NewBetaGroup): Outcome<BetaGroupModel>

    suspend fun updateBetaGroup(id: String, change: BetaGroupChange): Outcome<BetaGroupModel>

    suspend fun deleteBetaGroup(id: String): Outcome<Unit>

    suspend fun testerCount(groupId: String): Outcome<Int>

    suspend fun testers(groupId: String): Outcome<List<BetaTesterModel>>

    suspend fun addTester(groupId: String, email: String, firstName: String?, lastName: String?): Outcome<BetaTesterModel>

    suspend fun removeTester(groupId: String, testerId: String): Outcome<Unit>

    suspend fun resendInvite(testerId: String, appId: String): Outcome<Unit>

    suspend fun betaReviewContact(appId: String): Outcome<ReviewContactModel>

    suspend fun updateBetaReviewContact(contact: ReviewContactModel): Outcome<Unit>

    suspend fun betaAppLocalizations(appId: String): Outcome<List<BetaAppLocalizationModel>>

    suspend fun createBetaAppLocalization(
        appId: String,
        locale: String,
        feedbackEmail: String?,
        description: String?,
    ): Outcome<BetaAppLocalizationModel>

    suspend fun updateBetaAppLocalization(id: String, feedbackEmail: String?, description: String?): Outcome<BetaAppLocalizationModel>

    suspend fun crashLog(feedbackId: String): Outcome<String?>

    suspend fun feedback(kind: BetaFeedbackKind, appId: String, limit: Int): Outcome<List<BetaFeedbackModel>>

    suspend fun deleteFeedback(feedback: BetaFeedbackModel): Outcome<Unit>
}

/** The people of the team. */
interface AppStoreTeam {
    suspend fun users(): Outcome<List<UserModel>>

    suspend fun teamMembers(): Outcome<List<TeamMemberModel>>

    suspend fun inviteUser(invite: UserInvite): Outcome<Unit>

    suspend fun updateUser(id: String, roles: List<String>, allAppsVisible: Boolean, provisioningAllowed: Boolean): Outcome<Unit>

    suspend fun deleteUser(id: String, isPending: Boolean): Outcome<Unit>

    suspend fun userVisibleApps(id: String): Outcome<List<String>>

    suspend fun updateUserVisibleApps(id: String, appIds: List<String>): Outcome<Unit>
}

/** Certificates, identifiers, devices and profiles. */
interface AppStoreProvisioning {
    suspend fun certificates(): Outcome<List<CertificateModel>>

    suspend fun certificateContent(id: String): Outcome<String?>

    suspend fun createCertificate(request: NewCertificate): Outcome<SignedFile<CertificateModel>>

    suspend fun revokeCertificate(id: String): Outcome<Unit>

    suspend fun bundleIds(): Outcome<List<BundleIdentifierModel>>

    suspend fun createBundleId(identifier: String, name: String, platform: String): Outcome<BundleIdentifierModel>

    suspend fun updateBundleId(id: String, name: String): Outcome<Unit>

    suspend fun deleteBundleId(id: String): Outcome<Unit>

    suspend fun capabilitiesOf(bundleId: String): Outcome<List<BundleCapabilityModel>>

    suspend fun enableCapability(bundleId: String, capabilityType: String): Outcome<BundleCapabilityModel>

    suspend fun disableCapability(capabilityId: String): Outcome<Unit>

    suspend fun devices(): Outcome<List<DeviceModel>>

    suspend fun createDevice(name: String, platform: String, udid: String): Outcome<DeviceModel>

    suspend fun updateDevice(id: String, name: String? = null, status: String? = null): Outcome<Unit>

    suspend fun profiles(): Outcome<List<ProvisioningProfileModel>>

    suspend fun profileContent(id: String): Outcome<String?>

    suspend fun createProfile(request: NewProfile): Outcome<SignedFile<ProvisioningProfileModel>>

    suspend fun deleteProfile(id: String): Outcome<Unit>
}

/** Analytics Reports. Only with an API key: an Apple ID session has no access. */
interface AppStoreAnalytics {
    suspend fun createReportRequest(appId: String, accessType: String): Outcome<AnalyticsReportRequest>

    suspend fun reportRequests(appId: String, accessType: String? = null, pageToken: String? = null): Outcome<Page<AnalyticsReportRequest>>

    suspend fun reports(requestId: String, category: String? = null, pageToken: String? = null): Outcome<Page<AnalyticsReport>>

    suspend fun reportInstances(
        reportId: String,
        granularity: String? = null,
        pageToken: String? = null,
    ): Outcome<Page<AnalyticsReportInstance>>

    suspend fun reportSegments(instanceId: String, pageToken: String? = null): Outcome<Page<AnalyticsReportSegment>>

    suspend fun downloadSegment(url: String, maxBytes: Long): Outcome<AnalyticsReportData>
}

/** Webhooks of an app and its App Store Server Notifications addresses. */
interface AppStoreWebhooks {
    suspend fun webhooks(appId: String): Outcome<List<WebhookInfo>>

    suspend fun webhook(id: String): Outcome<WebhookInfo>

    suspend fun createWebhook(webhook: WebhookCreate): Outcome<WebhookInfo>

    suspend fun updateWebhook(id: String, change: WebhookUpdate): Outcome<WebhookInfo>

    suspend fun deleteWebhook(id: String): Outcome<Unit>

    suspend fun pingWebhook(id: String): Outcome<String>

    suspend fun webhookDeliveries(id: String, createdSince: Instant, limit: Int): Outcome<List<WebhookDeliveryInfo>>

    suspend fun redeliver(deliveryId: String): Outcome<WebhookDeliveryInfo>

    suspend fun buildUpload(id: String): Outcome<BuildUploadInfo>

    suspend fun serverNotificationUrls(appId: String): Outcome<AppServerNotificationUrls>

    suspend fun updateServerNotificationUrls(appId: String, change: AppServerNotificationUrlsUpdate): Outcome<AppServerNotificationUrls>
}

/** Everything of one App Store Connect account. Ask for the narrowest interface that does the job. */
interface AppStoreConnection :
    AppStoreApps,
    AppStoreVersions,
    AppStoreMetadata,
    AppStoreReviews,
    AppStoreTestFlight,
    AppStoreTeam,
    AppStoreProvisioning,
    AppStoreAnalytics,
    AppStoreWebhooks,
    AppStoreOfferCodes,
    AutoCloseable

const val NEWEST_REVIEWS_FIRST: String = "-createdDate"

data class AppCategorySelection(
    val primaryId: String?,
    val primarySubcategoryId: String? = null,
    val secondaryId: String? = null,
    val secondarySubcategoryId: String? = null,
)

data class NewBetaGroup(
    val name: String,
    val isInternal: Boolean,
    val isPublicLinkEnabled: Boolean = false,
    val hasAccessToAllBuilds: Boolean = false,
)

/** `null` leaves a value as it is. */
data class BetaGroupChange(
    val name: String? = null,
    val isPublicLinkEnabled: Boolean? = null,
    val publicLinkLimit: Int? = null,
    val isFeedbackEnabled: Boolean? = null,
)

data class UserInvite(
    val email: String,
    val firstName: String,
    val lastName: String,
    val roles: List<String>,
    val allAppsVisible: Boolean,
    val provisioningAllowed: Boolean,
)

data class NewCertificate(
    val csrContent: String,
    val certificateType: String,
    val passTypeId: String? = null,
    val merchantId: String? = null,
)

data class NewProfile(
    val name: String,
    val profileType: String,
    val bundleIdId: String,
    val certificateIds: List<String>,
    val deviceIds: List<String>,
)

/** What was created and its file in Base64, which Apple gives right away. */
data class SignedFile<T>(val item: T, val content: String?)
