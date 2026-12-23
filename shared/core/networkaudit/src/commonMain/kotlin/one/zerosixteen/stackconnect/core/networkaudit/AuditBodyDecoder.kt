package one.zerosixteen.stackconnect.core.networkaudit

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/** Undoes `Content-Encoding`, so what is masked and stored is the real content. */
internal object AuditBodyDecoder {
    sealed interface Result {
        /** Nothing to undo, or already undone by the HTTP client. */
        data object Passthrough : Result

        class Decoded(val data: ByteArray, val isTruncated: Boolean) : Result

        data object Unsupported : Result

        data object Failed : Result
    }

    /** The coding of a single-coding header; a list is applied in order and is not worth the code. */
    fun encodingName(header: String?): String? {
        val coding = header?.split(',')?.map { it.trim().lowercase() }?.singleOrNull()
        return if (coding.isNullOrEmpty() || coding == "identity") null else coding.removePrefix("x-")
    }

    fun decode(data: ByteArray, encoding: String, maxOutput: Int): Result = when (encoding) {
        "gzip" -> {
            if (data.size >= 2 && data[0] == GZIP_0 && data[1] == GZIP_1) {
                read(maxOutput) { GZIPInputStream(data.inputStream()) } ?: Result.Failed
            } else {
                Result.Passthrough
            }
        }

        "deflate" -> {
            read(maxOutput) { InflaterInputStream(data.inputStream()) }
                ?: read(maxOutput) { InflaterInputStream(data.inputStream(), Inflater(true)) }
                ?: Result.Passthrough
        }

        else -> {
            Result.Unsupported
        }
    }

    private fun read(maxOutput: Int, open: () -> InputStream): Result.Decoded? = try {
        val bytes = open().use { it.readUpTo(maxOutput + 1) }
        if (bytes.size > maxOutput) Result.Decoded(bytes.copyOf(maxOutput), true) else Result.Decoded(bytes, false)
    } catch (_: IOException) {
        null
    }

    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        var count = read(buffer)
        while (count >= 0 && output.size() < limit) {
            output.write(buffer, 0, count)
            count = read(buffer)
        }
        return output.toByteArray()
    }

    private fun ByteArray.inputStream() = ByteArrayInputStream(this)

    private const val GZIP_0 = 0x1F.toByte()
    private const val GZIP_1 = 0x8B.toByte()
    private const val BUFFER = 16 * 1024
}

/** Protobuf without its schema: field numbers and values, as a tree a person can read. */
internal class AuditProtobufDecoder private constructor(private val bytes: ByteArray) {
    private sealed interface Value {
        data class Varint(val value: ULong) : Value

        data class Fixed64(val value: Long) : Value

        data class Fixed32(val value: Int) : Value

        data class Text(val value: String) : Value

        data class Message(val fields: List<Field>) : Value

        data class Bytes(val count: Int) : Value
    }

    private data class Field(val number: Long, val value: Value)

    private class Malformed : Exception()

    private var budget = MAX_FIELDS

    private fun expect(isValid: Boolean) {
        if (!isValid) throw Malformed()
    }

    private fun parse(start: Int, end: Int, depth: Int): List<Field> {
        expect(depth <= MAX_DEPTH)
        val fields = mutableListOf<Field>()
        var index = start
        while (index < end) {
            expect(--budget >= 0)
            val (key, afterKey) = varint(index, end)
            val number = (key shr 3).toLong()
            expect(number in 1 until MAX_FIELD_NUMBER)
            index = when ((key and 7u).toInt()) {
                0 -> {
                    varint(afterKey, end).let { (value, next) ->
                        fields += Field(number, Value.Varint(value))
                        next
                    }
                }

                1 -> {
                    fixed(afterKey, end, Long.SIZE_BYTES) { fields += Field(number, Value.Fixed64(it)) }
                }

                5 -> {
                    fixed(afterKey, end, Int.SIZE_BYTES) { fields += Field(number, Value.Fixed32(it.toInt())) }
                }

                2 -> {
                    val (length, from) = varint(afterKey, end)
                    expect(length <= (end - from).toULong())
                    val to = from + length.toInt()
                    fields += Field(number, delimited(from, to, depth))
                    to
                }

                else -> {
                    throw Malformed()
                }
            }
        }
        return fields
    }

    private fun fixed(start: Int, end: Int, size: Int, add: (Long) -> Unit): Int {
        expect(end - start >= size)
        add((0 until size).fold(0L) { value, offset -> value or ((bytes[start + offset].toLong() and 0xFF) shl (8 * offset)) })
        return start + size
    }

    private fun delimited(start: Int, end: Int, depth: Int): Value {
        val text = bytes.copyOfRange(start, end).utf8OrNull()
        if (text != null && text.isPrintable(allowsLineBreaks = false)) return Value.Text(text)
        // A tag looks like a control character (10 is field 1 with a length): try a message before text with lines.
        val before = budget
        val nested = try {
            parse(start, end, depth + 1)
        } catch (_: Malformed) {
            budget = before
            emptyList()
        }
        return when {
            nested.isNotEmpty() -> Value.Message(nested)
            text != null && text.isPrintable(allowsLineBreaks = true) -> Value.Text(text)
            else -> Value.Bytes(end - start)
        }
    }

    private fun String.isPrintable(allowsLineBreaks: Boolean) = all { char ->
        (allowsLineBreaks && char in "\n\r\t") || char.category !in unprintable
    }

    private fun varint(start: Int, end: Int): Pair<ULong, Int> {
        var value = 0uL
        var shift = 0
        var index = start
        while (index < end && shift < ULong.SIZE_BITS) {
            val byte = bytes[index].toInt()
            value = value or ((byte and 0x7F).toULong() shl shift)
            index++
            if (byte and 0x80 == 0) return value to index
            shift += 7
        }
        throw Malformed()
    }

    private fun render(fields: List<Field>, indent: Int): String = fields.joinToString("\n") { (number, value) ->
        val label = "  ".repeat(indent) + number
        when (value) {
            is Value.Varint -> "$label: ${value.value}"
            is Value.Fixed64 -> "$label: ${value.value.toULong()} (fixed64, ${Double.fromBits(value.value)} as double)"
            is Value.Fixed32 -> "$label: ${value.value.toUInt()} (fixed32, ${Float.fromBits(value.value)} as float)"
            is Value.Text -> "$label: \"${value.value.replace("\"", "\\\"")}\""
            is Value.Bytes -> "$label: <${value.count} bytes>"
            is Value.Message -> "$label {\n${render(value.fields, indent + 1)}\n${"  ".repeat(indent)}}"
        }
    }

    companion object {
        private const val MAX_DEPTH = 12
        private const val MAX_FIELDS = 20_000
        private const val MAX_FIELD_NUMBER = 1L shl 29
        private val unprintable = setOf(
            CharCategory.CONTROL,
            CharCategory.FORMAT,
            CharCategory.UNASSIGNED,
            CharCategory.PRIVATE_USE,
        )

        /** `null` when [data] is not protobuf. */
        fun decode(data: ByteArray): String? = with(AuditProtobufDecoder(data)) {
            try {
                parse(0, data.size, 0).takeIf { it.isNotEmpty() }?.let { render(it, 0) }
            } catch (_: Malformed) {
                null
            }
        }
    }
}
