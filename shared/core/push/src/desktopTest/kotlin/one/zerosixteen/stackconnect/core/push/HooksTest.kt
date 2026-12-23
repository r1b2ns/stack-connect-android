package one.zerosixteen.stackconnect.core.push

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.fakedata.push.FAKE_PUSH_ADDRESS
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.push.hooks.AlertPreferences
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreDelivery
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreRevenueOutcome
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreRevenuePush
import one.zerosixteen.stackconnect.core.push.hooks.CodePush
import one.zerosixteen.stackconnect.core.push.hooks.HookKeeper
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess
import one.zerosixteen.stackconnect.core.push.hooks.PlayAlertKind
import one.zerosixteen.stackconnect.core.push.hooks.PlayRevenuePush
import one.zerosixteen.stackconnect.core.push.hooks.PushAccountHooks
import one.zerosixteen.stackconnect.core.push.hooks.PushDevice
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.push.relay.RelayResponse
import one.zerosixteen.stackconnect.core.push.relay.RelayStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TRAILHEAD_IOS = "northwind-labs/trailhead-ios"
private val ledger = PushHookApp("6479201102", "Ledger")

class HooksTest {
    private suspend fun PushDemo.webhooks(accountId: String, path: String) = koin
        .get<CodeHostConnections>()
        .codeHost(accountId)
        .getOrThrow()
        .webhooks
        .list(repository(accountId, path))
        .getOrThrow()

    @Test
    fun aRepositoryGetsOneWebhookAndLosesItAgain() = pushTest {
        val push = koin.get<CodePush>()
        val before = webhooks(GITHUB, TRAILHEAD_IOS).size
        val subscription = push.enable(GITHUB, repository(GITHUB, TRAILHEAD_IOS), CIPushScope.MINE)

        val made = webhooks(GITHUB, TRAILHEAD_IOS).single { it.url == subscription.hookUrl }
        assertTrue("workflow_run" in made.events && "pull_request" in made.events, made.events.toString())
        assertFalse("star" in made.events)
        assertEquals(listOf(subscription.repositoryId), push.subscriptions.first().map { it.repositoryId })

        val changed = push.enable(GITHUB, repository(GITHUB, TRAILHEAD_IOS), CIPushScope.ALL)
        assertEquals(CIPushScope.ALL, changed.scope)
        assertEquals(subscription.hookId, changed.hookId)
        assertEquals(before + 1, webhooks(GITHUB, TRAILHEAD_IOS).size)

        assertNull(push.disable(changed))
        assertEquals(before, webhooks(GITHUB, TRAILHEAD_IOS).size)
        assertTrue(push.subscriptions.first().isEmpty())
        assertTrue("DELETE /v1/hooks/${subscription.hookId}" in relay.paths)
    }

    @Test
    fun aHostThatRefusesLeavesNothingBehind() = pushTest {
        relay.answer = { request -> RelayResponse(501, "{}").takeIf { request.path == "/v1/hooks" && request.method == "POST" } }
        val failure = assertFailsWith<PushFailure> {
            koin.get<CodePush>().enable(GITLAB, repository(GITLAB, "northwind/platform/api-gateway"), CIPushScope.MINE)
        }
        assertFalse(failure.isRetryable)
        assertTrue(
            koin
                .get<CodePush>()
                .subscriptions
                .first()
                .isEmpty(),
        )
        assertTrue(webhooks(GITLAB, "northwind/platform/api-gateway").none { it.url.orEmpty().startsWith(FAKE_PUSH_ADDRESS) })
    }

    @Test
    fun aCategoryChangesTheEventsOfEveryWebhook() = pushTest {
        val subscription = koin.get<CodePush>().enable(GITHUB, repository(GITHUB, TRAILHEAD_IOS), CIPushScope.MINE)
        val saved = koin.get<HookKeeper>().setPreferences(mapOf(PushAlertCategory.STAR to true, PushAlertCategory.RELEASE to false))
        assertEquals(true, saved[PushAlertCategory.STAR])
        assertEquals(saved, koin.get<AlertPreferences>().read())
        val events = webhooks(GITHUB, TRAILHEAD_IOS).single { it.url == subscription.hookUrl }.events
        assertTrue("star" in events && "release" !in events, events.toString())
    }

    @Test
    fun azureSharesTheWebhooksOfAProject() = pushTest {
        val push = koin.get<CodePush>()
        val first = push.enable(AZURE, repository(AZURE, "northwind/Mobile/Trailhead"), CIPushScope.MINE)
        val second = push.enable(AZURE, repository(AZURE, "northwind/Mobile/Mosaic Notes"), CIPushScope.MINE)
        assertEquals(first.externalProjectId, second.externalProjectId)
        assertNotNull(first.externalProjectId)

        assertNull(push.disable(first))
        assertTrue(relay.paths.none { it.startsWith("DELETE /v1/azure-project-hooks/") }, "another repository still needs them")
        assertNull(push.disable(second))
        assertEquals(1, relay.paths.count { it.startsWith("DELETE /v1/azure-project-hooks/") })
    }

    @Test
    fun anAppOfTheAppStoreGetsAWebhookThatCanBeTestedAndMadeAgain() = pushTest {
        val push = koin.get<AppStorePush>()
        val hook = push.enable(account(APP_STORE), ledger)
        assertEquals(listOf(ledger), push.apps.first().map { it.app })
        assertNull(push.lastDelivery(account(APP_STORE), hook))

        push.sendTest(account(APP_STORE), hook)
        assertEquals(AppStoreDelivery.State.SUCCEEDED, push.lastDelivery(account(APP_STORE), hook)?.state)

        val connection = koin.get<AccountConnections>().appStore(APP_STORE).getOrThrow()
        val webhook = connection.webhooks(ledger.appId).getOrThrow().single { it.url == hook.url }
        connection.deleteWebhook(webhook.id).getOrThrow()
        val failure = assertFailsWith<PushFailure> { push.lastDelivery(account(APP_STORE), hook) }
        assertEquals(PushFailure.Kind.WEBHOOK_REMOVED, failure.kind)

        val again = push.recreate(account(APP_STORE), hook)
        assertEquals(1, connection.webhooks(ledger.appId).getOrThrow().count { it.url == again.url })
        push.disable(account(APP_STORE), again)
        assertTrue(push.apps.first().isEmpty())
        assertTrue(connection.webhooks(ledger.appId).getOrThrow().none { it.url.orEmpty().startsWith(FAKE_PUSH_ADDRESS) })
    }

    @Test
    fun revenueAlertsTakeOnlyAnAddressThatIsFree() = pushTest {
        val push = koin.get<AppStoreRevenuePush>()
        val account = account(APP_STORE)
        val outcome = assertIs<AppStoreRevenueOutcome.Enabled>(push.enable(account, ledger))
        val connection = koin.get<AccountConnections>().appStore(APP_STORE).getOrThrow()
        val addresses = connection.serverNotificationUrls(ledger.appId).getOrThrow()
        assertEquals(outcome.hook.url, addresses.productionUrl)
        assertEquals(outcome.hook.url, addresses.sandboxUrl)
        assertEquals("V2", addresses.productionVersion)
        assertFalse(push.reconcile(account, outcome.hook))

        push.disable(account, outcome.hook)
        val cleared = connection.serverNotificationUrls(ledger.appId).getOrThrow()
        assertTrue(cleared.productionUrl.isNullOrEmpty() && cleared.sandboxUrl.isNullOrEmpty())
        assertTrue(push.hooks.first().none { it.hookId == outcome.hook.hookId })
    }

    @Test
    fun googlePlayRevenueWaitsForTheTestOfPlayConsole() = pushTest {
        val push = koin.get<PlayRevenuePush>()
        val account = account(PLAY)
        val categories = PlayAlertKind.defaults + (PlayAlertKind.RENEWAL to true)
        val hook = push.enable(account, listOf(PushHookApp("com.northwind.trailhead", "Trailhead")), categories)
        assertFalse(hook.testReceived)
        assertTrue(PlayAlertKind.RENEWAL.isOn(hook))
        assertNull(hook.url, "the address carries a secret and is not kept")
        assertNotNull(hook.projectId)
        assertEquals(
            listOf(hook.hookId),
            push.hooks.first().map { it.hookId },
            "one for each account: it takes the place of the seeded one",
        )

        val tested = assertNotNull(push.awaitTest(hook))
        assertTrue(tested.testReceived)
        push.disable(account, tested)
        assertTrue(push.hooks.first().isEmpty())
    }

    @Test
    fun aDeletedAccountTakesItsWebhooksAlong() = pushTest {
        koin.get<CodePush>().enable(GITHUB, repository(GITHUB, TRAILHEAD_IOS), CIPushScope.MINE)
        val hooks = koin.get<PushAccountHooks>()
        val account = account(GITHUB)
        assertEquals(1, hooks.count(account))
        val removed = hooks.removeAll(account, listOf(repository(GITHUB, TRAILHEAD_IOS)))
        assertEquals(1, removed.total)
        assertTrue(removed.leftovers.isEmpty())
        assertEquals(0, hooks.count(account))
    }

    @Test
    fun aNewOwnerMakesEveryHookAgain() = pushTest {
        val push = koin.get<CodePush>()
        val old = push.enable(GITHUB, repository(GITHUB, TRAILHEAD_IOS), CIPushScope.ALL)
        koin.get<RelayStore>().setHooksLost(true)
        relay.answer = { request ->
            val body = """{"hookId":"new-hook","url":"$FAKE_PUSH_ADDRESS/hooks/new-hook","secret":"s"}"""
            RelayResponse(201, body).takeIf { request.method == "POST" && request.path == "/v1/hooks" }
        }
        koin.get<HookKeeper>().rebuildLost()
        val made = push.subscriptions.first().single()
        assertEquals("new-hook", made.hookId)
        assertEquals(CIPushScope.ALL, made.scope)
        assertEquals(
            listOf(made.hookUrl),
            webhooks(GITHUB, TRAILHEAD_IOS).mapNotNull { it.url }.filter { it.startsWith(FAKE_PUSH_ADDRESS) },
        )
        assertFalse(koin.get<RelayStore>().areHooksLost())
        assertTrue(old.hookUrl != made.hookUrl)
    }

    @Test
    fun withoutThePermissionTheAddressIsTakenBack() = pushTest {
        val access = koin.get<NotificationAccess>() as TestAccess
        access.isAllowed.value = false
        assertTrue(koin.get<PushDevice>().refresh())
        assertNull(koin.get<RelayStore>().lastToken())
        val sent = relay.requests.last { it.method == "PUT" && it.path == "/v1/devices/me" }
        assertTrue("\"alertToken\":null" in sent.body!!.decodeToString())
    }

    @Test
    fun aReasonNeverNamesAnAddress() {
        val reason = AppStoreDelivery.shortReason("Could not reach https://relay.invalid/asc/1 (relay.invalid:443).  Timed out.")
        assertEquals("Could not reach . Timed out", reason)
        assertNull(AppStoreDelivery.shortReason("https://relay.invalid/asc/1"))
        assertEquals(60, AppStoreDelivery.shortReason("x".repeat(90))?.length)
    }
}
