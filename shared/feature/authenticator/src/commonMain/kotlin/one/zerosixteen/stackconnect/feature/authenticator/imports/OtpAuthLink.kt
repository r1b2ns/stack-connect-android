package one.zerosixteen.stackconnect.feature.authenticator.imports

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.counter_based_hotp_codes_arent_supported
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_two_factor_setup_qr_code
import one.zerosixteen.stackconnect.core.resources.this_qr_code_has_no_valid_setup_key
import one.zerosixteen.stackconnect.core.resources.this_qr_code_uses_settings_that_arent
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.otp.OneTimePassword

/** What a setup QR code holds: `otpauth://totp/{service}:{account}?secret=…&issuer=…&algorithm=…&digits=…&period=…`. */
internal sealed interface OtpAuthLink {
    class Code(val code: NewAuthenticatorCode) : OtpAuthLink

    /** @param algorithm the name of the one that is not supported. */
    data class Refused(val problem: Problem, val algorithm: String? = null) : OtpAuthLink

    enum class Problem {
        NOT_A_SETUP_CODE,
        COUNTER_BASED,
        OTHER_TYPE,
        NO_VALID_KEY,
        ALGORITHM,
        SETTINGS,
        ;

        /** What the screen says about a QR code with it. */
        val text: UiText
            get() = UiText.of(
                when (this) {
                    NOT_A_SETUP_CODE -> Res.string.this_isnt_a_two_factor_setup_qr_code
                    COUNTER_BASED, OTHER_TYPE -> Res.string.counter_based_hotp_codes_arent_supported
                    NO_VALID_KEY -> Res.string.this_qr_code_has_no_valid_setup_key
                    ALGORITHM, SETTINGS -> Res.string.this_qr_code_uses_settings_that_arent
                },
            )
    }

    companion object {
        private const val SCHEME = "otpauth"
        private val periods = 1..300

        fun parse(text: String): OtpAuthLink {
            val link = text.trim()
            if (!link.startsWith("$SCHEME://", ignoreCase = true)) return Refused(Problem.NOT_A_SETUP_CODE)
            val body = link.substringAfter("://").substringBefore('#')
            val path = body.substringBefore('?')
            return when (path.substringBefore('/').lowercase()) {
                "totp" -> timeBased(percentDecoded(path.substringAfter('/', "")), queryParameters(body.substringAfter('?', "")))
                "" -> Refused(Problem.NOT_A_SETUP_CODE)
                "hotp" -> Refused(Problem.COUNTER_BASED)
                else -> Refused(Problem.OTHER_TYPE)
            }
        }

        private fun timeBased(label: String, parameters: Map<String, String>): OtpAuthLink {
            val secret = parameters["secret"]
            if (secret == null || Base32.decodeOrNull(secret) == null) return Refused(Problem.NO_VALID_KEY)

            val algorithm = parameters["algorithm"].orDefault(OtpAlgorithm.SHA1) { name ->
                OtpAlgorithm.entries.firstOrNull { it.raw == name.uppercase().replace("-", "") }
            } ?: return Refused(Problem.ALGORITHM, parameters["algorithm"]?.uppercase())
            val digits = parameters["digits"].orDefault(DEFAULT_DIGITS) { value ->
                value.toIntOrNull()?.takeIf { it in OneTimePassword.supportedDigits }
            }
            val period = parameters["period"].orDefault(DEFAULT_PERIOD) { value -> value.toIntOrNull()?.takeIf { it in periods } }
            if (digits == null || period == null) return Refused(Problem.SETTINGS)

            val (service, account) = splitLabel(label, parameters["issuer"].orEmpty())
            return Code(NewAuthenticatorCode(service, account, Base32.normalized(secret), algorithm, digits, period))
        }

        private inline fun <T : Any> String?.orDefault(default: T, read: (String) -> T?): T? = if (this == null) default else read(this)

        private const val DEFAULT_DIGITS = 6
        private const val DEFAULT_PERIOD = 30
    }
}

/** `Service:account`, or just the account. [issuer], the field of its own, wins over the prefix. */
internal fun splitLabel(label: String, issuer: String): Pair<String, String> {
    val prefix = label.substringBefore(':', "").trim()
    return issuer.trim().ifEmpty { prefix } to label.substringAfter(':').trim()
}

/** Names in lower case. The first of each counts. */
internal fun queryParameters(query: String): Map<String, String> = buildMap {
    query.split('&').forEach { pair ->
        val name = pair.substringBefore('=').lowercase()
        if ('=' in pair && name !in this) put(name, percentDecoded(pair.substringAfter('=')))
    }
}

/** A `+` stays a `+`, as in names with one. Something that is not an escape stays as it is written. */
internal fun percentDecoded(text: String): String {
    if ('%' !in text) return text
    val source = text.encodeToByteArray()
    val bytes = ByteArray(source.size)
    var size = 0
    var index = 0
    while (index < source.size) {
        val isEscape = source[index] == '%'.code.toByte() && index + 2 < source.size
        val code = if (isEscape) source.decodeToString(index + 1, index + 3).takeIf { it.all(::isHex) }?.toInt(16) else null
        bytes[size++] = code?.toByte() ?: source[index]
        index += if (code == null) 1 else 3
    }
    return bytes.decodeToString(0, size)
}

private fun isHex(char: Char): Boolean = char in '0'..'9' || char in 'a'..'f' || char in 'A'..'F'
