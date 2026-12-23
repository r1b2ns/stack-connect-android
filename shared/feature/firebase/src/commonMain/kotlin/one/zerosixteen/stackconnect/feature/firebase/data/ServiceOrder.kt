package one.zerosixteen.stackconnect.feature.firebase.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.FirebaseProjectMenuOrder
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome

/** The services of a project, by the names the order is stored and backed up with. */
enum class FirebaseService(val key: String) {
    APPS("apps"),
    REMOTE_CONFIG("remoteConfig"),
    MESSAGING("messaging"),
    ANALYTICS("analyticsDashboard"),
}

/** The order the user gave to the services of a project. It is the same for every account that opens the project. */
class ServiceOrder(private val caches: CacheStore) {
    /** A service that the stored order does not know comes last. */
    fun observe(projectId: String): Flow<List<FirebaseService>> =
        caches.observe(CacheTypes.firebaseMenuOrder, CacheIds.firebaseMenuOrder(projectId)).map { stored ->
            val known = stored
                ?.orderedItems
                .orEmpty()
                .mapNotNull { key ->
                    FirebaseService.entries.firstOrNull { it.key == key }
                }.distinct()
            known + (FirebaseService.entries - known.toSet())
        }

    suspend fun save(projectId: String, order: List<FirebaseService>): Outcome<Unit> = storageOutcome {
        val value = FirebaseProjectMenuOrder(projectId, order.map { it.key })
        val _ = caches.save(CacheTypes.firebaseMenuOrder, CacheIds.firebaseMenuOrder(projectId), value, accountId = null)
    }
}
