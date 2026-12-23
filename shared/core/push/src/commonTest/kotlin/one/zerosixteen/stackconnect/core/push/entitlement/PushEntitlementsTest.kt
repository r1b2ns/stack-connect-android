package one.zerosixteen.stackconnect.core.push.entitlement

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayFixture
import one.zerosixteen.stackconnect.core.push.relay.RelayPurchase
import one.zerosixteen.stackconnect.core.push.relay.RelayResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PushEntitlementsTest {
    private class Store : PushStore {
        var owned: List<StoreSubscription>? = emptyList()
        override val changes = MutableSharedFlow<Unit>()

        override suspend fun subscriptions() = owned

        override fun openManagement() = Unit
    }

    private class Subject(scope: TestScope) {
        val relay = RelayFixture()
        val store = Store()
        val events = mutableListOf<AnalyticsEvent>()
        val entitlements = RelayPushEntitlements(
            relay.client,
            store,
            relay.preferences,
            object : AnalyticsTracker {
                override fun track(event: AnalyticsEvent) {
                    events += event
                }
            },
            scope.backgroundScope,
            relay.clock,
        )

        /** What the push service says of the subscription, in both of its answers. */
        fun answers(canPush: Boolean, entitlement: String?, acknowledged: Boolean = true) {
            val part = entitlement?.let { ""","entitlement":$it""" }.orEmpty()
            relay.server.route = { request ->
                val body = if (request.path == "/v1/entitlements") {
                    """{"ownerId":"owner-1","canPush":$canPush,"acknowledged":$acknowledged$part}"""
                } else {
                    """{"ownerId":"owner-1","deviceId":"device-1","environment":"sandbox","canPush":$canPush,"hasAlertToken":true$part}"""
                }
                RelayResponse(200, body)
            }
        }
    }

    private val monthly = StoreSubscription(PushPlan.MONTHLY, RelayPurchase(PushPlan.MONTHLY.productId, "purchase"))
    private val now = Instant.parse("2026-01-15T12:00:00Z")

    private fun entitlement(status: String, vararg more: Pair<String, Any>): String {
        val fields =
            listOf("\"status\":\"$status\"", "\"productId\":\"${PushPlan.YEARLY.productId}\"") + more.map { "\"${it.first}\":${it.second}" }
        return fields.joinToString(",", "{", "}")
    }

    @Test
    fun `nobody registered and nothing bought`() = runTest {
        val subject = Subject(this)
        assertEquals(PushEntitlement.None, subject.entitlements.refresh())
        assertTrue(
            subject.relay.server.requests
                .isEmpty(),
        )
    }

    @Test
    fun `the push service decides, and says how long`() = runTest {
        val subject = Subject(this)
        val _ = subject.relay.client.ensureRegistered()
        val end = now + 30.days
        val seconds = end.epochSeconds
        val plan = PushPlan.YEARLY
        val cases = listOf(
            entitlement("active", "expiresAt" to seconds, "autoRenew" to true) to
                PushEntitlement.Active(plan, PushEntitlement.End.Renews(end)),
            entitlement("active", "expiresAt" to seconds, "autoRenew" to false) to
                PushEntitlement.Active(plan, PushEntitlement.End.Expires(end)),
            entitlement("grace", "graceUntil" to seconds) to PushEntitlement.Active(plan, PushEntitlement.End.Grace(end)),
            null to PushEntitlement.Active(null, null),
        )
        for ((answer, expected) in cases) {
            subject.answers(canPush = true, answer)
            assertEquals(expected, subject.entitlements.refresh())
        }
        subject.answers(canPush = false, entitlement("billing_retry"))
        assertEquals(PushEntitlement.Suspended(plan, isPaused = false), subject.entitlements.refresh())
        subject.answers(canPush = false, entitlement("paused"))
        assertEquals(PushEntitlement.Suspended(plan, isPaused = true), subject.entitlements.refresh())
        subject.answers(canPush = false, entitlement("expired", "lapsedAt" to seconds))
        assertEquals(PushEntitlement.Lapsed(end), subject.entitlements.refresh())
        assertFalse(subject.entitlements.state.value.hasAccess)
    }

    @Test
    fun `a purchase the push service does not know is reported`() = runTest {
        val subject = Subject(this)
        subject.store.owned = listOf(monthly)
        subject.answers(canPush = true, entitlement("active"))

        val state = subject.entitlements.refresh()

        assertIs<PushEntitlement.Active>(state)
        assertEquals(listOf("POST /v1/devices", "POST /v1/entitlements"), subject.relay.server.paths)
    }

    @Test
    fun `it waits while Google has not confirmed the purchase`() = runTest {
        val subject = Subject(this)
        subject.store.owned = listOf(monthly)
        subject.answers(canPush = false, null)

        assertEquals(PushEntitlement.Activating, subject.entitlements.refresh())
        assertEquals(PushReport.Reported(canPush = false), subject.entitlements.report(PushReportTrigger.STORE))
    }

    @Test
    fun `a report that failed goes again on the next launch`() = runTest {
        val subject = Subject(this)
        subject.store.owned = listOf(monthly)
        subject.relay.server.isOffline = true

        val report = subject.entitlements.report(PushReportTrigger.STORE)

        assertIs<RelayError.Offline>(assertIs<PushReport.Failed>(report).error)
        assertTrue(subject.relay.preferences.get(PreferenceKeys.pushEntitlementReportPending))
        assertEquals("action", subject.events.single().name)

        subject.relay.server.isOffline = false
        subject.answers(canPush = true, entitlement("active"))
        subject.entitlements.start()
        runCurrent()

        assertFalse(subject.relay.preferences.get(PreferenceKeys.pushEntitlementReportPending))
        assertTrue(subject.entitlements.state.value.hasAccess)
    }

    @Test
    fun `a purchase Google was not told of yet is reported on each launch`() = runTest {
        val subject = Subject(this)
        subject.store.owned = listOf(monthly)
        subject.answers(canPush = true, entitlement("active"), acknowledged = false)

        assertEquals(PushReport.Reported(canPush = true), subject.entitlements.report(PushReportTrigger.STORE))

        assertTrue(subject.relay.preferences.get(PreferenceKeys.pushEntitlementReportPending))
    }

    @Test
    fun `a change of the store does not register a device`() = runTest {
        val subject = Subject(this)
        assertEquals(PushReport.Skipped, subject.entitlements.report(PushReportTrigger.STORE_CHANGE))
        assertTrue(
            subject.relay.server.requests
                .isEmpty(),
        )
    }

    @Test
    fun `without a connection the last answer counts until its end`() = runTest {
        val subject = Subject(this)
        val _ = subject.relay.client.ensureRegistered()
        subject.answers(canPush = true, entitlement("active", "expiresAt" to (now + 2.days).epochSeconds))
        val _ = subject.entitlements.refresh()
        subject.relay.server.isOffline = true

        assertTrue(subject.entitlements.refresh().hasAccess)

        subject.relay.clock.advanceBy(3.days)
        assertIs<PushEntitlement.Unreadable>(subject.entitlements.refresh())
    }

    @Test
    fun `a purchase carries the owner of the device`() = runTest {
        val subject = Subject(this)
        assertEquals("owner-1", subject.entitlements.accountId())
        subject.relay.server.isOffline = true
        assertEquals("owner-1", subject.entitlements.accountId())
    }
}
