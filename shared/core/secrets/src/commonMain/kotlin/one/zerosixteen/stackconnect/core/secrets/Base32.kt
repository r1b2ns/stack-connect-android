package one.zerosixteen.stackconnect.core.secrets

/**
 * RFC 4648 Base32, how services write a two-factor setup key. It takes what people type: case, spaces, hyphens and the
 * `=` at the end do not count. Anything else outside `A–Z` and `2–7` is refused, never skipped: a mistyped key must
 * fail instead of giving wrong codes.
 */
object Base32 {
    sealed interface Result {
        class Decoded(val bytes: ByteArray) : Result

        data object Empty : Result

        /** Also for a length that no encoder writes. */
        data object Invalid : Result
    }

    fun decode(text: String): Result {
        val key = normalized(text)
        if (key.isEmpty()) return Result.Empty
        if (key.length % SYMBOLS_PER_GROUP in impossibleRests || key.any { it !in ALPHABET }) return Result.Invalid
        val bytes = ByteArray(key.length * BITS_PER_SYMBOL / Byte.SIZE_BITS)
        var buffer = 0
        var bits = 0
        var index = 0
        for (symbol in key) {
            buffer = (buffer shl BITS_PER_SYMBOL) or ALPHABET.indexOf(symbol)
            bits += BITS_PER_SYMBOL
            if (bits >= Byte.SIZE_BITS) {
                bits -= Byte.SIZE_BITS
                bytes[index++] = (buffer shr bits).toByte()
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        return Result.Decoded(bytes)
    }

    fun decodeOrNull(text: String): ByteArray? = (decode(text) as? Result.Decoded)?.bytes

    fun encode(bytes: ByteArray): String = buildString {
        var buffer = 0
        var bits = 0
        for (byte in bytes) {
            buffer = (buffer shl Byte.SIZE_BITS) or (byte.toInt() and 0xFF)
            bits += Byte.SIZE_BITS
            while (bits >= BITS_PER_SYMBOL) {
                bits -= BITS_PER_SYMBOL
                append(ALPHABET[buffer shr bits])
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        if (bits > 0) append(ALPHABET[buffer shl (BITS_PER_SYMBOL - bits)])
    }

    /** One way to write a key, so that two of them can be compared. */
    fun normalized(text: String): String = text.filterNot { it.isWhitespace() || it == '-' }.uppercase().trimEnd('=')

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val BITS_PER_SYMBOL = 5
    private const val SYMBOLS_PER_GROUP = 8
    private val impossibleRests = setOf(1, 3, 6)
}
