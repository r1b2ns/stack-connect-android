package one.zerosixteen.stackconnect.core.providers.appstore

import kotlin.io.encoding.Base64

/**
 * A certificate signing request made elsewhere. It has a public key and a name, never the private key.
 *
 * @param content what Apple takes: the request in Base64, without its first and last lines.
 * @param subject who it is for, when it says so. @param keyBits the size of an RSA key.
 */
data class CertificateRequest(val content: String, val subject: String?, val keyBits: Int?) {
    companion object {
        private val block = Regex("-----BEGIN (?:NEW )?CERTIFICATE REQUEST-----(.*?)-----END", RegexOption.DOT_MATCHES_ALL)
        private val whitespace = Regex("\\s+")
        private val base64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

        /** Reads the text Keychain Access saves, the same without its frame, or the binary form. `null` when it is something else. */
        fun parse(file: ByteArray): CertificateRequest? {
            val text = file.toString(Charsets.ISO_8859_1)
            val body = (block.find(text)?.groupValues?.get(1) ?: text).replace(whitespace, "")
            val binary = if (file.firstOrNull() == DerValue.SEQUENCE.toByte()) {
                file
            } else {
                try {
                    base64.decode(body)
                } catch (_: IllegalArgumentException) {
                    return null
                }
            }
            return try {
                read(binary)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IndexOutOfBoundsException) {
                null
            }
        }

        /** PKCS#10: what is asked for, how it is signed, and the signature. */
        private fun read(binary: ByteArray): CertificateRequest {
            val whole = DerValue.read(binary, 0)
            val (request, _, signature) = whole.children().also { require(whole.tag == DerValue.SEQUENCE && it.size == 3) }
            require(signature.tag == DerValue.BIT_STRING)
            val (version, subject, key) = request.children().also { require(it.size >= 3) }
            require(version.tag == DerValue.INTEGER && subject.tag == DerValue.SEQUENCE && key.tag == DerValue.SEQUENCE)
            return CertificateRequest(Base64.encode(binary.copyOf(whole.end)), commonName(subject), rsaBits(key))
        }

        private fun commonName(subject: DerValue): String? = subject
            .children()
            .flatMap { it.children() }
            .map { it.children() }
            .firstOrNull { it.size == 2 && it[0].bytes().contentEquals(commonNameId) }
            ?.get(1)
            ?.bytes()
            ?.decodeToString()
            ?.ifBlank { null }

        private fun rsaBits(key: DerValue): Int? {
            val (algorithm, bits) = key.children().also { require(it.size == 2) }
            if (!algorithm
                    .children()
                    .first()
                    .bytes()
                    .contentEquals(rsaId)
            ) {
                return null
            }
            // A bit string says first how many of its last bits do not count.
            val numbers = DerValue.read(bits.source, bits.start + 1).children()
            val modulus = numbers.first().bytes().dropWhile { it == 0.toByte() }
            return modulus.size * Byte.SIZE_BITS
        }

        private val commonNameId = byteArrayOf(0x55, 0x04, 0x03)
        private val rsaId = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x01)
    }
}

/** One value of the binary form: what it is, how long it is, and its content. */
private class DerValue(val source: ByteArray, val tag: Int, val start: Int, val end: Int) {
    fun bytes(): ByteArray = source.copyOfRange(start, end)

    fun children(): List<DerValue> {
        val found = mutableListOf<DerValue>()
        var at = start
        while (at < end) {
            val child = read(source, at)
            require(child.end <= end)
            found += child
            at = child.end
        }
        return found
    }

    companion object {
        const val INTEGER = 0x02
        const val BIT_STRING = 0x03
        const val SEQUENCE = 0x30
        private const val LONG_FORM = 0x80
        private const val MAX_LENGTH_BYTES = 3

        fun read(source: ByteArray, at: Int): DerValue {
            fun byte(index: Int) = source[index].toInt() and 0xFF
            val first = byte(at + 1)
            val lengthBytes = if (first < LONG_FORM) 0 else first - LONG_FORM
            require(lengthBytes <= MAX_LENGTH_BYTES)
            val length = if (lengthBytes == 0) {
                first.also { require(it < LONG_FORM) }
            } else {
                (1..lengthBytes).fold(0) { sum, index -> (sum shl Byte.SIZE_BITS) or byte(at + 1 + index) }
            }
            val start = at + 2 + lengthBytes
            require(start + length <= source.size)
            return DerValue(source, byte(at), start, start + length)
        }
    }
}
