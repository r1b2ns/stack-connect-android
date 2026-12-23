package one.zerosixteen.stackconnect.core.fakedata

import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

/**
 * The icons and screenshots of the demo. Their addresses lead nowhere: the pictures are drawn from what each address
 * says.
 */
object FakeMedia {
    private const val ICON = 128
    private const val LONGEST_SIDE = 800
    private const val GRAY = 0x607D8B
    private const val WHITE = 0xFFFFFF

    fun isFake(url: String): Boolean = url.startsWith("$MEDIA/")

    /** A PNG in the shape the address asks for, but smaller. `null` for any other address. */
    fun png(url: String): ByteArray? {
        if (!isFake(url)) return null
        val values = URI(url)
            .rawQuery
            .orEmpty()
            .split("&")
            .associate { it.substringBefore("=") to it.substringAfter("=", "") }
        val color = values["color"]?.toIntOrNull(16) ?: GRAY
        val width = values["width"]?.toIntOrNull()
        val height = values["height"]?.toIntOrNull()
        if (width == null || height == null) return encodePng(ICON, ICON) { x, y -> icon(x, y, color) }
        val scale = (maxOf(width, height) / LONGEST_SIDE).coerceAtLeast(1)
        // Two screenshots of an app differ: the caption moves the first card.
        val shift = (stableHash(url) % 12).toInt()
        return encodePng(width / scale, height / scale) { x, y -> screen(x * scale * 100 / width, y * scale * 100 / height, color, shift) }
    }

    private fun icon(x: Int, y: Int, color: Int): Int {
        val dx = x - ICON / 2
        val dy = y - ICON / 2
        return if (dx * dx + dy * dy < ICON * ICON / 10) WHITE else mix(color, WHITE, y * 30 / ICON)
    }

    /** A title and some cards on the color of the app. [x] and [y] are percentages. */
    private fun screen(x: Int, y: Int, color: Int, shift: Int): Int {
        val background = mix(color, WHITE, y / 3)
        if (x !in 10..90) return background
        return when (y) {
            in 8..11 -> if (x < 55) WHITE else background
            in 20..(36 + shift) -> mix(color, WHITE, 85)
            in (42 + shift)..(56 + shift) -> if (x in 49..51) background else mix(color, WHITE, 70)
            in 74..92 -> if ((y - 74) % 7 < 5) mix(color, WHITE, 90) else background
            else -> background
        }
    }

    private fun mix(from: Int, to: Int, percent: Int): Int = listOf(16, 8, 0).fold(0) { all, bits ->
        val start = from shr bits and 0xFF
        val end = to shr bits and 0xFF
        all or (start + (end - start) * percent / 100 shl bits)
    }
}

private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10)

/** 8 bits of red, green and blue, without compression filters. */
private fun encodePng(width: Int, height: Int, colorAt: (x: Int, y: Int) -> Int): ByteArray {
    val rows = ByteArrayOutputStream()
    DeflaterOutputStream(rows).use { out ->
        val row = ByteArray(1 + width * 3)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = colorAt(x, y)
                row[1 + x * 3] = (color shr 16).toByte()
                row[2 + x * 3] = (color shr 8).toByte()
                row[3 + x * 3] = color.toByte()
            }
            out.write(row)
        }
    }
    val header = ByteBuffer
        .allocate(13)
        .putInt(width)
        .putInt(height)
        .put(byteArrayOf(8, 2, 0, 0, 0))
        .array()
    return PNG_SIGNATURE + chunk("IHDR", header) + chunk("IDAT", rows.toByteArray()) + chunk("IEND", ByteArray(0))
}

private fun chunk(type: String, data: ByteArray): ByteArray {
    val body = type.encodeToByteArray() + data
    val crc = CRC32().apply { update(body) }.value.toInt()
    return ByteBuffer
        .allocate(body.size + 8)
        .putInt(data.size)
        .put(body)
        .putInt(crc)
        .array()
}
