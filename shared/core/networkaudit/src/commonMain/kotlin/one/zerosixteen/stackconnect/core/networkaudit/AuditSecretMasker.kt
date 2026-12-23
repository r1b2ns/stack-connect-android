package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/** Removes secrets from what the audit stores. Only the values of secret headers are kept, and those encrypted. */
object AuditSecretMasker {
    const val MASK = "[MASKED]"
    const val PREVIEW_DOTS = "••••••••"

    /** The fields of Apple's sign-in exchange, also where a name like `a` or `code` is harmless elsewhere. */
    val appleSignInFields: Set<String> =
        setOf("a", "b", "c", "m1", "m2", "salt", "securitycode", "code", "password", "trusttoken", "trusttokens")

    private const val KNOWN_CREDENTIAL_PREFIX = 6

    private val secretHeaders = setOf(
        "authorization",
        "proxy-authorization",
        "cookie",
        "set-cookie",
        "x-api-key",
        "x-goog-api-key",
        "api-key",
        "apikey",
        "scnt",
        "x-apple-id-session-id",
        "x-goog-firebase-installations-auth",
    )
    private val secretHeaderParts =
        listOf(
            "token",
            "secret",
            "session",
            "auth",
            "api-key",
            "apikey",
            "password",
            "appcheck",
            "app-check",
            "assertion",
            "attest",
            "signature",
        )
    private val schemes = setOf("bearer", "basic", "digest", "token", "key", "fis_v2")
    private val secretParameters = setOf(
        "key",
        "apikey",
        "accesstoken",
        "refreshtoken",
        "idtoken",
        "token",
        "clientsecret",
        "assertion",
        "clientassertion",
        "privatekey",
        "password",
        "code",
        "codeverifier",
        "signature",
        "xgoogsignature",
        "sig",
        "subjecttoken",
        "secret",
        "sessiontoken",
        "authtoken",
    )

    // Names that are secrets in a URL but ordinary data in an answer.
    private val plainJsonFields = setOf("key", "code", "signature", "sig")
    private val secretJsonFields = setOf(
        "privatekeypem",
        "privatekeydata",
        "p8",
        "passphrase",
        "authorization",
        "cookie",
        "accesskey",
        "secretkey",
        "secretaccesskey",
        "integritytoken",
    )

    private val freeTextPatterns = listOf(
        // PEM private keys, also with escaped line breaks inside JSON, or cut in the middle.
        Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?(?:-----END [A-Z ]*PRIVATE KEY-----|\z)"""),
        // JWTs
        Regex("""eyJ[A-Za-z0-9_\-]{5,}\.eyJ[A-Za-z0-9_\-]{5,}\.[A-Za-z0-9_\-]*"""),
        // Google access tokens, refresh tokens and API keys
        Regex("""ya29\.[A-Za-z0-9_\-.]{10,}"""),
        Regex("""1//[A-Za-z0-9_\-]{20,}"""),
        Regex("""AIza[0-9A-Za-z_\-]{35}"""),
        // Tokens of GitHub and GitLab
        Regex("""\bgh[pousr]_[A-Za-z0-9]{20,}"""),
        Regex("""\bgithub_pat_[A-Za-z0-9_]{20,}"""),
        Regex("""\bgl(?:pat|oas|dt|rt|cbt|ptt|ft|soat|agent)-[A-Za-z0-9_\-.]{16,}"""),
    )

    // The slashes may be escaped, as in a JSON string.
    private val addresses = Regex("""[a-zA-Z][a-zA-Z0-9+.\-]{0,20}:(?:\\?/){2}[^\s"'<>\\]+""")
    private val userInfo = Regex("""^([a-zA-Z][a-zA-Z0-9+.\-]*:(?:\\?/){2})(?:([^/@:?#]*):)?[^/@?#]*@""")

    // Possessive: a long value must not fill the stack.
    private val jsonFields =
        Regex(""""([^"\\]{1,100})"(\s*:\s*)("[^"\\]*+(?:\\[\s\S][^"\\]*+)*+(?:"|\z)|[^\s"\[{},\]]+)""")
    private val formName = Regex("""[A-Za-z0-9_.\-%+\[\]]+""")
    private const val MAX_JSON_DEPTH = 100

    @OptIn(ExperimentalSerializationApi::class)
    private val prettyJson = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    fun isSecretHeader(name: String): Boolean = name.lowercase().let { lower ->
        lower in secretHeaders || secretHeaderParts.any(lower::contains)
    }

    fun maskHeader(name: String, value: String): AuditHeader {
        // Also a `Location` or a `Link` can carry a signed address.
        if (!isSecretHeader(name)) return AuditHeader(name, maskFreeText(value))
        val scheme = splitScheme(value)
        return when {
            name.equals("cookie", ignoreCase = true) -> {
                AuditHeader(name, maskCookies(value, MASK), isSecret = true, maskedPreview = maskCookies(value, PREVIEW_DOTS))
            }

            name.equals("set-cookie", ignoreCase = true) -> {
                AuditHeader(name, maskSetCookie(value, MASK), isSecret = true, maskedPreview = maskSetCookie(value, PREVIEW_DOTS))
            }

            scheme != null -> {
                AuditHeader(
                    name = name,
                    value = "${scheme.first} $MASK",
                    isSecret = true,
                    maskedPreview = "${scheme.first} ${scheme.second.take(KNOWN_CREDENTIAL_PREFIX)}$PREVIEW_DOTS",
                )
            }

            else -> {
                AuditHeader(name, MASK, isSecret = true, maskedPreview = PREVIEW_DOTS)
            }
        }
    }

    internal fun splitScheme(value: String): Pair<String, String>? {
        val parts = value.trim().split(' ', limit = 2)
        return if (parts.size == 2 && parts[0].lowercase() in schemes) parts[0] to parts[1].trim() else null
    }

    private fun maskCookies(value: String, replacement: String): String = value.split(';').joinToString("; ") { pair ->
        val cookie = pair.trim()
        if ('=' in cookie) "${cookie.substringBefore('=')}=$replacement" else cookie
    }

    private fun maskSetCookie(value: String, replacement: String): String {
        val parts = value.split(';')
        if ('=' !in parts.first()) return replacement
        return (listOf("${parts.first().substringBefore('=')}=$replacement") + parts.drop(1)).joinToString(";")
    }

    private fun normalized(name: String) = name.lowercase().filterNot { it == '_' || it == '-' }

    fun isSecretParameter(name: String): Boolean = normalized(name).let { key -> isSecret(key) || key.endsWith("signature") }

    fun isSecretJsonField(name: String): Boolean = normalized(name).let { key ->
        key !in plainJsonFields && (isSecret(key) || key in secretJsonFields)
    }

    private fun isSecret(key: String) =
        key in secretParameters || key.endsWith("token") || key.endsWith("secret") || key.endsWith("password")

    fun maskQuery(query: String, extraSecretFields: Set<String> = emptySet()): String = query.split('&').joinToString("&") { item ->
        val rawName = item.substringBefore('=')
        val name = rawName.percentDecoded()
        val isSecret = '=' in item && (isSecretParameter(name) || normalized(name) in extraSecretFields)
        if (isSecret) "$rawName=$MASK" else item
    }

    fun maskUrl(url: String): String {
        // Some sign-ins answer with the token behind the hash.
        val fragment = url.substringAfter('#', "").let { if (it.isEmpty()) "" else "#${maskQuery(it)}" }
        val rest = url.substringBefore('#')
        val base = rest.substringBefore('?').replace(userInfo) { match ->
            // Without a colon the only part can be the token itself.
            match.groupValues[1] + match.groupValues[2].let { if (it.isEmpty()) "" else "$it:" } + "MASKED@"
        }
        val query = if ('?' in rest) "?" + maskQuery(rest.substringAfter('?')) else ""
        return base + query + fragment
    }

    fun maskedPathAndQuery(url: AuditUrl): String = if (url.query == null) url.path else "${url.path}?${maskQuery(url.query)}"

    /** Text without its secrets, JSON indented with its keys in order. `null` for content that is not text. */
    fun maskBody(data: ByteArray, contentType: String?, extraSecretFields: Set<String> = emptySet()): String? {
        if (data.isEmpty()) return ""
        val text = data.utf8OrNull()?.takeUnless(::looksBinary) ?: return null
        val type = contentType.orEmpty().lowercase()
        val mayBeJson = "json" in type || text.startsWith("{") || text.startsWith("[")
        val json = if (mayBeJson && !isTooDeep(text)) parseJson(text) else null
        return maskFreeText(
            when {
                json != null -> prettyJson.encodeToString(JsonElement.serializer(), maskJson(json, extraSecretFields))

                "x-www-form-urlencoded" in type || looksFormEncoded(text) -> maskQuery(text, extraSecretFields)

                // Cut, or several values one after the other: the fields are looked for in the text.
                else -> maskJsonText(text, extraSecretFields)
            },
        )
    }

    private fun maskJsonText(text: String, extraSecretFields: Set<String>): String = jsonFields.replace(text) { match ->
        val (name, colon) = match.destructured
        if (isSecretJsonField(name) || normalized(name) in extraSecretFields) "\"$name\"$colon\"$MASK\"" else match.value
    }

    /** What nests deeper than any answer does would fill the stack. */
    private fun isTooDeep(text: String): Boolean {
        var depth = 0
        return text.any { char ->
            when (char) {
                '{', '[' -> depth++
                '}', ']' -> depth--
            }
            depth > MAX_JSON_DEPTH
        }
    }

    private fun parseJson(text: String): JsonElement? = try {
        Json.parseToJsonElement(text)
    } catch (_: SerializationException) {
        null
    }

    internal fun maskJson(element: JsonElement, extraSecretFields: Set<String>): JsonElement = when (element) {
        is JsonObject -> JsonObject(
            element.entries.sortedBy { it.key }.associate { (key, value) ->
                val isSecret = isSecretJsonField(key) || normalized(key) in extraSecretFields
                key to if (isSecret) JsonPrimitive(MASK) else maskJson(value, extraSecretFields)
            },
        )

        is JsonArray -> JsonArray(element.map { maskJson(it, extraSecretFields) })

        is JsonPrimitive -> element
    }

    private fun looksFormEncoded(text: String) = '=' in text &&
        ' ' !in text &&
        '\n' !in text &&
        text.split('&').all { '=' in it && formName.matches(it.substringBefore('=')) }

    private fun looksBinary(text: String) = text.any { (it < ' ' && it !in "\n\r\t") || it == '\u007F' }

    /** Also takes the secrets out of the addresses in the text. */
    fun maskFreeText(text: String): String {
        val withoutSecrets = freeTextPatterns.fold(text) { result, pattern -> pattern.replace(result, MASK) }
        return if (":/" in withoutSecrets || ":\\/" in withoutSecrets) {
            addresses.replace(withoutSecrets) { maskUrl(it.value) }
        } else {
            withoutSecrets
        }
    }

    fun credential(authorization: String, googleTokenExpiry: (String) -> Instant? = { null }): AuditCredential {
        val token = splitScheme(authorization)?.takeIf { it.first.equals("bearer", ignoreCase = true) }?.second
        val claims = token?.let(::jwtClaims)
        return when {
            token == null -> AuditCredential(AuditCredentialKind.OTHER)

            claims != null -> AuditCredential(
                kind = if ("appstoreconnect-v1" in claims.audiences()) {
                    AuditCredentialKind.APP_STORE_CONNECT_JWT
                } else {
                    AuditCredentialKind.OTHER
                },
                expiresAt = (claims["exp"] as? JsonPrimitive)?.longOrNull?.let(Instant::fromEpochSeconds),
            )

            token.startsWith("ya29.") -> AuditCredential(AuditCredentialKind.GOOGLE_ACCESS_TOKEN, googleTokenExpiry(token))

            else -> AuditCredential(AuditCredentialKind.OTHER)
        }
    }

    private fun JsonObject.audiences(): List<String> = when (val audience = this["aud"]) {
        is JsonPrimitive -> listOfNotNull(audience.contentOrNull)
        is JsonArray -> audience.mapNotNull { (it as? JsonPrimitive)?.jsonPrimitive?.contentOrNull }
        else -> emptyList()
    }

    private fun jwtClaims(token: String): JsonObject? {
        val segments = token.split('.')
        if (segments.size != 3) return null
        return try {
            val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(segments[1])
            parseJson(payload.decodeToString()) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/** The parts of a URL the audit shows. Lenient: a URL it cannot read is still recorded. */
data class AuditUrl(val host: String, val path: String, val query: String?) {
    companion object {
        fun of(url: String): AuditUrl {
            val rest = url.substringAfter("://", url).substringBefore('#')
            val authority = rest.takeWhile { it != '/' && it != '?' }
            val path = rest.drop(authority.length).substringBefore('?')
            return AuditUrl(
                host = authority.substringAfterLast('@').substringBefore(':'),
                path = path.percentDecoded().ifEmpty { "/" },
                query = if ('?' in rest) rest.substringAfter('?') else null,
            )
        }
    }
}

internal fun ByteArray.utf8OrNull(): String? = try {
    Charsets.UTF_8
        .newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(this))
        .toString()
} catch (_: CharacterCodingException) {
    null
}

internal fun String.percentDecoded(): String = if ('%' !in this) {
    this
} else {
    try {
        // URLDecoder is for forms: it would also turn a plus into a space.
        java.net.URLDecoder.decode(replace("+", "%2B"), "UTF-8")
    } catch (_: IllegalArgumentException) {
        this
    }
}
