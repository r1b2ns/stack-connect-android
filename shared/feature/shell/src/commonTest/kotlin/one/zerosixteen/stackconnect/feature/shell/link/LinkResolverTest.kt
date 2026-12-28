package one.zerosixteen.stackconnect.feature.shell.link

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppsRoute
import one.zerosixteen.stackconnect.core.navigation.CertificatesRoute
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseAnalyticsRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppsRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.NetworkAuditRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.core.navigation.PushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionRoute
import one.zerosixteen.stackconnect.core.navigation.RemoteConfigRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The landing rules of iOS: `DeepLinkTests`, `TodayDeepLinkTests`, `RevenueDeepLinkTests`, `PushBillingDeepLinkTests`. */
class LinkResolverTest {
    private val now = Instant.parse("2026-12-01T12:00:00Z")
    private val lookup = FakeLinkLookup()

    private fun resolver(isAuditOn: Boolean = true, deliveries: Boolean = false, remoteRuns: Boolean = false) = LinkResolver(
        lookup,
        flags(isAuditOn),
        FixedClock(now),
        deliveries = { _, _, _ -> deliveries },
        remoteRuns = { _, _, _ -> remoteRuns },
    )

    private fun flags(isAuditOn: Boolean) = object : FeatureFlags {
        override val changes =
            MutableStateFlow(FlagSnapshot(mapOf(FeatureFlag.NETWORK_AUDIT to ResolvedFlag(isAuditOn, FlagSource.DEFAULT))))
    }

    private fun account(
        id: String,
        provider: ProviderType,
        rules: AccountRules = AccountRules.full,
        isExpired: Boolean = false,
        scope: List<String>? = null,
    ) = AccountModel(
        id,
        "Account $id",
        provider,
        createdAt = now,
        rules = rules,
        expirationDate = if (isExpired) now - 1.days else null,
        appsBundles = scope,
    )

    private fun app(account: String, id: String, isArchived: Boolean = false) =
        AppModel(id, "App $id", "com.example.$id", accountId = account, isArchived = isArchived)

    private fun onNow(vararg routes: Route) = LinkTarget(TopLevelDestination.NOW, routes.asList())

    @Test
    fun withoutPushItsLinksOpenNow() = runTest {
        val resolver = LinkResolver(lookup, flags(isAuditOn = true), FixedClock(now), hasPush = false)
        assertEquals(onNow(), resolver.resolve(DeepLink.PushSubscriptionManage))
        assertEquals(onNow(), resolver.resolve(DeepLink.PushSubscriptionSubscribe))
    }

    @Test
    fun linksWithoutIds() = runTest {
        assertEquals(onNow(), resolver().resolve(DeepLink.Home))
        assertEquals(onNow(), resolver().resolve(DeepLink.Today))
        assertEquals(onNow(AllReviewsRoute), resolver().resolve(DeepLink.Reviews))
        assertEquals(
            LinkTarget(TopLevelDestination.SETTINGS, listOf(PushSettingsRoute(managesSubscription = true))),
            resolver().resolve(DeepLink.PushSubscriptionManage),
        )
        assertEquals(
            LinkTarget(TopLevelDestination.NOW, listOf(PushSubscriptionRoute), keepsStack = true),
            resolver().resolve(DeepLink.PushSubscriptionSubscribe),
        )
    }

    @Test
    fun theNetworkAuditOpensOnlyWithItsFlag() = runTest {
        assertEquals(LinkTarget(TopLevelDestination.SETTINGS, listOf(NetworkAuditRoute)), resolver().resolve(DeepLink.NetworkAudit))
        assertEquals(onNow(), resolver(isAuditOn = false).resolve(DeepLink.NetworkAudit))
    }

    @Test
    fun anAppOpensInItsStore() = runTest {
        lookup.accounts =
            listOf(account("a", ProviderType.APPLE), account("g", ProviderType.GOOGLE_PLAY), account("f", ProviderType.FIREBASE))
        lookup.apps = listOf(app("a", "1"))
        lookup.playApps = setOf("g" to "com.example.play")
        assertEquals(onNow(AppStoreAppRoute("a", "1")), resolver().resolve(DeepLink.App("a", "1")))
        assertEquals(onNow(GooglePlayAppRoute("g", "com.example.play")), resolver().resolve(DeepLink.App("g", "com.example.play")))
        assertNull(resolver().resolve(DeepLink.App("a", "2")), "the app is gone")
        assertNull(resolver().resolve(DeepLink.App("gone", "1")), "the account is gone")
        assertNull(resolver().resolve(DeepLink.App("f", "1")), "Firebase has no apps")
    }

    @Test
    fun aReviewNeedsItsAppToo() = runTest {
        lookup.accounts = listOf(account("a", ProviderType.APPLE))
        lookup.apps = listOf(app("a", "1"))
        lookup.reviews = setOf("r1")
        assertEquals(onNow(ReviewRoute("a", "1", "r1")), resolver().resolve(DeepLink.Review("a", "1", "r1")))
        assertNull(resolver().resolve(DeepLink.Review("a", "1", "r2")))
        assertNull(resolver().resolve(DeepLink.Review("a", "2", "r1")))
    }

    @Test
    fun revenueIsReachedThroughTheApp() = runTest {
        lookup.accounts = listOf(account("a", ProviderType.APPLE), account("g", ProviderType.GOOGLE_PLAY))
        lookup.apps = listOf(app("a", "1"))
        lookup.playApps = setOf("g" to "com.example.play")
        assertEquals(
            onNow(AppStoreAppsRoute("a"), AppStoreAppRoute("a", "1"), RevenueRoute("a", "1")),
            resolver().resolve(DeepLink.Revenue("a", "1")),
        )
        assertEquals(
            onNow(GooglePlayAppsRoute("g"), GooglePlayAppRoute("g", "com.example.play"), RevenueRoute("g", "com.example.play")),
            resolver().resolve(DeepLink.Revenue("g", "com.example.play")),
        )
        assertEquals(onNow(), resolver().resolve(DeepLink.Revenue("a", "gone")))
    }

    @Test
    fun reimportOpensTheAccounts() = runTest {
        lookup.accounts = listOf(account("a", ProviderType.APPLE, isExpired = true))
        assertEquals(onNow(AccountsRoute("a")), resolver().resolve(DeepLink.Reimport("a")))
        assertNull(resolver().resolve(DeepLink.Reimport("gone")))
    }

    @Test
    fun analyticsNeedsAFirebaseAccount() = runTest {
        lookup.accounts = listOf(account("f", ProviderType.FIREBASE), account("a", ProviderType.APPLE))
        assertEquals(
            onNow(FirebaseProjectsRoute("f"), FirebaseAnalyticsRoute("f", "p")),
            resolver().resolve(DeepLink.AnalyticsDashboard("f", "p")),
        )
        assertEquals(onNow(), resolver().resolve(DeepLink.AnalyticsDashboard("a", "p")))
        assertEquals(onNow(), resolver().resolve(DeepLink.AnalyticsDashboard("gone", "p")))
    }

    @Test
    fun testFlightGoesAsDeepAsItCan() = runTest {
        assertEquals(onNow(), resolver().resolve(DeepLink.TestFlight), "no account")

        lookup.accounts = listOf(account("a", ProviderType.APPLE), account("x", ProviderType.APPLE, isExpired = true))
        lookup.apps = listOf(app("a", "1"), app("a", "old", isArchived = true), app("x", "2"))
        assertEquals(
            onNow(AppStoreAppsRoute("a"), AppStoreAppRoute("a", "1"), TestFlightRoute("a", "1")),
            resolver().resolve(DeepLink.TestFlight),
            "one app that can be tested",
        )

        lookup.apps += app("a", "3")
        assertEquals(onNow(AppStoreAppsRoute("a")), resolver().resolve(DeepLink.TestFlight), "one account, two apps")

        lookup.accounts += account("b", ProviderType.APPLE)
        assertEquals(onNow(AccountsRoute()), resolver().resolve(DeepLink.TestFlight), "two accounts")

        lookup.accounts = listOf(account("n", ProviderType.APPLE, rules = AccountRules()))
        assertEquals(onNow(AccountsRoute()), resolver().resolve(DeepLink.TestFlight), "not allowed to")
    }

    @Test
    fun testFlightKeepsToTheAppsOfTheAccount() = runTest {
        lookup.accounts = listOf(account("a", ProviderType.APPLE, scope = listOf("com.example.2")))
        lookup.apps = listOf(app("a", "1"), app("a", "2"))
        assertEquals(TestFlightRoute("a", "2"), resolver().resolve(DeepLink.TestFlight)?.routes?.last())
    }

    @Test
    fun remoteConfigOpensTheOnlyProject() = runTest {
        assertEquals(onNow(), resolver().resolve(DeepLink.RemoteConfig))
        lookup.accounts = listOf(account("f", ProviderType.FIREBASE))
        assertEquals(onNow(FirebaseProjectsRoute("f")), resolver().resolve(DeepLink.RemoteConfig))
        lookup.accounts = listOf(account("f", ProviderType.FIREBASE, scope = listOf("p")))
        assertEquals(onNow(FirebaseProjectsRoute("f"), RemoteConfigRoute("f", "p")), resolver().resolve(DeepLink.RemoteConfig))
        lookup.accounts += account("g", ProviderType.FIREBASE)
        assertEquals(onNow(AccountsRoute()), resolver().resolve(DeepLink.RemoteConfig))
        lookup.accounts = listOf(account("f", ProviderType.FIREBASE, isExpired = true))
        assertEquals(onNow(AccountsRoute()), resolver().resolve(DeepLink.RemoteConfig))
    }

    @Test
    fun certificatesNeedOneAccountThatMaySeeThem() = runTest {
        assertEquals(onNow(), resolver().resolve(DeepLink.Certificates))
        lookup.accounts = listOf(account("a", ProviderType.APPLE), account("n", ProviderType.APPLE, rules = AccountRules()))
        assertEquals(onNow(CertificatesRoute("a")), resolver().resolve(DeepLink.Certificates))
        lookup.accounts += account("b", ProviderType.APPLE)
        assertEquals(onNow(AccountsRoute()), resolver().resolve(DeepLink.Certificates))
    }

    @Test
    fun aRunComesFromTheDeviceOrFromItsHost() = runTest {
        lookup.accounts = listOf(account("h", ProviderType.GITHUB))
        lookup.snapshots = mapOf(("h" to REPOSITORY) to snapshot(runId = "7"))
        val stored = onNow(PipelineRunRoute("h", REPOSITORY, "7"))
        assertEquals(stored, resolver().resolve(DeepLink.PipelineRun("h", REPOSITORY, "7")))
        assertEquals(onNow(), resolver().resolve(DeepLink.PipelineRun("h", REPOSITORY, "8")))
        assertEquals(
            onNow(PipelineRunRoute("h", REPOSITORY, "8")),
            resolver(remoteRuns = true).resolve(DeepLink.PipelineRun("h", REPOSITORY, "8")),
        )
        assertEquals(onNow(), resolver(remoteRuns = true).resolve(DeepLink.PipelineRun("gone", REPOSITORY, "8")))
    }

    @Test
    fun aDeliveryFallsBackToItsRunOnTheDevice() = runTest {
        lookup.accounts = listOf(account("h", ProviderType.GITHUB))
        lookup.snapshots = mapOf(("h" to REPOSITORY) to snapshot(runId = "7"))
        val link = DeepLink.Delivery("h", REPOSITORY, "7")
        assertEquals(onNow(DeliveryRoute("h", REPOSITORY, "7")), resolver(deliveries = true).resolve(link))
        assertEquals(onNow(PipelineRunRoute("h", REPOSITORY, "7")), resolver().resolve(link))
        assertEquals(onNow(), resolver(remoteRuns = true).resolve(DeepLink.Delivery("h", REPOSITORY, "8")))
    }

    @Test
    fun aRepositoryOpensInAnAccountOfItsHost() = runTest {
        lookup.accounts =
            listOf(account("h", ProviderType.GITHUB), account("l", ProviderType.GITLAB), account("z", ProviderType.AZURE_DEV_OPS))
        assertEquals(onNow(RepositoryRoute("h", REPOSITORY)), resolver().resolve(DeepLink.Repository("h", REPOSITORY)))
        assertEquals(onNow(PullRequestRoute("h", REPOSITORY, 4)), resolver().resolve(DeepLink.PullRequest("h", REPOSITORY, 4)))
        assertEquals(onNow(), resolver().resolve(DeepLink.Repository("l", REPOSITORY)), "another host")
        assertEquals(onNow(), resolver().resolve(DeepLink.Repository("h", "github:owner")), "not a repository")
        assertEquals(onNow(), resolver().resolve(DeepLink.Repository("h", "owner/app")), "no host")
        assertEquals(
            onNow(RepositoryRoute("l", "gitlab:group/sub/app")),
            resolver().resolve(DeepLink.Repository("l", "gitlab:group/sub/app")),
        )
        val azure = "azureDevOps:project/app"
        assertEquals(onNow(), resolver().resolve(DeepLink.Repository("z", azure)), "its id is not on the device")
        lookup.repositories = setOf("z" to azure)
        assertEquals(onNow(RepositoryRoute("z", azure)), resolver().resolve(DeepLink.Repository("z", azure)))
    }

    private fun snapshot(runId: String) = CodeHostRepositorySnapshot(
        accountId = "h",
        repository = CodeRepository(CodeHostKind.GITHUB, "1", "owner/app", "app", visibility = CodeRepositoryVisibility.PRIVATE),
        runs = listOf(CodePipelineRun(runId, state = CodePipelineState.COMPLETED, rawStatus = "completed")),
        fetchedAt = now,
    )

    private companion object {
        const val REPOSITORY = "github:owner/app"
    }
}

internal class FakeLinkLookup : LinkLookup {
    var accounts = listOf<AccountModel>()
    var apps = listOf<AppModel>()
    var playApps = setOf<Pair<String, String>>()
    var reviews = setOf<String>()
    var snapshots = mapOf<Pair<String, String>, CodeHostRepositorySnapshot>()
    var repositories = setOf<Pair<String, String>>()

    override suspend fun accounts() = accounts

    override suspend fun appStoreApps(accountId: String) = apps.filter { it.accountId == accountId }

    override suspend fun hasGooglePlayApp(accountId: String, packageName: String) = accountId to packageName in playApps

    override suspend fun hasReview(accountId: String, appId: String, reviewId: String) = reviewId in reviews

    override suspend fun repositorySnapshot(accountId: String, repositoryId: String) = snapshots[accountId to repositoryId]

    override suspend fun knowsRepository(accountId: String, repositoryId: String) = accountId to repositoryId in repositories
}
