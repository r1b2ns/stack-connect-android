package one.zerosixteen.stackconnect.feature.code.feed

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeInboxFilter
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** How many items wait in the inbox of each account: the badge of the bell. The feed and the list share it. */
class InboxCounts(private val hosts: CodeHosts, private val stored: CodeRepositoryRepository, private val clock: Clock) {
    private val counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val askedAt = ConcurrentHashMap<String, Instant>()

    fun observe(accountId: String): Flow<Int> = counts.map { it[accountId] ?: 0 }.distinctUntilChanged()

    fun set(accountId: String, count: Int) {
        askedAt[accountId] = clock.now()
        counts.update { it + (accountId to count) }
    }

    /** At most every 30 seconds. When it fails there is no badge, and nothing else says so. */
    suspend fun refresh(accountId: String) {
        val now = clock.now()
        val last = askedAt.put(accountId, now)
        if (last != null && now - last < PAUSE) {
            askedAt[accountId] = last
            return
        }
        val count = hosts.ask(accountId) {
            val known = stored.observe(accountId).first().map { it.repository }
            feed.inbox(CodeInboxFilter.UNREAD, currentUser().getOrNull(), known).map(List<CodeInboxItem>::size)
        }
        counts.update { it + (accountId to (count.getOrNull() ?: 0)) }
    }

    private companion object {
        val PAUSE = 30.seconds
    }
}
