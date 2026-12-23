package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.StackException
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Clock
import kotlin.time.Instant

// What the fake services share. They answer like the core does (records, ids, errors), so everything above the
// core runs unchanged in the demo.

/** The content of one account, shared by all its connections: a change made on one screen is read on the next. */
internal class FakeStore<S>(private val state: S, private val clock: Clock) {
    private val lock = ReentrantLock()

    /** Changes happen in the present; only the seeded content hangs off the start of the demo. */
    val now: Instant get() = clock.now()

    fun <T> use(block: S.() -> T): T = lock.withLock { state.block() }
}

/** Lists by the id of what they belong to. */
internal typealias Lists<T> = MutableMap<String, List<T>>

internal fun <T> Lists<T>.of(key: String): List<T> = this[key].orEmpty()

internal fun <T> Lists<T>.append(key: String, vararg items: T) {
    this[key] = of(key) + items
}

internal fun <T> Lists<T>.removeAll(matches: (T) -> Boolean) = keys.toList().forEach { key -> this[key] = of(key).filterNot(matches) }

internal fun <T> Lists<T>.find(matches: (T) -> Boolean): T? = values.firstNotNullOfOrNull { list -> list.firstOrNull(matches) }

internal fun <T> Lists<T>.keyOf(matches: (T) -> Boolean): String? = entries.firstOrNull { (_, list) -> list.any(matches) }?.key

/** Replaces the first match and answers what it became, or fails like the service does without it. */
internal fun <T> Lists<T>.change(what: String, matches: (T) -> Boolean, change: (T) -> T): T {
    val key = keyOf(matches) ?: throw FakeErrors.notFound(what)
    val index = of(key).indexOfFirst(matches)
    val changed = change(of(key)[index])
    this[key] = of(key).toMutableList().also { it[index] = changed }
    return changed
}

internal fun <T> MutableList<T>.change(what: String, matches: (T) -> Boolean, change: (T) -> T): T {
    val index = indexOfFirst(matches)
    if (index < 0) throw FakeErrors.notFound(what)
    return change(this[index]).also { this[index] = it }
}

/** One page and the token of the next: the tokens are offsets. */
internal fun <T> List<T>.page(limit: UInt, token: String?): Pair<List<T>, String?> {
    val offset = token?.toIntOrNull() ?: 0
    val page = drop(offset).take(limit.toInt().coerceAtLeast(1))
    return page to (offset + page.size).takeIf { it < size }?.toString()
}

internal object FakeErrors {
    fun notFound(what: String) = http(404, "NOT_FOUND", "The specified resource does not exist", "$what was not found (fake data).")

    fun conflict(detail: String) = http(409, "ENTITY_ERROR", "The request entity is invalid", detail)

    fun unsupported(what: String) = StackException.Unsupported("$what is not available in fake data mode.")

    private fun http(status: Int, code: String, title: String, detail: String) = StackException.Http(
        status.toUShort(),
        """{"errors":[{"status":"$status","code":"$code","title":"$title","detail":"$detail"}]}""",
    )
}

internal fun fakeId(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

/** Whole seconds, like the services write them. */
internal val Instant.iso: String get() = Instant.fromEpochSeconds(epochSeconds).toString()

internal val Instant.day: String get() = iso.take(10)

/** The same numbers for the same [seed], the ones of iOS. */
internal class FakeRandom(seed: String) {
    private var state = seed.encodeToByteArray().fold(0xcbf29ce484222325uL) { hash, byte ->
        (hash xor byte.toUByte().toULong()) * 0x100000001b3uL
    }

    private fun next(): ULong {
        state += 0x9e3779b97f4a7c15uL
        var value = state
        value = (value xor (value shr 30)) * 0xbf58476d1ce4e5b9uL
        value = (value xor (value shr 27)) * 0x94d049bb133111ebuL
        return value xor (value shr 31)
    }

    fun int(range: IntRange): Int = range.first + (next() % (range.last - range.first + 1).toULong()).toInt()

    fun unit(): Double = (next() % 1_000_000uL).toDouble() / 1_000_000
}
