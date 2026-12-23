package one.zerosixteen.stackconnect.core.push.entitlement

import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import kotlin.time.Instant

/** Whether this device has StackConnect Push. */
sealed interface PushEntitlement {
    /** Alerts can be turned on. */
    val hasAccess: Boolean get() = false

    /** Not read yet. */
    data object Loading : PushEntitlement

    /** This build has no push service. */
    data object NotConfigured : PushEntitlement

    data object None : PushEntitlement

    /** Paid for on Google Play, and the push service does not know it yet. */
    data object Activating : PushEntitlement

    /** [plan] and [end] are `null` when the push service does not say. */
    data class Active(val plan: PushPlan?, val end: End?) : PushEntitlement {
        override val hasAccess: Boolean get() = true
    }

    /** Google Play cannot charge it, or the user paused it: no alerts until that is solved there. */
    data class Suspended(val plan: PushPlan?, val isPaused: Boolean) : PushEntitlement

    /** It is over since [at]. */
    data class Lapsed(val at: Instant) : PushEntitlement

    /** Neither the push service nor an earlier answer of it can say. */
    data class Unreadable(val error: RelayError) : PushEntitlement

    sealed interface End {
        val date: Instant

        data class Renews(override val date: Instant) : End

        data class Expires(override val date: Instant) : End

        /** The payment failed; alerts go on until [date] while Google Play tries again. */
        data class Grace(override val date: Instant) : End
    }
}

/** Why the purchases are reported. */
enum class PushReportTrigger(
    /** The user acted or a failed report waits: the device registers for it when it has to. */
    val registersDevice: Boolean,
) {
    /** A purchase, a restore or a redeemed code. */
    STORE(true),
    REGISTRATION(false),

    /** Google Play told of a change on its own. */
    STORE_CHANGE(false),
    LAUNCH(true),

    /** "Activating your subscription…". */
    ACTIVATION(true),
}

sealed interface PushReport {
    data class Reported(val canPush: Boolean) : PushReport

    /** Nothing was sent: no push service, or a device that is not on it. */
    data object Skipped : PushReport

    /** Tried again on the next launch when that can help. */
    data class Failed(val error: RelayError) : PushReport
}

/**
 * The subscription, for every screen that is behind it. The billing module calls [accountId] before a purchase and [report]
 * after it; both register the device when it is not on the push service yet. None of them throws.
 */
interface PushEntitlements {
    val state: StateFlow<PushEntitlement>

    /** Asks the push service, and Google Play when the push service knows of no subscription. */
    suspend fun refresh(): PushEntitlement

    /**
     * What the purchase carries as its obfuscated account id (`BillingFlowParams.setObfuscatedAccountId`): the owner id of the
     * push service. `null` when it cannot be had now; the purchase goes on without it.
     */
    suspend fun accountId(): String?

    /** Sends what [PushStore.subscriptions] lists: `POST /v1/entitlements {store: "googlePlay", purchases: [...]}`. */
    suspend fun report(trigger: PushReportTrigger): PushReport
}
