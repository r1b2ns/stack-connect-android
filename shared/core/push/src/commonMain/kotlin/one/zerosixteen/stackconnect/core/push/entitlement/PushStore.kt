package one.zerosixteen.stackconnect.core.push.entitlement

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import one.zerosixteen.stackconnect.core.push.relay.RelayPurchase

enum class PushPlan(val productId: String) {
    MONTHLY("zerosixteen.stackconnect.push.monthly"),
    YEARLY("zerosixteen.stackconnect.push.yearly"),
    ;

    companion object {
        fun of(productId: String?): PushPlan? = entries.find { it.productId == productId }
    }
}

/** A purchase of StackConnect Push that Google Play has, also one on hold or paused. A pending one is not listed. */
data class StoreSubscription(
    val plan: PushPlan,
    val purchase: RelayPurchase,
    /** `false` once the user canceled it: it still works until its end. */
    val willRenew: Boolean = true,
)

/**
 * The store that sells StackConnect Push. The billing module binds the one of Google Play with
 * `single<PushStore>(OfThisDevice)`; until then nothing is for sale and nobody owns anything.
 */
interface PushStore {
    /** What the Google account of the device owns now; `null` when Google Play cannot be read. */
    suspend fun subscriptions(): List<StoreSubscription>?

    /** One value each time Google Play tells of a purchase on its own: a pending one was paid, another screen bought it. */
    val changes: Flow<Unit>

    /** A purchase waits for its payment or for an approval: nothing is owned until then. */
    val isPending: Flow<Boolean> get() = flowOf(false)

    /** The page of Google Play where the subscription is changed or canceled. */
    fun openManagement()
}

object NoPushStore : PushStore {
    override suspend fun subscriptions(): List<StoreSubscription> = emptyList()

    override val changes: Flow<Unit> = emptyFlow()

    override fun openManagement() = Unit
}
