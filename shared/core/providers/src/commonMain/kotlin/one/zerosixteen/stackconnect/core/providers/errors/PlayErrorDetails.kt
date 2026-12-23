package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.developer_id_as_entered
import one.zerosixteen.stackconnect.core.resources.developer_id_as_stored
import one.zerosixteen.stackconnect.core.resources.developer_id_format_digits_only
import one.zerosixteen.stackconnect.core.resources.developer_id_format_not_digits_only
import one.zerosixteen.stackconnect.core.resources.developer_id_length
import one.zerosixteen.stackconnect.core.resources.developer_id_unexpected_characters
import one.zerosixteen.stackconnect.core.resources.error_kind
import one.zerosixteen.stackconnect.core.resources.google_play_api_googles_answer
import one.zerosixteen.stackconnect.core.resources.google_play_api_quota
import one.zerosixteen.stackconnect.core.resources.http_status
import one.zerosixteen.stackconnect.core.resources.message_1c9f
import one.zerosixteen.stackconnect.core.resources.network_the_request_may_not_have_reached
import one.zerosixteen.stackconnect.core.resources.operation
import one.zerosixteen.stackconnect.core.resources.resource
import one.zerosixteen.stackconnect.core.resources.service_account_34d3
import one.zerosixteen.stackconnect.core.resources.service_account_key_file
import one.zerosixteen.stackconnect.core.resources.source_b0eb
import one.zerosixteen.stackconnect.core.resources.stackconnect_before_any_request_nothing

/** The call to the users of a developer account a report describes. */
data class PlayUsersCall(
    val method: Method,
    val developerId: String,
    val email: String? = null,
    val packageName: String? = null,
    val callerEmail: String? = null,
) {
    enum class Method(internal val apiName: String) {
        LIST("developers.users.list"),
        INVITE("developers.users.create"),
        UPDATE("developers.users.patch"),
        DELETE("developers.users.delete"),
        SET_GRANT("developers.users.grants.patch"),
        DELETE_GRANT("developers.users.grants.delete"),
    }

    val operation: PlayOperation
        get() = when (method) {
            Method.LIST -> PlayOperation.USERS
            Method.INVITE -> PlayOperation.INVITE_USER
            else -> PlayOperation.USER_CHANGE
        }

    val resourcePath: String
        get() = buildString {
            append("developers/$developerId/users")
            if (method == Method.LIST || method == Method.INVITE) return@buildString
            email?.let { append("/$it") }
            if (method == Method.SET_GRANT || method == Method.DELETE_GRANT) packageName?.let { append("/grants/$it") }
        }
}

/** Technical lines for the report of a problem a user shares with whoever administers the account. No secrets. */
fun playErrorDetails(error: AppError, operation: PlayOperation, call: PlayUsersCall? = null): List<UiText> {
    val facts = error.facts
    val message = facts.message
        ?.let(::withoutSecrets)
        ?.trim()
        ?.ifEmpty { null }
    return listOfNotNull(
        UiText.of(Res.string.operation, call?.method?.apiName ?: operation.technicalName),
        UiText.of(Res.string.error_kind, facts.kind),
        facts.status?.let { UiText.of(Res.string.http_status, it) },
        facts.source?.let { UiText.of(Res.string.source_b0eb, it) },
        message?.let { UiText.of(Res.string.message_1c9f, it) },
    ) + call?.let { developerIdDetails(it.developerId, isStored = true) }.orEmpty() +
        listOfNotNull(
            call?.let { UiText.of(Res.string.resource, it.resourcePath) },
            call?.callerEmail?.ifBlank { null }?.let { UiText.of(Res.string.service_account_34d3, it) },
        )
}

/** What a developer id really has: pasted ids carry characters nobody sees. */
fun developerIdDetails(value: String, isStored: Boolean): List<UiText> {
    val quoted = "\"$value\""
    val unexpected = value.filterNot { it in '0'..'9' }.toList().distinct()
    val isDigitsOnly = value.isNotEmpty() && unexpected.isEmpty()
    return listOfNotNull(
        if (isStored) UiText.of(Res.string.developer_id_as_stored, quoted) else UiText.of(Res.string.developer_id_as_entered, quoted),
        UiText.of(Res.string.developer_id_length, value.length),
        if (isDigitsOnly) {
            UiText.of(Res.string.developer_id_format_digits_only)
        } else {
            UiText.of(Res.string.developer_id_format_not_digits_only)
        },
        unexpected.ifEmpty { null }?.let { UiText.of(Res.string.developer_id_unexpected_characters, codePoints(it)) },
    )
}

private const val SHOWN_CODE_POINTS = 8

private fun codePoints(characters: List<Char>): String =
    (
        characters.take(SHOWN_CODE_POINTS).map { "U+%04X".format(it.code) } +
            listOf("…").take(if (characters.size > SHOWN_CODE_POINTS) 1 else 0)
    ).joinToString(", ")

private class Facts(val kind: String, val status: Int? = null, val message: String? = null, val source: UiText? = null)

private val fromGoogle get() = UiText.of(Res.string.google_play_api_googles_answer)
private val fromApp get() = UiText.of(Res.string.stackconnect_before_any_request_nothing)
private val fromNetwork get() = UiText.of(Res.string.network_the_request_may_not_have_reached)

private val AppError.facts: Facts
    get() = when (this) {
        is AppError.Offline -> Facts("Offline", source = fromNetwork)

        is AppError.Network -> Facts("Network", message = cause?.message, source = fromNetwork)

        is AppError.Unauthorized -> Facts(
            if (isUnusable) "InvalidCredentials" else "Unauthorized",
            message = detail,
            source = if (isUnusable) UiText.of(Res.string.service_account_key_file) else fromGoogle,
        )

        is AppError.Forbidden -> http(403, detail)

        is AppError.NotFound -> http(404, detail)

        is AppError.Server -> http(status, detail)

        is AppError.RateLimited -> Facts("Http", 429, detail, UiText.of(Res.string.google_play_api_quota))

        is AppError.Unsupported -> Facts("Unsupported", message = detail, source = fromApp)

        is AppError.InvalidResponse -> Facts("InvalidResponse", message = detail)

        is AppError.Refused -> Facts("Refused(${reason.name})", message = detail)

        is AppError.Validation -> Facts("Validation", message = detail, source = fromApp)

        is AppError.Storage -> Facts("Storage")

        is AppError.Unknown -> Facts("Unknown", message = message)
    }

private fun http(status: Int, detail: String?) =
    Facts("Http", status, detail, if (PlayErrors.isLocalRejection(detail)) fromApp else fromGoogle)

/** Keys and tokens an answer could quote. The address of a service account is public and stays. */
fun withoutSecrets(text: String): String = secretRules.fold(text) { result, (rule, replacement) -> rule.replace(result, replacement) }

private val secretRules = listOf(
    Regex("""-----BEGIN [A-Z ]+-----[\s\S]*?(?:-----END [A-Z ]+-----|$)""") to "[redacted key]",
    Regex("""("private_key(?:_id)?"\s*:\s*)"(?:[^"\\]|\\.)*"""") to "$1\"[redacted]\"",
    Regex("""\b(bearer)\s+[A-Za-z0-9._~+/=-]+""", RegexOption.IGNORE_CASE) to "$1 [redacted]",
    Regex(
        """\b(access_token|refresh_token|id_token|assertion|client_secret)(["']?\s*[:=]\s*["']?)[^"'&\s,}]+""",
        RegexOption.IGNORE_CASE,
    ) to
        "$1$2[redacted]",
    Regex("""\bya29\.[A-Za-z0-9._-]+""") to "[redacted token]",
    Regex("""\beyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""") to "[redacted token]",
    Regex("""\b[0-9a-fA-F]{40}\b""") to "[redacted]",
)
