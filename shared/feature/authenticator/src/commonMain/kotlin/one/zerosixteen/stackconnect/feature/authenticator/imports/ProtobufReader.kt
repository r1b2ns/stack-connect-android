package one.zerosixteen.stackconnect.feature.authenticator.imports

/** The little of the Protocol Buffers wire format that the export of Google Authenticator needs. */
internal class ProtobufReader private constructor(private val bytes: ByteArray) {
    class Malformed : Exception()

    sealed interface Value {
        class Number(val value: Long) : Value

        class Bytes(val value: ByteArray) : Value

        /** A fixed 32 or 64 bit number: no known field is one. */
        data object Fixed : Value
    }

    class Field(val number: Int, val value: Value)

    private var index = 0

    private fun field(): Field {
        val key = varint()
        val number = (key ushr TYPE_BITS).toInt()
        if (number <= 0) throw Malformed()
        val value = when ((key and TYPE_MASK).toInt()) {
            0 -> Value.Number(varint())
            1 -> Value.Fixed.also { take(Long.SIZE_BYTES.toLong()) }
            2 -> Value.Bytes(take(varint()))
            5 -> Value.Fixed.also { take(Int.SIZE_BYTES.toLong()) }
            else -> throw Malformed()
        }
        return Field(number, value)
    }

    private fun varint(): Long {
        var result = 0L
        for (shift in 0 until Long.SIZE_BITS step BITS_PER_BYTE) {
            if (index >= bytes.size) throw Malformed()
            val byte = bytes[index++].toInt()
            result = result or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return result
        }
        throw Malformed()
    }

    private fun take(count: Long): ByteArray {
        if (count < 0 || count > bytes.size - index) throw Malformed()
        return bytes.copyOfRange(index, index + count.toInt()).also { index += it.size }
    }

    companion object {
        private const val TYPE_BITS = 3
        private const val TYPE_MASK = 0x7L
        private const val BITS_PER_BYTE = 7

        /** @throws Malformed when [bytes] are not a message. */
        fun fields(bytes: ByteArray): List<Field> {
            val reader = ProtobufReader(bytes)
            return buildList { while (reader.index < bytes.size) add(reader.field()) }
        }
    }
}
