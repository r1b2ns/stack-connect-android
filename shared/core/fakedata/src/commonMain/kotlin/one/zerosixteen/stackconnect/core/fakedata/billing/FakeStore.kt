package one.zerosixteen.stackconnect.core.fakedata.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.billing.Store
import one.zerosixteen.stackconnect.core.billing.StoreAnswer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.billing.StoreOneTimeProduct
import one.zerosixteen.stackconnect.core.billing.StoreOrder
import one.zerosixteen.stackconnect.core.billing.StoreOutcome
import one.zerosixteen.stackconnect.core.billing.StorePrice
import one.zerosixteen.stackconnect.core.billing.StoreProductKind
import one.zerosixteen.stackconnect.core.billing.StorePurchase
import one.zerosixteen.stackconnect.core.billing.StoreSubscriptionProduct
import one.zerosixteen.stackconnect.core.billing.StoreTrial
import one.zerosixteen.stackconnect.core.billing.Tip
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushService
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How Google Play behaves in the demo: `--es StackFakeStore pending`. */
enum class FakeStoreMode(val raw: String) {
    /** Everything can be bought, with a free trial for who never subscribed. */
    NORMAL("normal"),
    NO_TRIAL("noTrial"),

    /** The payment waits, and arrives a little later. */
    PENDING("pending"),

    /** The user closes the sheet. */
    CANCELED("canceled"),
    ERROR("error"),

    /** Google Play cannot be reached. */
    OFFLINE("offline"),
    NOT_ALLOWED("notAllowed"),

    /** As before the products are set up in Play Console. */
    NOT_FOR_SALE("notForSale"),

    /** Bought, and the push service cannot be reached for a while. */
    SERVICE_AWAY("serviceAway"),

    /** The Google account has a yearly subscription the push service does not know, as on a new phone. */
    OWNED("owned"),
    ;

    companion object {
        fun of(raw: String?): FakeStoreMode = entries.find { it.raw == raw?.trim() } ?: NORMAL
    }
}

/** How long the demo waits. Tests make it short. */
class FakeStoreTimes(val answer: Duration = 400.milliseconds, val sheet: Duration = 1200.milliseconds, val late: Duration = 12.seconds)

/** Google Play in memory. The subscription is the one of [service], which says what the push service thinks of it. */
class FakeStore(
    private val mode: FakeStoreMode,
    private val service: FakePushService,
    private val scope: CoroutineScope,
    private val times: FakeStoreTimes = FakeStoreTimes(),
) : Store {
    private val told = MutableSharedFlow<List<StorePurchase>>(extraBufferCapacity = 8)
    private val waiting = mutableListOf<StorePurchase>()
    private var receipts = 0
    private var isKnown = mode != FakeStoreMode.OWNED

    override val updates: Flow<List<StorePurchase>> = told

    override suspend fun subscriptions(ids: List<String>) = answer {
        val canTry = mode != FakeStoreMode.NO_TRIAL && service.plan in setOf(FakePushPlan.NONE, FakePushPlan.NOT_CONFIGURED)
        listOf(PushPlan.MONTHLY to 990_000L, PushPlan.YEARLY to 9_990_000L)
            .filter { (plan, _) -> plan.productId in ids }
            .map { (plan, micros) ->
                StoreSubscriptionProduct(plan.productId, dollars(micros), "demo-base", StoreTrial(TRIAL_DAYS, "demo-trial").takeIf { canTry })
            }
    }

    override suspend fun oneTimeProducts(ids: List<String>) = answer {
        listOf(
            Triple(Tip.COFFEE, "Coffee" to "Buy the developer a coffee.", 990_000L),
            Triple(Tip.SNACK, "Snack" to "Buy the developer a snack.", 4_990_000L),
            Triple(Tip.LUNCH, "Lunch" to "Buy the developer lunch.", 9_990_000L),
        ).filter { (tip, _, _) -> tip.productId in ids }
            .map { (tip, text, micros) -> StoreOneTimeProduct(tip.productId, text.first, text.second, dollars(micros), offerToken = null) }
    }

    private suspend fun <T> answer(products: () -> List<T>): StoreAnswer<List<T>> {
        delay(times.answer)
        return when (mode) {
            FakeStoreMode.OFFLINE -> StoreAnswer.Failed(StoreError.NETWORK)
            FakeStoreMode.NOT_FOR_SALE -> StoreAnswer.Found(emptyList())
            else -> StoreAnswer.Found(products())
        }
    }

    override suspend fun purchases(kind: StoreProductKind): StoreAnswer<List<StorePurchase>> {
        if (mode == FakeStoreMode.OFFLINE) return StoreAnswer.Failed(StoreError.NETWORK)
        val pending = waiting.filter { purchase -> purchase.productIds.any { (Tip.of(it) == null) == (kind == StoreProductKind.SUBSCRIPTION) } }
        if (kind == StoreProductKind.ONE_TIME) return StoreAnswer.Found(pending)
        if (!isKnown) {
            // Once the app has read it, it tells the push service, which then knows it.
            isKnown = true
            service.plan = FakePushPlan.YEARLY
        }
        return StoreAnswer.Found(listOfNotNull(service.plan.purchase()) + pending)
    }

    private fun FakePushPlan.purchase(): StorePurchase? {
        val isSuspended = this in setOf(FakePushPlan.ON_HOLD, FakePushPlan.PAUSED)
        if (!hasAccess && !isSuspended) return null
        val plan = if (this == FakePushPlan.YEARLY) PushPlan.YEARLY else PushPlan.MONTHLY
        return StorePurchase(
            listOf(plan.productId),
            "demo-$plan",
            isSuspended = isSuspended,
            willRenew = this != FakePushPlan.CANCELED,
            receipt = "demo-$plan",
        )
    }

    override suspend fun buy(order: StoreOrder): StoreOutcome {
        delay(times.sheet)
        return when (mode) {
            FakeStoreMode.CANCELED -> StoreOutcome.Canceled
            FakeStoreMode.ERROR -> StoreOutcome.Failed(StoreError.OTHER)
            FakeStoreMode.OFFLINE -> StoreOutcome.Failed(StoreError.NETWORK)
            FakeStoreMode.NOT_ALLOWED -> StoreOutcome.Failed(StoreError.NOT_ALLOWED)
            FakeStoreMode.NOT_FOR_SALE -> StoreOutcome.Failed(StoreError.NOT_ON_SALE)
            FakeStoreMode.PENDING -> wait(order)
            else -> pay(order)
        }
    }

    private fun pay(order: StoreOrder): StoreOutcome {
        if (mode == FakeStoreMode.SERVICE_AWAY && order.kind == StoreProductKind.SUBSCRIPTION) {
            service.isReachable = false
            scope.launch {
                delay(times.late)
                service.isReachable = true
            }
        }
        return StoreOutcome.Bought(listOf(deliver(order)))
    }

    private fun deliver(order: StoreOrder): StorePurchase {
        when (order.productId) {
            PushPlan.YEARLY.productId -> service.plan = FakePushPlan.YEARLY
            PushPlan.MONTHLY.productId -> service.plan = FakePushPlan.MONTHLY
        }
        return StorePurchase(listOf(order.productId), "demo-token", receipt = "demo-${++receipts}")
    }

    private fun wait(order: StoreOrder): StoreOutcome {
        val purchase = StorePurchase(listOf(order.productId), "demo-pending", isPending = true)
        waiting += purchase
        scope.launch {
            delay(times.late)
            waiting -= purchase
            told.emit(listOf(deliver(order)))
        }
        return StoreOutcome.Pending
    }

    override suspend fun consume(purchase: StorePurchase): Boolean = true

    /** The demo owns nothing in the real Google Play. */
    override fun openSubscriptions(productId: String?) = Unit

    override fun openCodes() = Unit

    private fun dollars(micros: Long) = StorePrice("$%.2f".format(Locale.US, micros / 1_000_000.0), micros, "USD")

    private companion object {
        const val TRIAL_DAYS = 14
    }
}
