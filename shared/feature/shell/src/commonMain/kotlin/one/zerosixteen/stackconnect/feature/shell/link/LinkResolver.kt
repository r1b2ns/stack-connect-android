package one.zerosixteen.stackconnect.feature.shell.link

import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.CertificatesRoute
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.navigation.DeliveryLookup
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseAnalyticsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.NetworkAuditRoute
import one.zerosixteen.stackconnect.core.navigation.NewProjectRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.core.navigation.PushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionRoute
import one.zerosixteen.stackconnect.core.navigation.RemoteConfigRoute
import one.zerosixteen.stackconnect.core.navigation.RemoteRunLookup
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.navigation.accountHomeRoute
import kotlin.time.Clock

/**
 * Decides which screens a link opens, from what is on the device. Flags are not asked, except for the network audit:
 * they only decide what can be added.
 */
class LinkResolver(
    private val lookup: LinkLookup,
    private val flags: FeatureFlags,
    private val clock: Clock,
    private val deliveries: DeliveryLookup? = null,
    private val remoteRuns: RemoteRunLookup? = null,
    private val hasPush: Boolean = true,
) {
    /** `null`: what the link names is gone, and it does nothing. */
    suspend fun resolve(link: DeepLink): LinkTarget? = when (link) {
        DeepLink.Home, DeepLink.Today -> now()
        DeepLink.Reviews -> now(AllReviewsRoute)
        DeepLink.NetworkAudit -> if (flags.isEnabled(FeatureFlag.NETWORK_AUDIT)) settings(NetworkAuditRoute) else now()
        DeepLink.PushSubscriptionManage -> subscription(settings(PushSettingsRoute(managesSubscription = true)))
        DeepLink.PushSubscriptionSubscribe -> subscription(now(PushSubscriptionRoute).copy(keepsStack = true))
        DeepLink.NewProject -> LinkTarget(TopLevelDestination.PROJECTS, listOf(NewProjectRoute))
        DeepLink.TestFlight -> testFlight()
        DeepLink.RemoteConfig -> remoteConfig()
        DeepLink.Certificates -> certificates()
        is DeepLink.App -> app(link.accountId, link.appId)?.let { (_, route) -> now(route) }
        is DeepLink.Review -> review(link)
        is DeepLink.Reimport -> account(link.accountId)?.let { now(AccountsRoute(reimportAccountId = it.id)) }
        is DeepLink.Revenue -> revenue(link)
        is DeepLink.AnalyticsDashboard -> analytics(link)
        is DeepLink.Delivery -> delivery(link)
        is DeepLink.PipelineRun -> run(link.accountId, link.repositoryId, link.runId)
        is DeepLink.PullRequest -> repository(link.accountId, link.repositoryId) { PullRequestRoute(link.accountId, it, link.number) }
        is DeepLink.Repository -> repository(link.accountId, link.repositoryId) { RepositoryRoute(link.accountId, it) }
    }

    private fun now(vararg routes: Route) = LinkTarget(TopLevelDestination.NOW, routes.asList())

    /** A copy of the app without push has nothing to subscribe to. */
    private fun subscription(target: LinkTarget) = if (hasPush) target else now()

    private fun settings(route: Route) = LinkTarget(TopLevelDestination.SETTINGS, listOf(route))

    /** Through the first screen of the account, as the user would get there. */
    private fun inAccount(account: AccountModel, vararg routes: Route) =
        now(*listOfNotNull(accountHomeRoute(account.id, account.providerType), *routes).toTypedArray())

    private suspend fun account(id: String): AccountModel? = lookup.accounts().firstOrNull { it.id == id }

    private suspend fun accounts(provider: ProviderType) = lookup.accounts().filter { it.providerType == provider }

    private fun AccountModel.isUsable() = !isExpired(clock.now())

    private suspend fun app(accountId: String, appId: String): Pair<AccountModel, Route>? {
        val account = account(accountId) ?: return null
        val route = when (account.providerType) {
            ProviderType.APPLE -> {
                AppStoreAppRoute(accountId, appId).takeIf { lookup.appStoreApps(accountId).any { it.id == appId } }
            }

            ProviderType.GOOGLE_PLAY -> {
                GooglePlayAppRoute(accountId, appId).takeIf { lookup.hasGooglePlayApp(accountId, appId) }
            }

            else -> {
                null
            }
        }
        return route?.let { account to it }
    }

    private suspend fun review(link: DeepLink.Review): LinkTarget? {
        if (app(link.accountId, link.appId) == null) return null
        if (!lookup.hasReview(link.accountId, link.appId, link.reviewId)) return null
        return now(ReviewRoute(link.accountId, link.appId, link.reviewId))
    }

    private suspend fun revenue(link: DeepLink.Revenue): LinkTarget {
        val (account, route) = app(link.accountId, link.appId) ?: return now()
        return inAccount(account, route, RevenueRoute(link.accountId, link.appId))
    }

    private suspend fun analytics(link: DeepLink.AnalyticsDashboard): LinkTarget {
        val account = account(link.accountId)?.takeIf { it.providerType == ProviderType.FIREBASE } ?: return now()
        return inAccount(account, FirebaseAnalyticsRoute(link.accountId, link.projectId))
    }

    /** One app that can be tested in all accounts: its TestFlight. One account: its apps. Else the user picks. */
    private suspend fun testFlight(): LinkTarget {
        val accounts = accounts(ProviderType.APPLE).ifEmpty { return now() }
        val usable = accounts.filter { it.isUsable() && it.canView(AccountRuleResource.TEST_FLIGHT) }
        val apps = usable.flatMap { account ->
            lookup.appStoreApps(account.id).filter { !it.isArchived && account.allowsApp(it.bundleId) }.map { account to it }
        }
        val only = apps.singleOrNull()
        return when {
            only != null -> only.let { (account, app) ->
                inAccount(account, AppStoreAppRoute(account.id, app.id), TestFlightRoute(account.id, app.id))
            }

            usable.size == 1 -> inAccount(usable.single())

            else -> now(AccountsRoute())
        }
    }

    private suspend fun remoteConfig(): LinkTarget {
        val accounts = accounts(ProviderType.FIREBASE).ifEmpty { return now() }
        val account = accounts.singleOrNull { it.isUsable() } ?: return now(AccountsRoute())
        // Projects are not stored: one is only known when the account is limited to it.
        val project = account.appsBundles?.singleOrNull() ?: return inAccount(account)
        return inAccount(account, RemoteConfigRoute(account.id, project))
    }

    private suspend fun certificates(): LinkTarget {
        val accounts = accounts(ProviderType.APPLE).ifEmpty { return now() }
        val usable = accounts.singleOrNull { it.isUsable() && it.canView(AccountRuleResource.PROVISIONING) }
        return now(if (usable == null) AccountsRoute() else CertificatesRoute(usable.id))
    }

    private suspend fun delivery(link: DeepLink.Delivery): LinkTarget {
        val isAvailable = account(link.accountId) != null &&
            deliveries?.isAvailable(link.accountId, link.repositoryId, link.runId) == true
        return if (isAvailable) {
            now(DeliveryRoute(link.accountId, link.repositoryId, link.runId))
        } else {
            run(link.accountId, link.repositoryId, link.runId, asksHost = false)
        }
    }

    private suspend fun run(accountId: String, repositoryId: String, runId: String, asksHost: Boolean = true): LinkTarget {
        if (account(accountId) == null) return now()
        val isKnown = lookup
            .repositorySnapshot(accountId, repositoryId)
            ?.runs
            .orEmpty()
            .any { it.id == runId } ||
            (asksHost && remoteRuns?.exists(accountId, repositoryId, runId) == true)
        return if (isKnown) now(PipelineRunRoute(accountId, repositoryId, runId)) else now()
    }

    /** The path of a GitHub or GitLab repository is enough to open it. Azure DevOps needs an id the device must have. */
    private suspend fun repository(accountId: String, repositoryId: String, route: (String) -> Route): LinkTarget {
        val host = CodeHostKind.fromRaw(repositoryId.substringBefore(':', missingDelimiterValue = ""))
        val path = repositoryId.substringAfter(':').split('/')
        val isPathEnough = path.all { it.isNotEmpty() } &&
            ((host == CodeHostKind.GITHUB && path.size == 2) || (host == CodeHostKind.GITLAB && path.size >= 2))
        val isSameHost = host != CodeHostKind.UNKNOWN && account(accountId)?.providerType?.codeHost == host
        val isKnown = isSameHost &&
            (
                isPathEnough || lookup.repositorySnapshot(accountId, repositoryId) != null ||
                    lookup.knowsRepository(accountId, repositoryId)
            )
        return if (isKnown) now(route(repositoryId)) else now()
    }
}
