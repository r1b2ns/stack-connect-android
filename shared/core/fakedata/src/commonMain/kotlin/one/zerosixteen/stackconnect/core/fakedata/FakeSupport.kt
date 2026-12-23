package one.zerosixteen.stackconnect.core.fakedata

import java.net.URLEncoder
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Every date of the demo hangs off one instant, so the same [now] gives the same content. */
data class FakeClock(val now: Instant) {
    fun daysAgo(days: Double): Instant = now - days.days

    fun hoursAgo(hours: Double): Instant = now - hours.hours

    fun daysFromNow(days: Double): Instant = now + days.days
}

internal const val MEDIA = "https://media.fakedata.example"
private const val FNV_OFFSET = 0xcbf29ce484222325uL
private const val FNV_PRIME = 0x100000001b3uL

/** FNV-1a, the same numbers as on iOS and on every run. */
internal fun stableHash(text: String): Long =
    text
        .encodeToByteArray()
        .fold(FNV_OFFSET) { hash, byte -> (hash xor byte.toUByte().toULong()) * FNV_PRIME }
        .shr(1)
        .toLong()

internal fun slug(text: String): String = text
    .lowercase()
    .map { if (it in 'a'..'z' || it in '0'..'9') it else '-' }
    .joinToString("")
    .split("-")
    .filter { it.isNotEmpty() }
    .joinToString("-")

internal fun fakeSha(seed: String): String {
    val value = stableHash(seed).toULong()
    return (hex(value) + hex(value * 31uL) + hex(value * 961uL)).take(40)
}

internal fun fakeUuid(seed: String): String {
    val hex = hex(stableHash(seed).toULong()) + hex(stableHash("$seed#").toULong())
    return listOf(0..7, 8..11, 12..15, 16..19, 20..31).joinToString("-") { hex.substring(it) }
}

private fun hex(value: ULong) = value.toString(16).padStart(16, '0')

/** `.example` is a reserved domain: nothing here can reach a real host. */
internal fun fakeIconUrl(name: String, symbol: String, color: String): String =
    "$MEDIA/icon/${slug(name)}.png?symbol=$symbol&color=$color"

internal fun fakeScreenshotUrl(app: AscAppSeed, caption: String, width: Int, height: Int): String {
    val text = URLEncoder.encode(caption, Charsets.UTF_8.name())
    return "$MEDIA/screenshot/${slug(app.name)}.png?symbol=${app.symbol}&color=${app.color}&caption=$text&width=$width&height=$height"
}
