package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AccessibilityDeclarationInfo
import io.github.r1b2ns.stackcore.AnalyticsReport
import io.github.r1b2ns.stackcore.AnalyticsReportInstance
import io.github.r1b2ns.stackcore.AnalyticsReportRequest
import io.github.r1b2ns.stackcore.AnalyticsReportSegment
import io.github.r1b2ns.stackcore.AppCategoryInfo
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.AppInfoDetails
import io.github.r1b2ns.stackcore.AppReviewDetailInfo
import io.github.r1b2ns.stackcore.AppServerNotificationUrls
import io.github.r1b2ns.stackcore.AppStoreLocalizationInfo
import io.github.r1b2ns.stackcore.AppStoreVersionInfo
import io.github.r1b2ns.stackcore.BetaAppLocalizationInfo
import io.github.r1b2ns.stackcore.BetaAppReviewDetailInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizationInfo
import io.github.r1b2ns.stackcore.BetaFeedbackInfo
import io.github.r1b2ns.stackcore.BetaGroupInfo
import io.github.r1b2ns.stackcore.BetaScreenshotFeedbackInfo
import io.github.r1b2ns.stackcore.BetaTesterInfo
import io.github.r1b2ns.stackcore.BuildInfo
import io.github.r1b2ns.stackcore.BundleIdCapabilityInfo
import io.github.r1b2ns.stackcore.BundleIdInfo
import io.github.r1b2ns.stackcore.CertificateInfo
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.DeviceInfo
import io.github.r1b2ns.stackcore.OfferCodeCustomCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeOneTimeUseBatchInfo
import io.github.r1b2ns.stackcore.PhasedReleaseInfo
import io.github.r1b2ns.stackcore.ProvisioningProfileInfo
import io.github.r1b2ns.stackcore.ReviewSubmission
import io.github.r1b2ns.stackcore.ScreenshotSetInfo
import io.github.r1b2ns.stackcore.SubscriptionGroupInfo
import io.github.r1b2ns.stackcore.TeamMemberInfo
import io.github.r1b2ns.stackcore.UserInfo
import io.github.r1b2ns.stackcore.WebhookDeliveryInfo
import io.github.r1b2ns.stackcore.WebhookInfo
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.RevenueCatalog

/** One App Store Connect team, in the records of the core. The comments name the key of each map. */
internal class AscState(val teamName: String, val clock: FakeClock) {
    val apps = mutableListOf<AppInfo>()
    val iconUrls = mutableMapOf<String, String>() // app

    val versions: Lists<AppStoreVersionInfo> = mutableMapOf() // app
    val localizations: Lists<AppStoreLocalizationInfo> = mutableMapOf() // version
    val screenshotSets: Lists<ScreenshotSetInfo> = mutableMapOf() // localization
    val reviewDetails = mutableMapOf<String, AppReviewDetailInfo>() // version
    val phasedReleases = mutableMapOf<String, PhasedReleaseInfo>() // version
    val versionBuilds = mutableMapOf<String, String>() // version, to the id of its build
    val submissions: Lists<ReviewSubmission> = mutableMapOf() // app
    val reviews: Lists<CustomerReview> = mutableMapOf() // app

    val appInfos = mutableMapOf<String, AppInfoDetails>() // app
    val accessibility: Lists<AccessibilityDeclarationInfo> = mutableMapOf() // app
    val categories = mutableListOf<AppCategoryInfo>()

    val builds: Lists<BuildInfo> = mutableMapOf() // app
    val betaGroups: Lists<BetaGroupInfo> = mutableMapOf() // app
    val groupTesters: Lists<BetaTesterInfo> = mutableMapOf() // group
    val groupBuildIds: Lists<String> = mutableMapOf() // group
    val buildLocalizations: Lists<BetaBuildLocalizationInfo> = mutableMapOf() // build
    val betaAppLocalizations: Lists<BetaAppLocalizationInfo> = mutableMapOf() // app
    val betaReviewDetails = mutableMapOf<String, BetaAppReviewDetailInfo>() // app
    val crashes: Lists<BetaFeedbackInfo> = mutableMapOf() // app
    val screenshots: Lists<BetaScreenshotFeedbackInfo> = mutableMapOf() // app
    val crashLogs = mutableMapOf<String, String>() // crash

    val users = mutableListOf<UserInfo>()
    val visibleApps: Lists<String> = mutableMapOf() // user, to the ids of the apps
    val members = mutableListOf<TeamMemberInfo>()

    val devices = mutableListOf<DeviceInfo>()
    val certificates = mutableListOf<CertificateInfo>()
    val profiles = mutableListOf<ProvisioningProfileInfo>()
    val bundleIds = mutableListOf<BundleIdInfo>()
    val capabilities: Lists<BundleIdCapabilityInfo> = mutableMapOf() // bundle record

    val reportRequests: Lists<AnalyticsReportRequest> = mutableMapOf() // app
    val reports: Lists<AnalyticsReport> = mutableMapOf() // request
    val reportInstances: Lists<AnalyticsReportInstance> = mutableMapOf() // report
    val reportSegments: Lists<AnalyticsReportSegment> = mutableMapOf() // instance
    val segmentSources = mutableMapOf<String, FakeReportSource>() // address of the segment

    val webhooks: Lists<WebhookInfo> = mutableMapOf() // app

    val subscriptionGroups: Lists<SubscriptionGroupInfo> = mutableMapOf() // app
    val offerCodes: Lists<OfferCodeInfo> = mutableMapOf() // subscription
    val offerBatches: Lists<OfferCodeOneTimeUseBatchInfo> = mutableMapOf() // offer
    val batchCodes = mutableMapOf<String, List<String>>() // batch
    val customCodes: Lists<OfferCodeCustomCodeInfo> = mutableMapOf() // offer
    val webhookDeliveries: Lists<WebhookDeliveryInfo> = mutableMapOf() // webhook

    // By app: one tells its sales to StackConnect, another to a server of its own.
    val notificationUrls = mutableMapOf(
        "6479201101" to RevenueCatalog.APP_STORE_HOOK_URL.asServerNotificationUrls(),
        "6479201103" to "https://api.northwind.example/app-store".asServerNotificationUrls(),
    )

    fun app(id: String) = apps.firstOrNull { it.id == id } ?: throw FakeErrors.notFound("App $id")

    fun version(id: String) = versions.find { it.id == id } ?: throw FakeErrors.notFound("App Store version $id")

    fun build(id: String) = builds.find { it.id == id }

    fun changeVersion(id: String, change: (AppStoreVersionInfo) -> AppStoreVersionInfo) =
        versions.change("App Store version $id", { it.id == id }, change)

    fun changeBuild(id: String, change: (BuildInfo) -> BuildInfo) = builds.change("Build $id", { it.id == id }, change)
}

/** What a downloaded report is made of. */
internal data class FakeReportSource(val appName: String, val report: String, val granularity: String, val date: String)

private fun String.asServerNotificationUrls() = AppServerNotificationUrls(this, "V2", this, "V2")
