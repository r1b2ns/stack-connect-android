package one.zerosixteen.stackconnect.android.inspector

import io.github.r1b2ns.stackaudit.Header
import io.github.r1b2ns.stackaudit.HttpExchange
import io.github.r1b2ns.stackaudit.Secrets
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditRelayMasker
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretMasker
import one.zerosixteen.stackconnect.core.networkaudit.AuditUrl

/**
 * What StackAudit masks on top of its own list. It compares without case and takes `-` and `_` as the same. The first
 * part of both lists is the one of the iOS app (`StackAuditSecretNames`): change them together.
 */
object InspectorSecretNames {
    val headers = listOf(
        "X-Goog-Api-Key",
        "X-Goog-Firebase-Installations-Auth",
        "X-Firebase-AppCheck",
        "X-Apple-ID-Session-Id",
        "X-Apple-Session-Token",
        "scnt",
        // The proof of this device for the push service
        "X-Attest-Timestamp",
        "X-Attest-Assertion",
        // GitLab
        "Private-Token",
        "Job-Token",
    )
    val fields = listOf(
        "assertion",
        "client_assertion",
        "code_verifier",
        "codeVerifier",
        "subject_token",
        "private_key",
        "privateKey",
        "private_key_pem",
        "privateKeyPem",
        "p8",
        "session_token",
        "sessionToken",
        "auth_token",
        "authToken",
        "X-Goog-Signature",
        // Webhooks and the push service
        "secret",
        "deviceSecret",
    )

    private val headerNames = headers.mapTo(mutableSetOf(), String::lowercase)

    /** As the network audit compares names: lower case, without `-` and `_`. */
    val auditFields = fields.mapTo(mutableSetOf()) { name -> name.lowercase().filterNot { it == '-' || it == '_' } }

    fun isSecretHeader(name: String): Boolean = name.lowercase() in headerNames

    fun rules() = Secrets.Mask {
        headers.forEach(::header)
        fields.forEach(::jsonField)
    }
}

/**
 * Takes the secrets out before StackAudit gets to see them, with the rules of the network audit of the user, which know
 * keys and tokens by their form too. StackAudit masks again by name. The push service stays out altogether: its address
 * is private, also inside what is sent to others, like the address of a webhook.
 */
class InspectorCleaner(relayUrl: String?, private val relay: AuditRelayMasker, private val identity: AuditAppIdentity) {
    private val relayHost = relayUrl?.let { AuditUrl.of(it).host.trim() }?.ifEmpty { null }
    private val encodedRelayUrl = relayHost?.let {
        Regex("""https?%3A%2F%2F${Regex.escape(it)}[^&\s"]*""", RegexOption.IGNORE_CASE)
    }

    /** `null` for what must not be recorded. [secretFields] are written like [InspectorSecretNames.auditFields]. */
    fun clean(raw: HttpExchange, maxBodySize: Long, secretFields: Set<String> = emptySet()): HttpExchange? {
        if (relay.isRelay(AuditUrl.of(raw.url).host)) return null

        fun body(data: ByteArray?, type: String?): ByteArray? = data
            ?.takeIf { it.size <= maxBodySize }
            ?.let { AuditSecretMasker.maskBody(it, type, secretFields + InspectorSecretNames.auditFields) }
            ?.let { hideAddresses(it).encodeToByteArray() }

        return HttpExchange(
            source = raw.source,
            method = raw.method,
            url = hideAddresses(AuditSecretMasker.maskUrl(raw.url)),
            requestHeaders = raw.requestHeaders.map(::clean),
            requestBody = body(raw.requestBody, raw.requestContentType),
            requestContentType = raw.requestContentType,
            status = raw.status,
            responseHeaders = raw.responseHeaders.map(::clean),
            responseBody = body(raw.responseBody, raw.responseContentType),
            responseContentType = raw.responseContentType,
            startedAt = raw.startedAt,
            durationMs = raw.durationMs,
            error = raw.error?.let(::text),
            traceId = raw.traceId,
            protocol = raw.protocol,
            requestBodySize = raw.requestBodySize ?: raw.requestBody?.size?.toLong(),
            responseBodySize = raw.responseBodySize ?: raw.responseBody?.size?.toLong(),
        )
    }

    private fun clean(header: Header): Header {
        val isOurs = InspectorSecretNames.isSecretHeader(header.name)
        val value = if (isOurs) AuditSecretMasker.MASK else AuditSecretMasker.maskHeader(header.name, header.value).value
        return Header(header.name, text(value))
    }

    /** Text of any kind: an error, a header, a setting. */
    fun text(text: String): String =
        hideAddresses(AuditSecretMasker.maskFreeText(urls.replace(text) { AuditSecretMasker.maskUrl(it.value) }))

    private fun hideAddresses(text: String): String {
        val hidden = identity.mask(relay.maskUrls(text), isUserAccount = true)
        if (relayHost == null || encodedRelayUrl == null) return hidden
        return encodedRelayUrl
            .replace(hidden, Regex.escapeReplacement(AuditRelayMasker.PLACEHOLDER))
            .replace(relayHost, AuditRelayMasker.PLACEHOLDER, ignoreCase = true)
    }

    private companion object {
        val urls = Regex("""https?://[^\s"'<>)]+""")
    }
}
