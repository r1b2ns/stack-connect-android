package one.zerosixteen.stackconnect.feature.authenticator.imports

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry.Reason
import kotlin.io.encoding.Base64

/**
 * One QR code of "Transfer accounts" in Google Authenticator. An export of many codes is a series of them: each has
 * the [exportId], how many there are and which one it is, from 0.
 */
internal data class GoogleExportPart(val codes: ImportedCodes, val exportId: Int = 0, val total: Int = 1, val index: Int = 0)

/** `otpauth-migration://offline?data={a Protocol Buffers message in Base64}`. */
internal object GoogleExport {
    fun isExport(text: String): Boolean = text.trim().startsWith("otpauth-migration:", ignoreCase = true)

    /** `null` when it is damaged. */
    fun parse(text: String): GoogleExportPart? {
        val data = queryParameters(text.trim().substringAfter('?', ""))["data"]
        if (!isExport(text) || data.isNullOrEmpty()) return null
        val payload = decoded(data) ?: return null
        return try {
            part(payload)
        } catch (_: ProtobufReader.Malformed) {
            null
        }
    }

    /** With the alphabet for URLs too, without the `=` at the end, or with a `+` that turned into a space. */
    private fun decoded(data: String): ByteArray? {
        val text = data
            .replace(' ', '+')
            .replace('-', '+')
            .replace('_', '/')
            .filterNot { it == '\n' || it == '\r' }
            .trimEnd('=')
        return try {
            Base64.withPadding(Base64.PaddingOption.ABSENT).decode(text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun part(payload: ByteArray): GoogleExportPart {
        var part = GoogleExportPart(ImportedCodes())
        for (field in ProtobufReader.fields(payload)) {
            part = when (field.number) {
                ENTRIES -> part.copy(codes = part.codes + entry(field.bytes()))
                TOTAL -> part.copy(total = field.number().toInt().coerceAtLeast(1))
                INDEX -> part.copy(index = field.number().toInt().coerceAtLeast(0))
                EXPORT_ID -> part.copy(exportId = field.number().toInt())
                VERSION -> part.also { field.number() }
                else -> part
            }
        }
        return part
    }

    // A known field of another type means that this is something else.
    private fun ProtobufReader.Field.bytes(): ByteArray = (value as? ProtobufReader.Value.Bytes)?.value ?: throw ProtobufReader.Malformed()

    private fun ProtobufReader.Field.number(): Long = (value as? ProtobufReader.Value.Number)?.value ?: throw ProtobufReader.Malformed()

    private class Entry(message: ByteArray) {
        private val fields = ProtobufReader.fields(message).associate { it.number to it.value }

        /** The raw key, not its Base32 text. */
        val secret = bytes(1) ?: ByteArray(0)
        val name = bytes(2)?.decodeToString().orEmpty()
        val issuer = bytes(3)?.decodeToString().orEmpty()
        val algorithm = number(4)
        val digits = number(5)
        val type = number(6)

        private fun bytes(number: Int) = (fields[number] as? ProtobufReader.Value.Bytes)?.value

        private fun number(number: Int) = (fields[number] as? ProtobufReader.Value.Number)?.value ?: 0L
    }

    private fun entry(message: ByteArray): ImportedCodes {
        val entry = Entry(message)
        val (service, account) = splitLabel(entry.name, entry.issuer)
        val algorithm = when (entry.algorithm) {
            0L, 1L -> OtpAlgorithm.SHA1
            2L -> OtpAlgorithm.SHA256
            3L -> OtpAlgorithm.SHA512
            else -> null
        }
        val digits = when (entry.digits) {
            0L, 1L -> 6
            2L -> 8
            else -> null
        }
        val reason = when {
            entry.type == 1L -> Reason.CounterBased
            entry.type != 0L && entry.type != 2L -> Reason.Unreadable
            algorithm == null -> Reason.Algorithm(if (entry.algorithm == 4L) "MD5" else "#${entry.algorithm}")
            digits == null -> Reason.Settings
            entry.secret.isEmpty() -> Reason.NoValidKey
            else -> null
        }
        return if (reason != null || algorithm == null || digits == null) {
            ImportedCodes(skipped = listOf(SkippedEntry(service.ifEmpty { account }, reason ?: Reason.Unreadable)))
        } else {
            ImportedCodes(listOf(NewAuthenticatorCode(service, account, Base32.encode(entry.secret), algorithm, digits)))
        }
    }

    private const val ENTRIES = 1
    private const val VERSION = 2
    private const val TOTAL = 3
    private const val INDEX = 4
    private const val EXPORT_ID = 5
}

/** The parts of one export read so far, in any order. The first one says which export and how many parts it has. */
internal data class GoogleExportParts(private val parts: Map<Int, GoogleExportPart> = emptyMap()) {
    private val first = parts.values.firstOrNull()

    val total: Int get() = first?.total ?: 0
    val count: Int get() = parts.size
    val isComplete: Boolean get() = first != null && count >= total
    val codes: ImportedCodes get() = parts.toSortedMap().values.fold(ImportedCodes()) { all, part -> all + part.codes }

    /** `null` for a part of another export. One that was read before changes nothing. */
    fun with(part: GoogleExportPart): GoogleExportParts? = when {
        first != null && (part.exportId != first.exportId || part.index >= first.total) -> null
        part.index in parts -> this
        else -> GoogleExportParts(parts + (part.index to part))
    }
}
