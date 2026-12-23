package one.zerosixteen.stackconnect.core.providers.appstore

import java.nio.ByteBuffer

/**
 * Reads a binary property list, which is what a Mac saves by default. Only what a list of devices has: dictionaries, lists and
 * texts. Anything else reads as `null`.
 *
 * The file has its objects, a table with where each one is, and 32 bytes at the end that say how to read the table.
 */
internal class BinaryPropertyList private constructor(private val content: ByteArray) {
    private val offsetSize = byte(content.size - 26)
    private val referenceSize = byte(content.size - 25)
    private val count = number(content.size - 24, Long.SIZE_BYTES)
    private val root = number(content.size - 16, Long.SIZE_BYTES)
    private val table = number(content.size - 8, Long.SIZE_BYTES)

    /** Several places can name the same object, texts above all. It is read once. */
    private val known = HashMap<Int, Any?>()

    /** What an honest file has fits in it. Without a limit a small one can stand for more than the memory holds. */
    private var budget = content.size

    private fun spend(amount: Int) {
        require(amount in 0..budget)
        budget -= amount
    }

    private fun byte(at: Int): Int = content[at].toInt() and 0xFF

    private fun number(at: Int, size: Int): Int {
        require(size in 1..Long.SIZE_BYTES && at >= 0 && at + size <= content.size)
        val value = (at..<at + size).fold(0L) { sum, index -> (sum shl Byte.SIZE_BITS) or byte(index).toLong() }
        require(value in 0..content.size.toLong())
        return value.toInt()
    }

    /** @param depth an object can hold itself: a made-up file must not run forever. */
    private fun read(index: Int, depth: Int): Any? {
        require(index < count && depth < MAX_DEPTH)
        if (index !in known) known[index] = readNew(index, depth)
        return known[index]
    }

    private fun readNew(index: Int, depth: Int): Any? {
        val at = number(table + index * offsetSize, offsetSize)
        val marker = byte(at)
        val short = marker and 0x0F
        // Fifteen says that the length is a number of its own, after the marker.
        val isLong = short == 0x0F
        val lengthSize = if (isLong) 1 shl (byte(at + 1) and 0x0F) else 0
        val length = if (isLong) number(at + 2, lengthSize) else short
        val start = at + if (isLong) 2 + lengthSize else 1

        fun reference(position: Int): Any? {
            spend(1)
            return read(number(start + position * referenceSize, referenceSize), depth + 1)
        }
        return when (marker shr 4) {
            ASCII -> text(start, length, Charsets.US_ASCII)
            UTF_16 -> text(start, length * 2, Charsets.UTF_16BE)
            LIST -> List(length) { reference(it) }
            DICTIONARY -> (0..<length).associate { reference(it) as? String to reference(length + it) }
            else -> null
        }
    }

    private fun text(start: Int, size: Int, charset: java.nio.charset.Charset): String {
        require(start + size <= content.size)
        spend(size)
        return charset.decode(ByteBuffer.wrap(content, start, size)).toString()
    }

    companion object {
        private const val ASCII = 0x5
        private const val UTF_16 = 0x6
        private const val LIST = 0xA
        private const val DICTIONARY = 0xD
        private const val MAX_DEPTH = 16
        private const val SMALLEST = 40
        private val signature = "bplist".encodeToByteArray()

        fun isOne(content: ByteArray): Boolean =
            content.size >= signature.size && signature.indices.all { content[it] == signature[it] }

        /** `null` when the file is broken. */
        fun parse(content: ByteArray): Any? = try {
            require(content.size >= SMALLEST)
            BinaryPropertyList(content).run { read(root, 0) }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IndexOutOfBoundsException) {
            null
        }
    }
}
