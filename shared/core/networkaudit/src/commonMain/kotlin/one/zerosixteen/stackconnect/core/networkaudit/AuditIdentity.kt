package one.zerosixteen.stackconnect.core.networkaudit

import java.net.URLEncoder

/**
 * Hides what identifies StackConnect itself, not the user: its application id, its Firebase project and its OAuth
 * clients. In traffic of an account of the user only the OAuth clients are hidden, so the user's data stays visible.
 */
class AuditAppIdentity(
    applicationIds: List<String> = emptyList(),
    firebaseValues: List<String> = emptyList(),
    oauthClientIds: List<String> = emptyList(),
) {
    private val everywhere: List<String>
    private val inAppTraffic: List<String>

    init {
        val oauth = oauthClientIds.flatMap { id ->
            if (id.endsWith(OAUTH_SUFFIX)) listOf(id, OAUTH_REVERSED_PREFIX + id.removeSuffix(OAUTH_SUFFIX)) else listOf(id)
        }
        everywhere = expand(oauth)
        inAppTraffic = expand(applicationIds + firebaseValues + oauth)
    }

    // The longest first: a value can contain another one.
    private fun expand(values: List<String>): List<String> = values
        .filter { it.length >= MINIMUM_LENGTH }
        .flatMap { listOf(it, URLEncoder.encode(it, "UTF-8")) }
        .distinct()
        .sortedWith(compareByDescending<String> { it.length }.thenBy { it })

    fun mask(text: String, isUserAccount: Boolean): String =
        (if (isUserAccount) everywhere else inAppTraffic).fold(text) { result, value -> result.replace(value, MASK) }

    fun sanitize(event: AuditEvent): AuditEvent {
        fun mask(text: String) = mask(text, event.category.isUserAccount)

        fun mask(header: AuditHeader): AuditHeader {
            val masked = header.copy(value = mask(header.value), maskedPreview = header.maskedPreview?.let(::mask))
            return if (masked == header) header else masked.copy(isAppData = true)
        }
        val sanitized = event.copy(
            host = mask(event.host),
            path = mask(event.path),
            url = event.url?.let(::mask),
            requestHeaders = event.requestHeaders.map(::mask),
            responseHeaders = event.responseHeaders.map(::mask),
            requestBody = event.requestBody.copy(text = event.requestBody.text?.let(::mask)),
            responseBody = event.responseBody.copy(text = event.responseBody.text?.let(::mask)),
        )
        return if (sanitized == event) event else sanitized.copy(hidesAppData = true)
    }

    companion object {
        const val MASK = "[APP]"
        private const val MINIMUM_LENGTH = 6
        private const val OAUTH_SUFFIX = ".apps.googleusercontent.com"
        private const val OAUTH_REVERSED_PREFIX = "com.googleusercontent.apps."
    }
}

/** The push relay is private infrastructure: no address, no URL and no secret of it is ever stored. */
class AuditRelayMasker(relayUrl: String?) {
    private val host = relayUrl
        ?.let {
            AuditUrl
                .of(it)
                .host
                .trim()
                .lowercase()
        }?.ifEmpty { null }
    private val pattern = host?.let {
        Regex("""https?:(?:\\?/){2}${Regex.escape(it)}(?::\d+)?(?:(?:\\?/)[^"\s,}\]]*)?""", RegexOption.IGNORE_CASE)
    }

    fun isRelay(host: String): Boolean = this.host != null && host.lowercase() == this.host

    fun maskUrls(text: String): String = pattern?.replace(text, Regex.escapeReplacement(PLACEHOLDER)) ?: text

    companion object {
        const val LABEL = "StackConnect push service"
        const val PLACEHOLDER = "[StackConnect push service]"
        val bodyFields: Set<String> =
            setOf("url", "secret", "devicesecret", "token", "pushtostarttoken", "alerttoken", "reviewpushtostarttoken")

        fun redactedPath(path: String): String {
            val segments = path.split('/').filter { it.isNotEmpty() }
            return "/" + segments.take(2).joinToString("/") + if (segments.size > 2) "/…" else ""
        }
    }
}
