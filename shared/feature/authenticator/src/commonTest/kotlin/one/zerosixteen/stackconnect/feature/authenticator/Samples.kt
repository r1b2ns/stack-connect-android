package one.zerosixteen.stackconnect.feature.authenticator

import kotlin.io.encoding.Base64

// Builds exports of Google Authenticator byte by byte.

private fun varint(value: Long): ByteArray {
    val bytes = mutableListOf<Byte>()
    var rest = value
    do {
        val low = (rest and 0x7F).toInt()
        rest = rest ushr 7
        bytes += (if (rest == 0L) low else low or 0x80).toByte()
    } while (rest != 0L)
    return bytes.toByteArray()
}

private fun number(field: Int, value: Int): ByteArray = varint(field * 8L) + varint(value.toLong())

private fun bytes(field: Int, value: ByteArray): ByteArray = varint(field * 8L + 2) + varint(value.size.toLong()) + value

fun googleEntry(secret: ByteArray, name: String, issuer: String = "", algorithm: Int = 1, digits: Int = 1, type: Int = 2): ByteArray =
    bytes(
        1,
        bytes(1, secret) + bytes(2, name.encodeToByteArray()) + bytes(3, issuer.encodeToByteArray()) + number(4, algorithm) +
            number(5, digits) + number(6, type),
    )

fun googleExportPlace(total: Int, index: Int, id: Int): ByteArray = number(3, total) + number(4, index) + number(5, id)

fun googleExportLink(payload: ByteArray): String = "otpauth-migration://offline?data=" + Base64.UrlSafe.encode(payload).replace("=", "%3D")
