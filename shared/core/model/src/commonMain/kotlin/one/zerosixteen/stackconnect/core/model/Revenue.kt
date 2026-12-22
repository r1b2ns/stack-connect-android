package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable(with = RevenueEventProvider.Serializer::class)
enum class RevenueEventProvider(override val raw: String) : RawValued {
    APP_STORE("appStore"),
    GOOGLE_PLAY("googlePlay"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<RevenueEventProvider>("RevenueEventProvider", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): RevenueEventProvider = Serializer.fromRaw(raw)
    }
}

@Serializable(with = RevenueEventKind.Serializer::class)
enum class RevenueEventKind(override val raw: String) : RawValued {
    NEW_SUBSCRIPTION("newSubscription"),
    RENEWAL("renewal"),
    PURCHASE("purchase"),
    REFUND("refund"),
    CANCELLATION("cancellation"),
    BILLING_PROBLEM("billingProblem"),
    UNKNOWN("unknown"),
    ;

    /** How the event counts in a total: 1 adds, -1 takes away, 0 moves no money. */
    val sign: Int
        get() = when (this) {
            NEW_SUBSCRIPTION, RENEWAL, PURCHASE -> 1
            REFUND -> -1
            CANCELLATION, BILLING_PROBLEM, UNKNOWN -> 0
        }

    internal object Serializer : RawEnumSerializer<RevenueEventKind>("RevenueEventKind", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): RevenueEventKind = Serializer.fromRaw(raw)
    }
}

/** A revenue event received by push. This device holds the only copy: the relay keeps none. */
@Serializable
data class RevenueEvent(
    val id: String,
    val provider: RevenueEventProvider,
    val accountId: String,
    /** App Store Connect app id or package name. */
    val appId: String,
    val kind: RevenueEventKind,
    val productId: String? = null,
    /** In thousandths of [currency], as Apple sends it. Google's alerts carry no price. */
    val price: Long? = null,
    val currency: String? = null,
    val storefront: String? = null,
    val transactionId: String? = null,
    val orderId: String? = null,
    val isSandbox: Boolean = false,
    val date: Instant,
)
