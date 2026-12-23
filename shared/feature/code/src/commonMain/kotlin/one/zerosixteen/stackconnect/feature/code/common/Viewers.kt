package one.zerosixteen.stackconnect.feature.code.common

import kotlinx.coroutines.sync.Mutex
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import java.util.concurrent.ConcurrentHashMap

/** Who each account belongs to, asked for once while the token stays the same. */
class Viewers(private val hosts: CodeHosts) {
    private val known = ConcurrentHashMap<String, Pair<CodeHostConnection, CodeHostUser>>()

    /** `null` when the host does not say: what depends on it is not shown. */
    suspend fun of(accountId: String): CodeHostUser? {
        val connection = hosts.connection(accountId).getOrNull() ?: return null
        known[accountId]?.let { (from, user) -> if (from === connection) return user }
        return connection.currentUser().getOrNull()?.also { known[accountId] = connection to it }
    }
}
