package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.entitlement.PushReportTrigger

/** Answers as told and writes down in [calls] what was asked of it. */
class ScriptedStore(private val calls: MutableList<String>) : Store {
    override val updates = MutableSharedFlow<List<StorePurchase>>(extraBufferCapacity = 8)
    var plans: StoreAnswer<List<StoreSubscriptionProduct>> = StoreAnswer.Found(listOf(monthly, yearly))
    var tips: StoreAnswer<List<StoreOneTimeProduct>> = StoreAnswer.Found(listOf(tip(Tip.LUNCH, 9.99), tip(Tip.COFFEE, 0.99)))
    var owned: StoreAnswer<List<StorePurchase>> = StoreAnswer.Found(emptyList())

    /** What the sheet ends with. It can change [owned], as Google Play does. */
    var onBuy: (StoreOrder) -> StoreOutcome = { StoreOutcome.Canceled }
    var canConsume = true
    val orders = mutableListOf<StoreOrder>()

    override suspend fun subscriptions(ids: List<String>) = plans

    override suspend fun oneTimeProducts(ids: List<String>) = tips

    override suspend fun purchases(kind: StoreProductKind) = owned

    override suspend fun buy(order: StoreOrder): StoreOutcome {
        calls += "buy"
        orders += order
        return onBuy(order)
    }

    override suspend fun consume(purchase: StorePurchase): Boolean {
        calls += "consume ${purchase.receipt}"
        return canConsume
    }

    override fun openSubscriptions(productId: String?) {
        calls += "open $productId"
    }

    override fun openCodes() {
        calls += "codes"
    }

    companion object {
        val monthly =
            StoreSubscriptionProduct(PushPlan.MONTHLY.productId, StorePrice("$0.99", 990_000, "USD"), "base-m", StoreTrial(14, "trial-m"))
        val yearly =
            StoreSubscriptionProduct(PushPlan.YEARLY.productId, StorePrice("$9.99", 9_990_000, "USD"), "base-y", StoreTrial(14, "trial-y"))

        fun tip(tip: Tip, price: Double) =
            StoreOneTimeProduct(tip.productId, tip.name, "", StorePrice("$$price", (price * 1_000_000).toLong(), "USD"), null)

        fun purchase(plan: PushPlan, token: String = "token", isPending: Boolean = false, isSuspended: Boolean = false) =
            StorePurchase(listOf(plan.productId), token, isPending, isSuspended)
    }
}

class ScriptedEntitlements(private val calls: MutableList<String>) : PushEntitlements {
    var report: PushReport = PushReport.Reported(canPush = true)
    override val state: StateFlow<PushEntitlement> = MutableStateFlow(PushEntitlement.None)

    override suspend fun refresh(): PushEntitlement = state.value

    override suspend fun accountId(): String {
        calls += "account"
        return "owner"
    }

    override suspend fun report(trigger: PushReportTrigger): PushReport {
        calls += "report $trigger"
        return report
    }
}

class SwitchedFlags(isTipJarOpen: Boolean = true) : FeatureFlags {
    override val changes = MutableStateFlow(snapshot(isTipJarOpen))

    fun set(isTipJarOpen: Boolean) {
        changes.value = snapshot(isTipJarOpen)
    }

    private fun snapshot(isOpen: Boolean) =
        FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(it == FeatureFlag.TIP_JAR && isOpen, FlagSource.DEFAULT) })
}

class ListedEvents : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}
