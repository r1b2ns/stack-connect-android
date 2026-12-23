package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_audit_handed
import one.zerosixteen.stackconnect.core.resources.copied
import one.zerosixteen.stackconnect.core.resources.export
import one.zerosixteen.stackconnect.core.resources.face_id
import one.zerosixteen.stackconnect.core.resources.files
import one.zerosixteen.stackconnect.core.resources.key_form
import one.zerosixteen.stackconnect.core.resources.nothing_left_this_device
import one.zerosixteen.stackconnect.core.resources.read
import one.zerosixteen.stackconnect.core.resources.shared
import one.zerosixteen.stackconnect.core.resources.with_token
import org.jetbrains.compose.resources.StringResource
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** One request and its answer as they were on the network, secrets included. Never logged, never stored as is. */
class AuditExchange(
    val source: AuditSource,
    val startedAt: Instant,
    val durationMillis: Long?,
    val method: String,
    val url: String,
    val requestHeaders: List<Pair<String, String>> = emptyList(),
    val requestBody: ByteArray? = null,
    val requestBodyLength: Long = requestBody?.size?.toLong() ?: 0,
    val statusCode: Int? = null,
    val responseHeaders: List<Pair<String, String>> = emptyList(),
    val responseBody: ByteArray? = null,
    val responseBodyLength: Long = responseBody?.size?.toLong() ?: 0,
    val wireBytesSent: Long? = null,
    val wireBytesReceived: Long? = null,
    val tlsVersion: String? = null,
    val httpVersion: String? = null,
    val errorDescription: String? = null,
    val origin: UiText? = null,
    val purpose: UiText? = null,
    val accountName: String? = null,
)

/** What the Rust core knows about an exchange besides its bytes. */
data class AuditAnnotations(
    val category: AuditCategory? = null,
    val credential: CredentialHint? = null,
    val requestBodyState: BodyState? = null,
    val responseBodyState: BodyState? = null,
    val operation: String? = null,
    val parentOrigin: UiText? = null,
    val attempt: Int? = null,
    val coreAccountId: String? = null,
    val extraSecretFields: Set<String> = emptySet(),
) {
    enum class BodyState { CAPTURED, EMPTY, TRUNCATED, BINARY, NOT_CAPTURED, UNAVAILABLE }

    sealed interface CredentialHint {
        data object Unauthenticated : CredentialHint

        data class Known(val kind: AuditCredentialKind, val expiresAt: Instant?) : CredentialHint
    }
}

/** The names of the accounts behind the id the core connects with (issuer id, Apple ID, client email…). */
fun interface AuditAccountNames {
    suspend fun nameOf(coreAccountId: String): String?
}

data class AuditExport(
    val formatName: String,
    val subject: String,
    val wasCopied: Boolean,
    val includesRealToken: Boolean,
    val byteCount: Long,
)

/** What the app told a library of Google about its use, or about a problem. */
data class AuditTelemetry(val library: String, val name: String, val values: Map<String, String>, val purpose: StringResource)

/** Masks what the app sent and received and keeps it in the [store]. */
class AuditRecorder(
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val vault: AuditSecretVault,
    private val accounts: AuditAccountNames,
    private val identity: AuditAppIdentity,
    private val relay: AuditRelayMasker,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val texts: suspend (UiText) -> String,
) {
    private val tokenExpiries = ConcurrentHashMap<String, Instant>()

    /** Returns at once; the work happens in the background. */
    fun record(exchange: AuditExchange, annotations: AuditAnnotations = AuditAnnotations()) {
        scope.launch { save(exchange, annotations) }
    }

    fun recordFileImport(fileName: String, byteCount: Long) {
        scope.launch {
            val form = UiText.of(Res.string.key_form, maskedFileName(fileName))
            store.append(
                localEvent(AuditEventKind.FILE_IMPORT, "IMPORT", UiText.of(Res.string.files), texts(form), UiText.of(Res.string.read))
                    .copy(direction = AuditDirection.INBOUND, bytesReceived = byteCount),
            )
        }
    }

    suspend fun recordExport(export: AuditExport) {
        val host = UiText.of(if (export.includesRealToken) Res.string.with_token else Res.string.export, export.formatName)
        val status = when {
            export.includesRealToken -> Res.string.face_id
            export.wasCopied -> Res.string.copied
            else -> Res.string.shared
        }
        store.append(
            localEvent(AuditEventKind.EXPORT, "EXPORT", host, export.subject, UiText.of(status)).copy(bytesSent = export.byteCount),
        )
    }

    /** Google's libraries talk to their servers on their own, in part from another process: this is what they were told. */
    fun recordTelemetry(record: AuditTelemetry) {
        val body = JsonObject(record.values.mapValues { JsonPrimitive(it.value) }).toString()
        scope.launch {
            store.append(
                localEvent(
                    AuditEventKind.TELEMETRY,
                    "LOG",
                    UiText.Plain(record.library),
                    record.name,
                    UiText.of(Res.string.android_audit_handed),
                ).copy(
                    category = AuditCategory.TELEMETRY,
                    purpose = texts(UiText.of(record.purpose)),
                    bytesSent = body.encodeToByteArray().size.toLong(),
                    requestBody = AuditBody(
                        AuditBodyContent.TEXT,
                        body,
                        body.encodeToByteArray().size.toLong(),
                        "application/json",
                        format = AuditBodyFormat.JSON,
                    ),
                ),
            )
        }
    }

    /** At start and once a day. */
    suspend fun purgeExpired(): Int = store.purge(settings.currentRetention().cutoff(clock.now()))

    /** Also makes the secrets of any copy of the log unreadable. */
    suspend fun deleteAll() {
        store.deleteAll()
        vault.destroyKey()
    }

    internal suspend fun save(exchange: AuditExchange, annotations: AuditAnnotations = AuditAnnotations()) {
        store.append(event(exchange, annotations))
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private suspend fun event(exchange: AuditExchange, annotations: AuditAnnotations): AuditEvent {
        val url = AuditUrl.of(exchange.url)
        val isRelay = relay.isRelay(url.host)
        val catalog = if (isRelay) AuditHostCatalog.relay else AuditHostCatalog.entry(url.host, url.path)
        val category = annotations.category ?: catalog.category
        rememberTokenExpiry(exchange)
        val requestHeaders = exchange.requestHeaders.map { (name, value) -> AuditSecretMasker.maskHeader(name, value) }
        val responseHeaders = exchange.responseHeaders.map { (name, value) -> AuditSecretMasker.maskHeader(name, value) }
        val bodies = BodyRules(
            recordsBodies = settings.recordsFullBodiesNow(),
            secretFields = annotations.extraSecretFields + if (isRelay) AuditRelayMasker.bodyFields else emptySet(),
            // The core hands its bodies over already decoded.
            isEncoded = exchange.source == AuditSource.APP,
            relay = relay,
        )
        // The app's own telemetry and its relay: these secrets are not the user's, nobody can reveal them.
        val keepsSecrets = !isRelay && category != AuditCategory.TELEMETRY
        val event = AuditEvent(
            id = UUID.randomUUID().toString().uppercase(),
            kind = AuditEventKind.HTTP,
            direction = AuditDirection.OUTBOUND,
            category = category,
            date = exchange.startedAt,
            durationMillis = exchange.durationMillis,
            method = exchange.method.uppercase(),
            url = if (isRelay) null else relay.maskUrls(AuditSecretMasker.maskUrl(exchange.url)),
            host = if (isRelay) AuditRelayMasker.LABEL else url.host,
            path = if (isRelay) AuditRelayMasker.redactedPath(url.path) else relay.maskUrls(AuditSecretMasker.maskedPathAndQuery(url)),
            statusCode = exchange.statusCode,
            errorDescription = exchange.errorDescription?.let { relay.maskUrls(AuditSecretMasker.maskFreeText(it)) },
            bytesSent = exchange.requestBodyLength,
            bytesReceived = exchange.responseBodyLength,
            wireBytesSent = exchange.wireBytesSent,
            wireBytesReceived = exchange.wireBytesReceived,
            connection = listOfNotNull(exchange.tlsVersion, exchange.httpVersion).joinToString(" · ").ifEmpty { null },
            origin = exchange.origin?.let { texts(it) },
            purpose = texts(exchange.purpose ?: UiText.of(catalog.purpose)),
            accountName = exchange.accountName ?: annotations.coreAccountId?.let { accounts.nameOf(it) },
            requestHeaders = requestHeaders.map { if (keepsSecrets) it else it.withoutPreview(isRelay) },
            responseHeaders = responseHeaders.map { if (keepsSecrets) it else it.withoutPreview(isRelay) },
            requestBody = bodies.body(
                exchange.requestBody,
                exchange.requestBodyLength,
                exchange.requestHeaders,
                annotations.requestBodyState,
            ),
            responseBody = bodies.body(
                exchange.responseBody,
                exchange.responseBodyLength,
                exchange.responseHeaders,
                annotations.responseBodyState,
            ),
            credential = if (keepsSecrets) credential(exchange, annotations.credential) else null,
            sealedSecrets = if (keepsSecrets) sealed(exchange, category) else null,
            source = exchange.source,
            operation = annotations.operation,
            parentOrigin = annotations.parentOrigin?.let { texts(it) },
            attempt = annotations.attempt,
        )
        return identity.sanitize(event)
    }

    private suspend fun sealed(exchange: AuditExchange, category: AuditCategory): String? {
        fun secrets(headers: List<Pair<String, String>>, isRequest: Boolean) = headers
            .mapIndexedNotNull { index, (name, value) ->
                if (AuditSecretMasker.isSecretHeader(name)) {
                    secretKey(isRequest, index) to identity.mask(value, category.isUserAccount)
                } else {
                    null
                }
            }
        return vault.seal((secrets(exchange.requestHeaders, true) + secrets(exchange.responseHeaders, false)).toMap())
    }

    private fun credential(exchange: AuditExchange, hint: AuditAnnotations.CredentialHint?): AuditCredential? {
        val decoded = exchange.requestHeaders
            .header("Authorization")
            ?.let { AuditSecretMasker.credential(it) { token -> tokenExpiries[hash(token)] } }
        return when (hint) {
            null -> {
                decoded
            }

            is AuditAnnotations.CredentialHint.Unauthenticated -> {
                null
            }

            is AuditAnnotations.CredentialHint.Known -> {
                val expiry = hint.expiresAt ?: decoded?.expiresAt?.takeIf { decoded.kind == hint.kind }
                AuditCredential(hint.kind, if (hint.kind.isShortLived) expiry else null)
            }
        }
    }

    /** Google's access tokens say nothing about themselves: the answer that issued one tells when it expires. */
    private fun rememberTokenExpiry(exchange: AuditExchange) {
        val body = exchange.responseBody?.takeIf { it.size < MAX_TOKEN_RESPONSE } ?: return
        val text = body.decodeToString()
        if ("access_token" !in text) return
        val json = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
        val token = (json?.get("access_token") as? JsonPrimitive)?.contentOrNull ?: return
        val lifetime = (json["expires_in"] as? JsonPrimitive)?.longOrNull ?: return
        val now = clock.now()
        tokenExpiries.values.removeAll { it <= now }
        tokenExpiries[hash(token)] = exchange.startedAt + (exchange.durationMillis ?: 0).milliseconds + lifetime.seconds
    }

    private suspend fun localEvent(kind: AuditEventKind, method: String, host: UiText, path: String, status: UiText) = AuditEvent(
        id = UUID.randomUUID().toString().uppercase(),
        kind = kind,
        direction = AuditDirection.OUTBOUND,
        category = AuditCategory.LOCAL,
        date = clock.now(),
        method = method,
        host = texts(host),
        path = path,
        statusText = texts(status),
        purpose = texts(UiText.of(Res.string.nothing_left_this_device)),
    )

    companion object {
        /** The name of a header's value inside the sealed secrets of its event. */
        fun secretKey(isRequest: Boolean, index: Int): String = "${if (isRequest) "request" else "response"}.$index"

        internal fun maskedFileName(name: String): String {
            val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            return (if (name.startsWith("AuthKey_")) "AuthKey_••••" else "••••") + extension
        }

        private const val MAX_TOKEN_RESPONSE = 64 * 1024

        private fun hash(token: String) = MessageDigest.getInstance("SHA-256").digest(token.encodeToByteArray()).toHexString()
    }
}

/** [hidesAll] for the relay; telemetry still shows the scheme and the cookie names. */
private fun AuditHeader.withoutPreview(hidesAll: Boolean): AuditHeader {
    val preview = maskedPreview
    val scheme = AuditSecretMasker.splitScheme(value)?.first
    return when {
        !isSecret || preview == null -> this
        hidesAll -> copy(maskedPreview = null)
        scheme != null -> copy(maskedPreview = "$scheme ${AuditSecretMasker.PREVIEW_DOTS}")
        "=" in preview -> this
        else -> copy(maskedPreview = AuditSecretMasker.PREVIEW_DOTS)
    }
}

private fun List<Pair<String, String>>.header(name: String): String? = firstOrNull { it.first.equals(name, ignoreCase = true) }?.second

/** Turns the bytes of a body into what is stored of it. */
private class BodyRules(
    private val recordsBodies: Boolean,
    private val secretFields: Set<String>,
    private val isEncoded: Boolean,
    private val relay: AuditRelayMasker,
) {
    fun body(data: ByteArray?, length: Long, headers: List<Pair<String, String>>, state: AuditAnnotations.BodyState?): AuditBody {
        val contentType = headers.header("Content-Type")
        val byteCount = maxOf(length, data?.size?.toLong() ?: 0)
        val content = knownContent(state) ?: AuditBodyContent.EMPTY.takeIf { byteCount == 0L }
        return when {
            content != null -> {
                AuditBody(content, byteCount = byteCount, contentType = contentType)
            }

            !recordsBodies || data == null || data.size > AUDIT_MAX_BODY_BYTES -> {
                AuditBody(AuditBodyContent.NOT_RECORDED, byteCount = byteCount, contentType = contentType)
            }

            else -> {
                val encoding = if (isEncoded) AuditBodyDecoder.encodingName(headers.header("Content-Encoding")) else null
                decoded(data, encoding, AuditBody(AuditBodyContent.BINARY, byteCount = byteCount, contentType = contentType))
                    .let { if (state == AuditAnnotations.BodyState.TRUNCATED) it.copy(isTruncated = true) else it }
            }
        }
    }

    private fun knownContent(state: AuditAnnotations.BodyState?): AuditBodyContent? = when (state) {
        AuditAnnotations.BodyState.EMPTY -> AuditBodyContent.EMPTY
        AuditAnnotations.BodyState.BINARY -> AuditBodyContent.BINARY
        AuditAnnotations.BodyState.NOT_CAPTURED -> AuditBodyContent.NOT_RECORDED
        AuditAnnotations.BodyState.UNAVAILABLE -> AuditBodyContent.UNAVAILABLE
        AuditAnnotations.BodyState.CAPTURED, AuditAnnotations.BodyState.TRUNCATED, null -> null
    }

    private fun decoded(data: ByteArray, encoding: String?, binary: AuditBody): AuditBody {
        if (encoding == null) return readable(data, binary)
        return when (val result = AuditBodyDecoder.decode(data, encoding, AUDIT_MAX_BODY_BYTES)) {
            is AuditBodyDecoder.Result.Passthrough -> readable(data, binary)

            is AuditBodyDecoder.Result.Decoded -> readable(
                result.data,
                binary.copy(encoding = encoding, decodedByteCount = result.data.size.toLong(), isTruncated = result.isTruncated),
            )

            AuditBodyDecoder.Result.Unsupported, AuditBodyDecoder.Result.Failed -> binary.copy(encoding = encoding)
        }
    }

    private fun readable(data: ByteArray, binary: AuditBody): AuditBody {
        val masked = AuditSecretMasker.maskBody(data, binary.contentType, secretFields)
        if (masked != null) {
            val isJson = masked.startsWith("{") || masked.startsWith("[")
            return binary.with(masked, if (isJson) AuditBodyFormat.JSON else AuditBodyFormat.TEXT)
        }
        val mayBeProtobuf = binary.encoding != null || "protobuf" in binary.contentType.orEmpty().lowercase()
        val tree = if (mayBeProtobuf) AuditProtobufDecoder.decode(data) else null
        return tree?.let { binary.with(AuditSecretMasker.maskFreeText(it), AuditBodyFormat.PROTOBUF) } ?: binary
    }

    private fun AuditBody.with(text: String, format: AuditBodyFormat): AuditBody {
        val safe = relay.maskUrls(text)
        val bytes = safe.encodeToByteArray()
        val isCut = bytes.size > MAX_STORED_BYTES
        return copy(
            content = AuditBodyContent.TEXT,
            text = if (isCut) bytes.decodeToString(0, MAX_STORED_BYTES) else safe,
            isTruncated = isTruncated || isCut,
            format = format,
        )
    }

    companion object {
        const val MAX_STORED_BYTES = 256 * 1024
    }
}

/** The largest body worth keeping in memory for the audit. */
const val AUDIT_MAX_BODY_BYTES: Int = 8 * 1024 * 1024
