package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.fakedata.push.FAKE_PUSH_ADDRESS
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes

/** Thirty days of sales of one app in one store. */
internal class RevenueCatalog(
    private val provider: RevenueEventProvider,
    private val accountId: String,
    private val appId: String,
    private val clock: FakeClock,
) {
    private class Product(val id: String, val prices: Map<String, Long>)

    private var state = if (provider == RevenueEventProvider.APP_STORE) 7L else 11L

    /** Lehmer: the same numbers as on iOS. */
    private fun random(): Double {
        state = state * 16_807 % 2_147_483_647
        return (state - 1) / 2_147_483_646.0
    }

    fun events(): List<RevenueEvent> {
        state = if (provider == RevenueEventProvider.APP_STORE) 7L else 11L
        val events = recent.mapIndexedTo(mutableListOf()) { index, (minutesAgo, kind) -> event(index, kind, minutesAgo) }
        var minutesAgo = 140.0
        while (minutesAgo < 30 * 24 * 60) {
            events += event(events.size, kind(random()), minutesAgo)
            minutesAgo += 20 + (random() * 120).roundToInt()
        }
        return events
    }

    private fun kind(draw: Double) = when {
        draw < 0.34 -> RevenueEventKind.NEW_SUBSCRIPTION
        draw < 0.62 -> RevenueEventKind.RENEWAL
        draw < 0.76 -> RevenueEventKind.PURCHASE
        draw < 0.83 -> RevenueEventKind.REFUND
        draw < 0.94 -> RevenueEventKind.CANCELLATION
        else -> RevenueEventKind.BILLING_PROBLEM
    }

    private fun event(index: Int, kind: RevenueEventKind, minutesAgo: Double): RevenueEvent {
        var product = when {
            kind == RevenueEventKind.PURCHASE -> lifetime
            random() < 0.55 -> monthly
            else -> yearly
        }
        if (kind == RevenueEventKind.REFUND && random() < 0.3) product = lifetime
        val serial = (2_000_000_800_000_000 + index * 7_919L).toString()
        val event = RevenueEvent(
            id = "fake.${provider.raw}.$index",
            provider = provider,
            accountId = accountId,
            appId = appId,
            kind = kind,
            productId = product.id,
            date = clock.now - minutesAgo.minutes,
        )
        if (provider == RevenueEventProvider.GOOGLE_PLAY) {
            return event.copy(orderId = "GPA.3389-${serial.takeLast(4)}-${serial.takeLast(9).take(5)}")
        }
        val (storefront, currency) = storefronts[(random() * storefronts.size).toInt() % storefronts.size]
        return event.copy(
            price = product.prices[currency],
            currency = currency,
            storefront = storefront,
            transactionId = serial,
            isSandbox = index == 9,
        )
    }

    /** What makes the alerts of these sales look turned on. The address cannot be reached. */
    fun hook(appName: String): PushHook {
        val isPlay = provider == RevenueEventProvider.GOOGLE_PLAY
        val id = if (isPlay) "fake-play-revenue-northwind" else APP_STORE_HOOK
        return PushHook(
            hookId = id,
            kind = if (isPlay) PushHookKind.GOOGLE_PLAY_REVENUE else PushHookKind.APP_STORE_REVENUE,
            accountId = accountId,
            apps = listOf(PushHookApp(appId, appName)),
            url = if (isPlay) null else APP_STORE_HOOK_URL,
            enabledAt = clock.daysAgo(45.0),
            projectId = if (isPlay) PlayCatalog.PROJECT_ID else null,
            subscriptionId = if (isPlay) "stackconnect-$id" else null,
            testReceived = isPlay,
            lastTestAt = if (isPlay) clock.daysAgo(45.0) else null,
        )
    }

    companion object {
        private const val APP_STORE_HOOK = "fake-revenue-trailhead"
        const val APP_STORE_HOOK_URL = "$FAKE_PUSH_ADDRESS/assn/$APP_STORE_HOOK"
        private val recent = listOf(
            3.0 to RevenueEventKind.NEW_SUBSCRIPTION,
            17.0 to RevenueEventKind.RENEWAL,
            41.0 to RevenueEventKind.PURCHASE,
            66.0 to RevenueEventKind.REFUND,
            95.0 to RevenueEventKind.CANCELLATION,
            118.0 to RevenueEventKind.BILLING_PROBLEM,
        )
        private val monthly = Product("trailhead.pro.monthly", mapOf("EUR" to 1_990, "USD" to 1_990, "BRL" to 9_900, "JPY" to 300_000))
        private val yearly = Product("trailhead.pro.yearly", mapOf("EUR" to 9_990, "USD" to 9_990, "BRL" to 49_900, "JPY" to 1_500_000))
        private val lifetime = Product("trailhead.lifetime", mapOf("EUR" to 24_990, "USD" to 24_990, "BRL" to 129_900, "JPY" to 3_800_000))
        private val storefronts = listOf(
            "DEU" to "EUR",
            "USA" to "USD",
            "BRA" to "BRL",
            "FRA" to "EUR",
            "JPN" to "JPY",
            "ESP" to "EUR",
            "ITA" to "EUR",
            "NLD" to "EUR",
        )
    }
}
