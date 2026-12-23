package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** At most [limit] calls at once; the results keep the order of the input. */
internal suspend fun <T, R> Collection<T>.mapAtMost(limit: Int, transform: suspend (T) -> R): List<R> = coroutineScope {
    val permits = Semaphore(limit)
    map { item -> async { permits.withPermit { transform(item) } } }.awaitAll()
}
