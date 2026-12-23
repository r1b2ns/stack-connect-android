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

/** The connection wizard. Without a provider it starts by asking for one. Navigation only stores plain values. */
@Serializable
data class ConnectAccountRoute(private val providerName: String? = null) : Route {
    constructor(provider: ProviderType) : this(provider.raw)

    val provider: ProviderType? get() = providerName?.let(ProviderType::fromRaw)
}

@Serializable
data class AccountSettingsRoute(val accountId: String) : Route

// App Store Connect

@Serializable
data class AppStoreAppsRoute(val accountId: String) : Route

@Serializable
data class AppStoreAppRoute(val accountId: String, val appId: String) : Route

@Serializable
data class TestFlightRoute(val accountId: String, val appId: String) : Route

@Serializable
data class CertificatesRoute(val accountId: String) : Route

@Serializable
data class DevicesRoute(val accountId: String) : Route

@Serializable
data class IdentifiersRoute(val accountId: String) : Route

@Serializable
data class ProfilesRoute(val accountId: String) : Route

@Serializable
data class AppStoreUsersRoute(val accountId: String) : Route

// Google Play

@Serializable
data class GooglePlayAppsRoute(val accountId: String) : Route

@Serializable
data class GooglePlayAppRoute(val accountId: String, val packageName: String) : Route

// Both stores

@Serializable
data object AllReviewsRoute : Route

/** @param appId the id in App Store Connect, or the package name on Google Play. */
@Serializable
data class ReviewRoute(val accountId: String, val appId: String, val reviewId: String) : Route

/** @param appId as in [ReviewRoute]. */
@Serializable
data class RevenueRoute(val accountId: String, val appId: String) : Route

// Firebase

@Serializable
data class FirebaseProjectsRoute(val accountId: String) : Route

@Serializable
data class RemoteConfigRoute(val accountId: String, val projectId: String) : Route

@Serializable
data class FirebaseAnalyticsRoute(val accountId: String, val projectId: String) : Route

// Code hosts. A repository id is "github:owner/name".

@Serializable
data class RepositoriesRoute(val accountId: String) : Route

@Serializable
data class RepositoryRoute(val accountId: String, val repositoryId: String) : Route

@Serializable
data class PullRequestRoute(val accountId: String, val repositoryId: String, val number: Int) : Route

@Serializable
data class PipelineRunRoute(val accountId: String, val repositoryId: String, val runId: String) : Route

@Serializable
data class DeliveryRoute(val accountId: String, val repositoryId: String, val runId: String) : Route

// Projects

@Serializable
data class ProjectRoute(val projectId: String) : Route

// Settings

/** @param managesSubscription opens the subscriptions of the store over it. */
@Serializable
data class PushSettingsRoute(val managesSubscription: Boolean = false) : Route

/** The steps that explain and sell the Push subscription. */
@Serializable
data object PushSubscriptionRoute : Route

/** How the codes of the Authenticator show. Its list opens it too. */
@Serializable
data object AuthenticatorSettingsRoute : Route

@Serializable
data object NetworkAuditRoute : Route

/** The first screen of an account: its apps, projects or repositories. */
fun accountHomeRoute(accountId: String, provider: ProviderType): Route? = when (provider) {
    ProviderType.APPLE -> AppStoreAppsRoute(accountId)
    ProviderType.GOOGLE_PLAY -> GooglePlayAppsRoute(accountId)
    ProviderType.FIREBASE -> FirebaseProjectsRoute(accountId)
    ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> RepositoriesRoute(accountId)
    ProviderType.UNKNOWN -> null
}
