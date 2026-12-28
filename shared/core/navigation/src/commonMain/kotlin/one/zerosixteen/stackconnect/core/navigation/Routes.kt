package one.zerosixteen.stackconnect.core.navigation

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.ProviderType

/**
 * A screen that can be opened. It carries ids, never the data: the screen reads that itself, so it survives the
 * process and never shows an old copy.
 *
 * The routes below are the ones another feature or a link opens. A route only its own feature uses stays there.
 */
interface Route

// Accounts

/** @param reimportAccountId opens the connection wizard on the re-import of that account. */
@Serializable
data class AccountsRoute(val reimportAccountId: String? = null) : Route

/**
 * The connection wizard: adds an account of any kind, or repairs one. Build it with one of the functions below.
 * Navigation only stores plain values.
 */
@Serializable
data class ConnectAccountRoute(
    private val providerName: String? = null,
    private val sourceName: String = ConnectSource.OTHER.value,
    private val startName: String = ConnectStart.KIND.name,
    /** The account to repair. */
    val reconnectAccountId: String? = null,
) : Route {
    val provider: ProviderType? get() = providerName?.let(ProviderType::fromRaw)
    val source: ConnectSource get() = ConnectSource.entries.firstOrNull { it.value == sourceName } ?: ConnectSource.OTHER
    val start: ConnectStart get() = ConnectStart.entries.firstOrNull { it.name == startName } ?: ConnectStart.KIND

    companion object {
        /** Starts by asking what to connect. */
        fun choose(source: ConnectSource) = ConnectAccountRoute(sourceName = source.value)

        fun provider(provider: ProviderType, source: ConnectSource) =
            ConnectAccountRoute(provider.raw, source.value, ConnectStart.PROVIDER.name)

        /** Only the API keys of App Store Connect: for what an Apple ID session cannot do. */
        fun appStoreKey(source: ConnectSource) =
            ConnectAccountRoute(ProviderType.APPLE.raw, source.value, ConnectStart.APP_STORE_KEY.name)

        /** A `.scexport` file of another device. */
        fun importFile(source: ConnectSource) = ConnectAccountRoute(sourceName = source.value, startName = ConnectStart.IMPORT.name)

        /** Signs in again, takes a new token or imports a new file, whatever the account needs. It keeps its id and data. */
        fun reconnect(accountId: String, source: ConnectSource) =
            ConnectAccountRoute(sourceName = source.value, startName = ConnectStart.RECONNECT.name, reconnectAccountId = accountId)
    }
}

enum class ConnectStart { KIND, PROVIDER, APP_STORE_KEY, IMPORT, RECONNECT }

/** Where the user opened the wizard. [value] goes to analytics. */
enum class ConnectSource(val value: String) {
    ONBOARDING("onboarding"),
    ACCOUNTS_LIST("accounts_list"),
    SETTINGS("settings"),
    HOME("home"),
    NOW("now"),
    APP_DETAIL("app_detail"),
    CODE("code"),
    PROJECTS("projects"),
    PUSH_SETTINGS("push_settings"),
    REVENUE("revenue"),
    ACCOUNT_STATUS("account_status"),
    OTHER("other"),
}

/** The status of an account and everything to manage it. */
@Serializable
data class AccountRoute(val accountId: String) : Route

/** Name, role and permissions of an account. */
@Serializable
data class AccountSettingsRoute(val accountId: String) : Route

// App Store Connect

@Serializable
data class AppStoreAppsRoute(val accountId: String) : Route

@Serializable
data class AppStoreAppRoute(val accountId: String, val appId: String) : Route

@Serializable
data class AppStoreVersionRoute(val accountId: String, val appId: String, val versionId: String) : Route

/** The submissions of an app to App Review. */
@Serializable
data class SubmissionsRoute(val accountId: String, val appId: String) : Route

/** The App Store Analytics reports of an app. Not for an account with an Apple ID session. */
@Serializable
data class AnalyticsReportsRoute(val accountId: String, val appId: String) : Route

@Serializable
data class TestFlightRoute(val accountId: String, val appId: String) : Route

/** The subscription offer codes of an app. */
@Serializable
data class OfferCodesRoute(val accountId: String, val appId: String) : Route

/** One build of an app in TestFlight. */
@Serializable
data class BuildRoute(val accountId: String, val appId: String, val buildId: String) : Route

/** One thing a tester sent. @param areCrashes it is a crash, or else screenshots. */
@Serializable
data class FeedbackDetailRoute(val accountId: String, val appId: String, val areCrashes: Boolean, val feedbackId: String) : Route

@Serializable
data class CertificatesRoute(val accountId: String) : Route

@Serializable
data class CertificateRoute(val accountId: String, val certificateId: String) : Route

@Serializable
data class DevicesRoute(val accountId: String) : Route

@Serializable
data class IdentifiersRoute(val accountId: String) : Route

@Serializable
data class ProfilesRoute(val accountId: String) : Route

@Serializable
data class ProfileRoute(val accountId: String, val profileId: String) : Route

@Serializable
data class AppStoreUsersRoute(val accountId: String) : Route

// Google Play

@Serializable
data class GooglePlayAppsRoute(val accountId: String) : Route

@Serializable
data class GooglePlayAppRoute(val accountId: String, val packageName: String) : Route

/** Every track of an app with its releases. */
@Serializable
data class GooglePlayTracksRoute(val accountId: String, val packageName: String) : Route

/** One release of a track. A release has no id: its version codes tell which one it is. Make it with [of]. */
@Serializable
data class GooglePlayReleaseRoute(
    val accountId: String,
    val packageName: String,
    val track: String,
    /** Sorted, with commas between them. */
    val versionCodes: String,
) : Route {
    companion object {
        fun of(accountId: String, packageName: String, track: String, versionCodes: List<String>) =
            GooglePlayReleaseRoute(accountId, packageName, track, versionCodes.sorted().joinToString(","))
    }
}

// Both stores

@Serializable
data object AllReviewsRoute : Route

/** The apps the user hid from an account. */
@Serializable
data class HiddenAppsRoute(val accountId: String) : Route

/** The ratings and reviews of one app. @param appId as in [ReviewRoute]. */
@Serializable
data class AppReviewsRoute(val accountId: String, val appId: String) : Route

/**
 * @param appId the id in App Store Connect, or the package name on Google Play.
 * @param crashSpikeVersion the version whose crashes the review may be about.
 */
@Serializable
data class ReviewRoute(
    val accountId: String,
    val appId: String,
    val reviewId: String,
    val crashSpikeVersion: String? = null,
) : Route

/** @param appId as in [ReviewRoute]. */
@Serializable
data class RevenueRoute(val accountId: String, val appId: String) : Route

// Firebase

@Serializable
data class FirebaseProjectsRoute(val accountId: String) : Route

/** One project and the way to each of its services. */
@Serializable
data class FirebaseProjectRoute(val accountId: String, val projectId: String) : Route

@Serializable
data class RemoteConfigRoute(val accountId: String, val projectId: String) : Route

@Serializable
data class FirebaseAnalyticsRoute(val accountId: String, val projectId: String) : Route

// Code hosts. A repository id is "github:owner/name".

@Serializable
data class RepositoriesRoute(val accountId: String) : Route

@Serializable
data class RepositoryRoute(val accountId: String, val repositoryId: String) : Route

/** What happened in the repositories of an account, and its inbox. */
@Serializable
data class CodeFeedRoute(val accountId: String) : Route

/** The commits of a branch, or of a tag with [refIsTag]. */
@Serializable
data class CommitsRoute(
    val accountId: String,
    val repositoryId: String,
    val refName: String,
    val refIsTag: Boolean = false,
) : Route

/** @param commentId the comment to show first. @param opensReview starts a review: one was asked for. */
@Serializable
data class PullRequestRoute(
    val accountId: String,
    val repositoryId: String,
    val number: Int,
    val commentId: String? = null,
    val opensReview: Boolean = false,
) : Route

/** @param jobId the job to show first, such as the one that failed. */
@Serializable
data class PipelineRunRoute(val accountId: String, val repositoryId: String, val runId: String, val jobId: String? = null) : Route

/**
 * The runs of a repository.
 *
 * @param refName narrows them to a branch, or to a tag with [refIsTag].
 * @param commitSha narrows them to a commit, by its full SHA.
 */
@Serializable
data class PipelineRunsRoute(
    val accountId: String,
    val repositoryId: String,
    val refName: String? = null,
    val refIsTag: Boolean = false,
    val commitSha: String? = null,
    val onlyFailed: Boolean = false,
) : Route

@Serializable
data class PullRequestsRoute(val accountId: String, val repositoryId: String) : Route

/** Work items on Azure DevOps. */
@Serializable
data class IssuesRoute(val accountId: String, val repositoryId: String) : Route

@Serializable
data class IssueRoute(val accountId: String, val repositoryId: String, val number: Int) : Route

@Serializable
data class ReleasesRoute(val accountId: String, val repositoryId: String) : Route

/** By its tag, or by its id: a GitHub notification has nothing else. One of the two is set. */
@Serializable
data class ReleaseRoute(val accountId: String, val repositoryId: String, val tag: String? = null, val releaseId: String? = null) : Route

/** @param tag already chosen, as after creating it. */
@Serializable
data class NewReleaseRoute(val accountId: String, val repositoryId: String, val tag: String? = null) : Route

@Serializable
data class DeliveryRoute(val accountId: String, val repositoryId: String, val runId: String) : Route

// Projects

@Serializable
data class ProjectRoute(val projectId: String) : Route

/** The editor of a project that does not exist yet. */
@Serializable
data object NewProjectRoute : Route

// Settings

/** @param managesSubscription opens the subscriptions of the store over it. */
@Serializable
data class PushSettingsRoute(val managesSubscription: Boolean = false) : Route

/** The alerts of one account: of its apps, or of its repositories. */
@Serializable
data class AccountPushSettingsRoute(val accountId: String) : Route

/** The alerts of one app. @param appId as in [ReviewRoute]. */
@Serializable
data class AppPushSettingsRoute(val accountId: String, val appId: String) : Route

/** The alerts of one repository. */
@Serializable
data class RepositoryPushSettingsRoute(val accountId: String, val repositoryId: String) : Route

/** The steps that explain and sell the Push subscription. */
@Serializable
data object PushSubscriptionRoute : Route

/** Monthly or yearly, for who has a subscription. */
@Serializable
data object PushPlanRoute : Route

/** How the codes of the Authenticator show. Its list opens it too. */
@Serializable
data object AuthenticatorSettingsRoute : Route

@Serializable
data object NetworkAuditRoute : Route

/** Opens a `.scbackup` file and brings over what the user picks. */
@Serializable
data class BackupImportRoute(private val sourceName: String = BackupSource.SETTINGS.value) : Route {
    constructor(source: BackupSource) : this(source.value)

    val source: BackupSource get() = BackupSource.entries.firstOrNull { it.value == sourceName } ?: BackupSource.SETTINGS
}

/** Where an import starts. [value] goes to analytics. */
enum class BackupSource(val value: String) {
    SETTINGS("settings"),
    ONBOARDING("onboarding"),

    /** Another app gave the file. */
    OPEN_FILE("open_file"),
}

/** One-time tips for the project. */
@Serializable
data object TipJarRoute : Route

/** The first screen of an account: its apps, projects or repositories. */
fun accountHomeRoute(accountId: String, provider: ProviderType): Route? = when (provider) {
    ProviderType.APPLE -> AppStoreAppsRoute(accountId)
    ProviderType.GOOGLE_PLAY -> GooglePlayAppsRoute(accountId)
    ProviderType.FIREBASE -> FirebaseProjectsRoute(accountId)
    ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> RepositoriesRoute(accountId)
    ProviderType.UNKNOWN -> null
}
