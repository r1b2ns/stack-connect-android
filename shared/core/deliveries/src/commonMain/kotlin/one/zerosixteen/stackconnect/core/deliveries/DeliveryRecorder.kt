package one.zerosixteen.stackconnect.core.deliveries

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * Keeps what past deliveries teach, and which ones ended. Each end is news once: not what had ended before the first
 * time it looked, nor what ended long ago.
 */
class DeliveryRecorder(
    private val loader: DeliveryLoader,
    private val caches: CacheStore,
    private val notifiers: List<DeliveryNotifier>,
    private val clock: Clock,
) {
    private val writes = Mutex()

    /** @param notifies the app is not on the screen */
    suspend fun record(notifies: Boolean) {
        val ended = writes.withLock { remember() }
        if (!notifies || ended.isEmpty()) return
        StackLog.tag("Deliveries").i { "${ended.size} deliveries ended" }
        notifiers.forEach { it.notifyEnded(ended) }
    }

    private suspend fun remember(): List<Delivery> {
        val now = clock.now()
        val context = loader.context()
        val before = context.memory
        val deliveries = loader.deliveries(context, now)
        val ended = deliveries.filter { !it.state.isInProgress && it.endedAt != null && it.id !in before.endedDeliveries }
        val memory = deliveries
            .fold(before) { memory, delivery -> memory.remembering(delivery, now) }
            .copy(
                endedDeliveries = before.endedDeliveries + ended.associate { it.id to now },
                initializedAt = before.initializedAt ?: now,
            ).pruned(now)
        if (memory != before) caches.save(CacheTypes.deliveryMemory, CacheIds.DELIVERY_MEMORY, memory, accountId = null)
        if (before.initializedAt == null) return emptyList()
        return ended.filter { delivery -> delivery.endedAt?.let { now - it <= newsAge } == true }
    }

    private companion object {
        val newsAge = 6.hours
    }
}
