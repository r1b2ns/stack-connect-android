package one.zerosixteen.stackconnect.core.fakedata.push

import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.StoreSubscription
import one.zerosixteen.stackconnect.core.push.relay.RelayEntitlement
import one.zerosixteen.stackconnect.core.push.relay.RelayPurchase
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** The subscription the demo starts with: `--es StackFakePushSubscription monthly`. */
enum class FakePushPlan(val raw: String) {
    YEARLY("yearly"),
    MONTHLY("monthly"),

    /** Canceled, and it still works. */
    CANCELED("canceled"),

    /** The payment failed, and it still works. */
    GRACE("grace"),
    ON_HOLD("onHold"),
    PAUSED("paused"),

    /** It is over: the question about the webhooks comes up. */
    LAPSED("lapsed"),
    NONE("none"),

    /** As a build without the address of the push service. */
    NOT_CONFIGURED("notConfigured"),
    ;

    val hasAccess: Boolean get() = this in setOf(YEARLY, MONTHLY, CANCELED, GRACE)

    internal fun entitlement(clock: Clock): RelayEntitlement? {
        val now = clock.now().epochSeconds.toDouble()

        fun later(days: Int) = now + days.days.inWholeSeconds
        val monthly = PushPlan.MONTHLY.productId
        return when (this) {
            YEARLY -> RelayEntitlement(RelayEntitlement.ACTIVE, PushPlan.YEARLY.productId, later(212), autoRenew = true, store = STORE)
            MONTHLY -> RelayEntitlement(RelayEntitlement.ACTIVE, monthly, later(17), autoRenew = true, store = STORE)
            CANCELED -> RelayEntitlement(RelayEntitlement.ACTIVE, monthly, later(9), autoRenew = false, store = STORE)
            GRACE -> RelayEntitlement(RelayEntitlement.GRACE, monthly, now - 6.hours.inWholeSeconds, later(3), autoRenew = true, store = STORE)
            ON_HOLD -> RelayEntitlement(RelayEntitlement.BILLING_RETRY, monthly, later(-4), autoRenew = true, store = STORE)
            PAUSED -> RelayEntitlement(RelayEntitlement.PAUSED, monthly, later(-2), autoRenew = true, store = STORE)
            LAPSED -> RelayEntitlement(RelayEntitlement.EXPIRED, monthly, later(-1), autoRenew = false, lapsedAt = later(-1), store = STORE)
            NONE, NOT_CONFIGURED -> null
        }
    }

    internal val owned: List<StoreSubscription>
        get() {
            if (!hasAccess) return emptyList()
            val plan = if (this == YEARLY) PushPlan.YEARLY else PushPlan.MONTHLY
            return listOf(StoreSubscription(plan, RelayPurchase(plan.productId, "demo-purchase"), willRenew = this != CANCELED))
        }

    companion object {
        private const val STORE = "googlePlay"

        fun of(raw: String?): FakePushPlan = entries.find { it.raw == raw?.trim() } ?: YEARLY
    }
}
