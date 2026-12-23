package one.zerosixteen.stackconnect.core.push.messages

import kotlinx.coroutines.flow.filterNotNull
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.billing_problem_6562
import one.zerosixteen.stackconnect.core.resources.new_purchase
import one.zerosixteen.stackconnect.core.resources.new_subscription_8c8a
import one.zerosixteen.stackconnect.core.resources.refund_3585
import one.zerosixteen.stackconnect.core.resources.sandbox_5b2c
import one.zerosixteen.stackconnect.core.resources.subscription_canceled
import one.zerosixteen.stackconnect.core.resources.subscription_renewed
import one.zerosixteen.stackconnect.core.resources.test_notification_from_the_app_store
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.time.Instant

/** A sale one of the stores told the push service of. */
internal class RevenueAlert private constructor(
    val provider: RevenueEventProvider,
    val hookId: String,
    /** `UNKNOWN` for what is no sale, and for a test. */
    val kind: RevenueEventKind,
    val isTest: Boolean,
    /** The package name. The App Store does not say, the hook does. */
    val appId: String?,
    private val event: String,
    private val productId: String?,
    private val price: Long?,
    private val currency: String?,
    private val storefront: String?,
    private val transactionId: String?,
    private val orderId: String?,
    private val isSandbox: Boolean,
    private val date: Instant?,
) {
    /** `null` when the text of the push service has to do. [appName] is said by Google Play only, whose title is the store. */
    fun body(appName: String, locale: Locale = Locale.getDefault()): UiText? {
        if (isTest) return marked(UiText.of(Res.string.test_notification_from_the_app_store))
        val resource = when (kind) {
            RevenueEventKind.NEW_SUBSCRIPTION -> Res.string.new_subscription_8c8a
            RevenueEventKind.PURCHASE -> Res.string.new_purchase
            RevenueEventKind.RENEWAL -> Res.string.subscription_renewed
            RevenueEventKind.REFUND -> Res.string.refund_3585
            RevenueEventKind.CANCELLATION -> Res.string.subscription_canceled
            RevenueEventKind.BILLING_PROBLEM -> Res.string.billing_problem_6562
            RevenueEventKind.UNKNOWN -> return null
        }
        return marked(UiText.of(resource, subject(appName, locale)))
    }

    /** No real money moves in the sandbox. */
    fun marked(body: UiText): UiText = if (isSandbox) UiText.of(Res.string.sandbox_5b2c, body) else body

    private fun subject(appName: String, locale: Locale): String {
        val parts = if (provider == RevenueEventProvider.GOOGLE_PLAY) {
            listOf(appName, productId)
        } else {
            listOf(productId, price?.let { priceText(it, locale) })
        }
        return parts.filterNotNull().joinToString(SEPARATOR).ifEmpty { event }
    }

    private fun priceText(thousandths: Long, locale: Locale): String {
        val known = currencyOf(currency)
        val format = if (known == null) NumberFormat.getNumberInstance(locale) else NumberFormat.getCurrencyInstance(locale)
        if (known == null) {
            format.minimumFractionDigits = 2
            format.maximumFractionDigits = 2
        } else {
            format.currency = known
        }
        return format.format(thousandths.toBigDecimal().movePointLeft(3))
    }

    /** What the revenue screens keep. `null` for what is no sale. */
    fun event(accountId: String, appId: String, messageId: String, now: Instant): RevenueEvent? {
        if (kind == RevenueEventKind.UNKNOWN) return null
        val reference = if (provider == RevenueEventProvider.APP_STORE) transactionId else orderId
        return RevenueEvent(
            // The same sale told twice counts once.
            id = if (reference == null) "${provider.raw}:$messageId" else "${provider.raw}:${kind.raw}:$reference",
            provider = provider,
            accountId = accountId,
            appId = appId,
            kind = kind,
            productId = productId,
            price = price,
            currency = currency?.uppercase(),
            storefront = storefront?.uppercase(),
            transactionId = transactionId,
            orderId = orderId,
            isSandbox = isSandbox,
            date = date ?: now,
        )
    }

    companion object {
        const val PLAY_HOST = "googlePlay"
        val kinds = setOf("revenue", "revenue_renewals")

        private const val SEPARATOR = " · "

        fun of(subject: JsonObject): RevenueAlert? {
            if (subject.text("kind") !in kinds) return null
            val isPlay = subject.text("host") == PLAY_HOST || subject.text("store") == PLAY_HOST
            if (!isPlay && subject.text("host") != AppStoreAlert.HOST) return null
            val event = subject.text("event").orEmpty()
            return RevenueAlert(
                provider = if (isPlay) RevenueEventProvider.GOOGLE_PLAY else RevenueEventProvider.APP_STORE,
                hookId = subject.text("hookId") ?: return null,
                kind = if (isPlay) playKind(subject.text("category"), event) else appStoreKind(event, subject.text("subtype")),
                isTest = !isPlay && event == "TEST",
                appId = subject.text("appId"),
                event = event,
                productId = subject.text("productId"),
                price = subject.long("price"),
                currency = subject.text("currency"),
                storefront = subject.text("storefront"),
                transactionId = subject.text("transactionId"),
                orderId = subject.text("orderId"),
                isSandbox = subject.text("environment").equals("Sandbox", ignoreCase = true),
                date = subject.long("eventTimeMillis")?.let(Instant::fromEpochMilliseconds),
            )
        }

        private fun appStoreKind(event: String, subtype: String?): RevenueEventKind = when (event) {
            "SUBSCRIBED" -> {
                RevenueEventKind.NEW_SUBSCRIPTION
            }

            "ONE_TIME_CHARGE" -> {
                RevenueEventKind.PURCHASE
            }

            "DID_RENEW" -> {
                RevenueEventKind.RENEWAL
            }

            "REFUND" -> {
                RevenueEventKind.REFUND
            }

            "DID_FAIL_TO_RENEW" -> {
                RevenueEventKind.BILLING_PROBLEM
            }

            "DID_CHANGE_RENEWAL_STATUS" -> {
                if (subtype == "AUTO_RENEW_DISABLED") RevenueEventKind.CANCELLATION else RevenueEventKind.UNKNOWN
            }

            else -> {
                RevenueEventKind.UNKNOWN
            }
        }

        private fun playKind(category: String?, event: String): RevenueEventKind = when (category) {
            "purchase" -> RevenueEventKind.PURCHASE
            "subscription" -> RevenueEventKind.NEW_SUBSCRIPTION
            "renewal" -> RevenueEventKind.RENEWAL
            "refund" -> RevenueEventKind.REFUND
            "cancellation" -> RevenueEventKind.CANCELLATION
            "billing_problem" -> RevenueEventKind.BILLING_PROBLEM
            else -> playEvents[event] ?: RevenueEventKind.UNKNOWN
        }

        private val playEvents = mapOf(
            "ONE_TIME_PRODUCT_PURCHASED" to RevenueEventKind.PURCHASE,
            "SUBSCRIPTION_PURCHASED" to RevenueEventKind.NEW_SUBSCRIPTION,
            "SUBSCRIPTION_RENEWED" to RevenueEventKind.RENEWAL,
            "SUBSCRIPTION_RECOVERED" to RevenueEventKind.RENEWAL,
            "VOIDED_PURCHASE" to RevenueEventKind.REFUND,
            "SUBSCRIPTION_CANCELED" to RevenueEventKind.CANCELLATION,
            "SUBSCRIPTION_CANCELLATION_SCHEDULED" to RevenueEventKind.CANCELLATION,
            "SUBSCRIPTION_IN_GRACE_PERIOD" to RevenueEventKind.BILLING_PROBLEM,
            "SUBSCRIPTION_ON_HOLD" to RevenueEventKind.BILLING_PROBLEM,
        )
    }
}

private fun currencyOf(code: String?): Currency? = try {
    code?.let { Currency.getInstance(it.uppercase()) }
} catch (_: IllegalArgumentException) {
    null
}
