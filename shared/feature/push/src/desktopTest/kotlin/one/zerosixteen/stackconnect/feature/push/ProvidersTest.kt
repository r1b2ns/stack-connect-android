package one.zerosixteen.stackconnect.feature.push

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.push.hooks.AlertPreferences
import one.zerosixteen.stackconnect.core.push.hooks.PlayAlertKind
import one.zerosixteen.stackconnect.core.push.relay.RelayResponse
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.push.appstore.AppStorePushViewModel
import one.zerosixteen.stackconnect.feature.push.appstore.DeliveryState
import one.zerosixteen.stackconnect.feature.push.appstore.revenueKey
import one.zerosixteen.stackconnect.feature.push.appstore.testKey
import one.zerosixteen.stackconnect.feature.push.code.CodePushViewModel
import one.zerosixteen.stackconnect.feature.push.common.ProviderViewModel
import one.zerosixteen.stackconnect.feature.push.common.PushStatus
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayPushViewModel
import one.zerosixteen.stackconnect.feature.push.googleplay.PlaySetup
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val LEDGER = "6479201102"
private const val TRAILHEAD_IOS = "github:northwind-labs/trailhead-ios"

class ProvidersTest {
    private fun Demo.appStore(target: PushTarget = PushTarget.of(ProviderType.APPLE)) =
        keep(AppStorePushViewModel(target, koin.get(), koin.get())).also { it.onResume() }

    private fun Demo.play(target: PushTarget = PushTarget.of(ProviderType.GOOGLE_PLAY)) =
        keep(PlayPushViewModel(target, koin.get(), koin.get())).also { it.onResume() }

    private fun Demo.code(target: PushTarget = PushTarget.of(ProviderType.GITHUB)) =
        keep(CodePushViewModel(target, koin.get(), koin.get())).also { it.onResume() }

    private suspend fun ProviderViewModel.settled() = conditions.until { it.canTurnOn && it.switches.isAvailable }

    @Test
    fun anAppGoesToReceivingOnlyAfterItIsOn() = demoTest {
        val model = appStore()
        model.settled()
        val row = model.state
            .until { it != null }!!
            .rows
            .first { it.appId == LEDGER }
        assertFalse(row.isOn)
        model.onApp(row, isOn = true)
        // The row is on as soon as the webhook is stored, a moment before anything is known of its deliveries.
        val on = model.state
            .until { alerts -> alerts!!.receiving.any { it.appId == LEDGER && it.delivery != null } }!!
            .receiving
            .first { it.appId == LEDGER }
        assertEquals(DeliveryState.Last(null), on.delivery)
        assertEquals(1, count(AnalyticsAction.ENABLE_APP_STORE_PUSH))

        model.conditions.until { row.key !in it.rows.busy }
        model.onSendTest(on)
        model.state.until { alerts -> alerts!!.receiving.any { it.appId == LEDGER && it.delivery == DeliveryState.TestSent } }
        model.onRefresh()
        model.state.until { alerts ->
            alerts!!.receiving.any { it.appId == LEDGER && (it.delivery as? DeliveryState.Last)?.delivery != null }
        }

        model.conditions.until { !it.isRefreshing }
        model.onApp(on, isOn = false)
        model.state.until { alerts -> alerts!!.receiving.none { it.appId == LEDGER } }
    }

    @Test
    fun aWebhookDeletedInAppStoreConnectIsMadeAgain() = demoTest {
        val model = appStore(PushTarget("apple", APP_STORE, LEDGER))
        model.settled()
        model.onApp(
            model.state
                .until { it?.rows?.size == 1 }!!
                .rows
                .first(),
            isOn = true,
        )
        val row = model.state
            .until { it!!.receiving.isNotEmpty() }!!
            .receiving
            .first()
        val connection = koin.get<AccountConnections>().appStore(APP_STORE).getOrThrow()
        val webhook = connection.webhooks(LEDGER).getOrThrow().single { it.url == row.hook!!.hook.url }
        connection.deleteWebhook(webhook.id).getOrThrow()

        model.onSendTest(row)
        val removed = model.state
            .until { it!!.receiving.first().delivery == DeliveryState.Removed }!!
            .receiving
            .first()
        model.conditions.until { row.testKey !in it.rows.busy }
        model.onRecreate(removed)
        model.state.until { it!!.receiving.first().delivery == DeliveryState.Last(null) }
        assertEquals(1, count(AnalyticsAction.RECREATE_APP_STORE_PUSH))
    }

    @Test
    fun aFailureStaysInItsRowAndCanBeTriedAgain() = demoTest {
        val model = appStore(PushTarget("apple", APP_STORE, LEDGER))
        model.settled()
        relay.answer = { request -> RelayResponse(500, "{}").takeIf { request.path == "/v1/asc-hooks" && request.method == "POST" } }
        val row = model.state
            .until { it?.rows?.size == 1 }!!
            .rows
            .first()
        model.onApp(row, isOn = true)
        val problem = model.conditions
            .until { row.key in it.rows.problems }
            .rows.problems
            .getValue(row.key)
        assertTrue(problem.canRetry)
        assertTrue(
            model.state.value!!
                .receiving
                .isEmpty(),
        )

        relay.answer = { null }
        model.onRetry(row.key)
        model.state.until { it!!.receiving.isNotEmpty() }
        assertNull(
            model.conditions
                .until { row.key !in it.rows.busy }
                .rows.problems[row.key],
        )
    }

    @Test
    fun theAddressOfAnotherServerIsNeverReplaced() = demoTest {
        val model = appStore()
        model.settled()
        // The demo starts with one app that tells StackConnect of its sales, and one with a server of its own.
        val rows = model.state.until { alerts -> alerts?.receiving.orEmpty().any { it.appId == "6479201101" } }!!.rows
        val other = rows.first { it.appId == "6479201103" }
        model.onRevenue(other, isOn = true)
        val conditions = model.conditions.until { other.revenueKey in it.rows.problems }
        assertFalse(
            conditions.rows.problems
                .getValue(other.revenueKey)
                .canRetry,
        )
        assertNull(
            model.state.value!!
                .rows
                .first { it.appId == other.appId }
                .revenueHook,
        )
        assertTrue(
            conditions.rows.problems.keys
                .none { it.startsWith("$APP_STORE|6479201101") },
            "its address is still ours",
        )
    }

    @Test
    fun withoutASubscriptionNothingTurnsOnAndTheScreenSaysWhy() = demoTest(plan = FakePushPlan.NONE) {
        val model = appStore()
        val conditions = model.conditions.until { it.status == PushStatus.NeedsSubscription }
        assertFalse(conditions.canTurnOn)
    }

    @Test
    fun theSalesOfGooglePlayWaitForPlayConsole() = demoTest {
        val model = play(PushTarget("googlePlay", PLAY))
        model.settled()
        val seeded = model.state
            .until { it?.accounts?.size == 1 }!!
            .accounts
            .first()
        if (seeded.hook != null) {
            model.onRevenue(seeded, isOn = false)
            model.state.until { it!!.accounts.first().hook == null }
            model.conditions.until { seeded.revenueKey !in it.rows.busy }
        }
        model.onRevenue(
            model.state.value!!
                .accounts
                .first(),
            isOn = true,
        )
        val setup = assertNotNull(model.setup.until { it != null })
        assertTrue(setup.topic.endsWith("/topics/stackconnect-play-rtdn"))
        assertTrue(setup.topic in setup.request.text())
        assertEquals(PlaySetup.Test.Waiting, setup.test)
        model.onSetupShown()
        model.setup.until { it?.test == PlaySetup.Test.Received }
        model.onCloseSetup()
        assertNull(model.setup.value)
        assertTrue(
            model.state
                .until {
                    it!!
                        .accounts
                        .first()
                        .hook
                        ?.testReceived == true
                }!!
                .accounts
                .first()
                .hook!!
                .testReceived,
        )
    }

    @Test
    fun renewalsOfGooglePlayAlsoTurnTheirAlertOn() = demoTest {
        val model = play(PushTarget("googlePlay", PLAY))
        model.settled()
        val row = model.state
            .until { it?.accounts?.firstOrNull()?.hook != null }!!
            .accounts
            .first()
        model.onKind(row, PlayAlertKind.RENEWAL, isOn = true)
        model.state.until { PlayAlertKind.RENEWAL.isOn(it!!.accounts.first().hook!!) }
        koin.get<AlertPreferences>().current.until { it[PushAlertCategory.REVENUE_RENEWALS] == true }
    }

    @Test
    fun theReleaseAlertsNeedNoSubscription() = demoTest(plan = FakePushPlan.NONE) {
        val model = play(PushTarget("googlePlay", PLAY))
        val row = model.state
            .until { it?.accounts?.size == 1 }!!
            .accounts
            .first()
        model.onReleaseAlerts(row, isOn = !row.hasReleaseAlerts)
        model.state.until { it!!.accounts.first().hasReleaseAlerts != row.hasReleaseAlerts }
    }

    @Test
    fun theRunsOfARepositoryKeepTheirScopeWhileItIsOff() = demoTest {
        val model = code(PushTarget("github", GITHUB, TRAILHEAD_IOS))
        model.settled()
        val row = model.state
            .until { it?.rows?.size == 1 }!!
            .rows
            .first()
        assertEquals("trailhead-ios", model.state.value!!.title)
        if (!row.isOn) model.onRepository(row, isOn = true)
        val on = model.state
            .until { it!!.receiving.isNotEmpty() }!!
            .receiving
            .first()
        model.conditions.until { on.key !in it.rows.busy }
        model.onScope(on, CIPushScope.ALL)
        val all = model.state
            .until {
                it!!
                    .receiving
                    .first()
                    .subscription!!
                    .scope == CIPushScope.ALL
            }!!
            .receiving
            .first()
        model.conditions.until { on.key !in it.rows.busy }
        model.onRepository(all, isOn = false)
        val off = model.state
            .until { it!!.receiving.isEmpty() }!!
            .rows
            .first()
        assertEquals(CIPushScope.ALL, off.scope)
    }

    @Test
    fun anAzureTokenIsExplainedOnceAndTriedAgainAfterTheWizard() = demoTest {
        val target = PushTarget("azureDevOps", AZURE, "azureDevOps:northwind/Mobile/Trailhead")
        val model = code(target)
        model.settled()
        var isRefused = true
        relay.answer =
            { request -> RelayResponse(501, "{}").takeIf { isRefused && request.path == "/v1/hooks" && request.method == "POST" } }
        val row = model.state
            .until { it?.rows?.size == 1 }!!
            .rows
            .first()
        model.onRepository(row, isOn = true)
        // The service refuses, not the host: the token is not to blame.
        model.conditions.until { row.key in it.rows.problems }
        assertNull(model.tokenQuestion.value)
        isRefused = false
        model.onRetry(row.key)
        model.state.until { it!!.receiving.isNotEmpty() }
    }

    @Test
    fun aSwitchGoesBackWhenThePushServiceRefuses() = demoTest {
        val model = code()
        val before = model.settled().switches.isOn(PushAlertCategory.STAR)
        relay.answer = { request -> RelayResponse(500, "{}").takeIf { request.path == "/v1/alert-prefs" && request.method == "PUT" } }
        model.onCategory(PushAlertCategory.STAR, !before)
        val failed = model.conditions.until { it.switches.problem != null }
        assertEquals(before, failed.switches.isOn(PushAlertCategory.STAR))
        relay.answer = { null }
        model.onCategory(PushAlertCategory.STAR, !before)
        val saved = model.conditions.until { it.switches.problem == null && it.switches.saving.isEmpty() }
        assertEquals(!before, saved.switches.isOn(PushAlertCategory.STAR))
        assertEquals(2, count(AnalyticsAction.TOGGLE_ALERT_CATEGORY))
    }

    @Test
    fun theDemoHasSomethingForEveryProvider() = demoTest {
        assertIs<Any>(koin.get<AlertPreferences>().current.first())
        listOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS).forEach { provider ->
            val alerts = code(PushTarget.of(provider)).state.until { it != null }!!
            assertTrue(alerts.hasAccounts && alerts.rows.isNotEmpty(), provider.raw)
        }
    }

    @Test
    fun anArchivedAppShowsWhereItWasAskedFor() = demoTest {
        val apps = koin.get<AppStoreAppRepository>()
        val _ = apps.setArchived(apps.observeApps().first().first { it.id == LEDGER }, isArchived = true)
        val all = appStore().state.until { it != null && it.rows.isNotEmpty() }!!
        assertTrue(all.rows.none { it.appId == LEDGER })
        val one = appStore(PushTarget("apple", APP_STORE, LEDGER)).state.until { it?.rows?.size == 1 }!!
        assertEquals(LEDGER, one.rows.single().appId)
    }

    @Test
    fun aTokenThatStillLacksTheScopeIsExplainedAtEachTry() = demoTest {
        val connections = koin.get<CodeHostConnections>()
        var isRefused = true
        val refusing = object : CodeHostConnections {
            override suspend fun codeHost(accountId: String): Outcome<CodeHostConnection> =
                if (isRefused) Outcome.Failure(AppError.Forbidden()) else connections.codeHost(accountId)
        }
        koin.loadModules(listOf(module { single<CodeHostConnections> { refusing } }))
        val model = code(PushTarget("azureDevOps", AZURE, "azureDevOps:northwind/Mobile/Trailhead"))
        model.settled()
        val row = model.state
            .until { it?.rows?.size == 1 }!!
            .rows
            .first()
        model.onRepository(row, isOn = true)
        model.tokenQuestion.until { it != null }
        model.onDismissToken()
        model.conditions.until { row.key in it.rows.problems && row.key !in it.rows.busy }
        model.onRetry(row.key)
        model.tokenQuestion.until { it != null }

        // The new token is no better: the row says so, and the sheet waits for the next try.
        model.conditions.until { row.key !in it.rows.busy }
        model.onUpdateToken()
        model.onReturn()
        model.conditions.until { row.key in it.rows.problems && row.key !in it.rows.busy }
        assertNull(model.tokenQuestion.value)

        isRefused = false
        model.onRetry(row.key)
        model.state.until { it!!.receiving.isNotEmpty() }
    }
}
