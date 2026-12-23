package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.entitlement.StoreSubscription
import one.zerosixteen.stackconnect.core.push.relay.RelayPurchase

/** The subscriptions to StackConnect Push among what the store says the user owns. Whether one counts, the push service says. */
class StorePushStore(private val store: Store) : PushStore {
    private val pending = MutableStateFlow(false)
    private val told = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val reading = Mutex()
    private var known: Set<String>? = null

    override val isPending: Flow<Boolean> = pending.asStateFlow()

    override val changes: Flow<Unit> = told.asSharedFlow()

    override suspend fun subscriptions(): List<StoreSubscription>? = read()?.mapNotNull { purchase ->
        purchase.plan?.let { StoreSubscription(it, RelayPurchase(it.productId, purchase.token), purchase.willRenew) }
    }

    /** The store told of [purchases]. */
    internal suspend fun onUpdate(purchases: List<StorePurchase>) {
        val mine = purchases.filter { it.plan != null }
        if (mine.isEmpty()) return
        if (mine.any { it.isPending }) pending.value = true
        if (mine.any { !it.isPending }) {
            pending.value = false
            told.emit(Unit)
        }
    }

    /** Back in the app: something may have been bought, paid for or canceled in the meantime. */
    internal suspend fun recheck() {
        val before = reading.withLock { known }
        val now = read()?.map { it.token }?.toSet() ?: return
        // The first read is not a change: the entitlement asks for it at the start on its own.
        if (before != null && now != before) told.emit(Unit)
    }

    /** `null` when the store cannot be read. */
    private suspend fun read(): List<StorePurchase>? = reading.withLock {
        val all = store.purchases(StoreProductKind.SUBSCRIPTION).orNull()?.filter { it.plan != null } ?: return@withLock null
        val (waiting, paid) = all.partition { it.isPending }
        pending.value = waiting.isNotEmpty()
        known = paid.map { it.token }.toSet()
        lastPlan = paid.firstOrNull()?.plan
        paid
    }

    private var lastPlan: PushPlan? = null

    override fun openManagement() = store.openSubscriptions(lastPlan?.productId)

    private val StorePurchase.plan: PushPlan? get() = productIds.firstNotNullOfOrNull(PushPlan::of)
}
