package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.time.Instant

@Serializable
enum class AuditCategory(val rawValue: String) {
    @SerialName("apple")
    APPLE("apple"),

    @SerialName("google")
    GOOGLE("google"),

    @SerialName("telemetry")
    TELEMETRY("telemetry"),

    @SerialName("local")
    LOCAL("local"),

    @SerialName("code")
    CODE("code"),

    @SerialName("other")
    OTHER("other"),
    ;

    /** Traffic of an account of the user, where the values of the user stay readable. */
    val isUserAccount: Boolean get() = this == APPLE || this == GOOGLE
}

@Serializable
enum class AuditEventKind(val rawValue: String) {
    @SerialName("http")
    HTTP("http"),

    @SerialName("fileImport")
    FILE_IMPORT("fileImport"),

    @SerialName("export")
    EXPORT("export"),

    /** Given to a library that sends it by itself: what goes on the network, and when, is not known. */
    @SerialName("telemetry")
    TELEMETRY("telemetry"),
}

@Serializable
enum class AuditDirection(val rawValue: String) {
    @SerialName("outbound")
    OUTBOUND("outbound"),

    @SerialName("inbound")
    INBOUND("inbound"),
}

@Serializable
enum class AuditSource {
    /** A request of the app's own HTTP client. */
    @SerialName("app")
    APP,

    @SerialName("rustCore")
    RUST_CORE,
}

@Serializable
data class AuditHeader(
    val name: String,
    val value: String,
    val isSecret: Boolean = false,
    val maskedPreview: String? = null,
    val isAppData: Boolean = false,
)

@Serializable
enum class AuditBodyContent {
    @SerialName("text")
    TEXT,

    @SerialName("binary")
    BINARY,

    @SerialName("notRecorded")
    NOT_RECORDED,

    @SerialName("unavailable")
    UNAVAILABLE,

    @SerialName("empty")
    EMPTY,
}

@Serializable
enum class AuditBodyFormat {
    @SerialName("json")
    JSON,

    @SerialName("text")
    TEXT,

    @SerialName("protobuf")
    PROTOBUF,
}

/** [text] is only there with [AuditBodyContent.TEXT], already masked. */
@Serializable
data class AuditBody(
    val content: AuditBodyContent,
    val text: String? = null,
    val byteCount: Long = 0,
    val contentType: String? = null,
    val isTruncated: Boolean = false,
    val encoding: String? = null,
    val decodedByteCount: Long? = null,
    val format: AuditBodyFormat? = null,
) {
    val isDecoded: Boolean get() = encoding != null && decodedByteCount != null

    companion object {
        val Empty = AuditBody(AuditBodyContent.EMPTY)
    }
}

@Serializable
enum class AuditCredentialKind {
    @SerialName("appStoreConnectJWT")
    APP_STORE_CONNECT_JWT,

    @SerialName("googleAccessToken")
    GOOGLE_ACCESS_TOKEN,

    @SerialName("appleSessionCookie")
    APPLE_SESSION_COOKIE,

    @SerialName("oauthAssertion")
    OAUTH_ASSERTION,

    /** The token of a code host. It lives for months, so it never leaves the app unmasked. */
    @SerialName("accessToken")
    ACCESS_TOKEN,

    @SerialName("other")
    OTHER,
    ;

    /** Only these may leave the app unmasked, inside a cURL command, while valid. */
    val isShortLived: Boolean get() = this == APP_STORE_CONNECT_JWT || this == GOOGLE_ACCESS_TOKEN
}

@Serializable
data class AuditCredential(
    val kind: AuditCredentialKind,
    @Serializable(EpochMillisSerializer::class) val expiresAt: Instant? = null,
)

@Serializable
data class AuditEvent(
    val id: String,
    val kind: AuditEventKind,
    val direction: AuditDirection,
    val category: AuditCategory,
    @Serializable(EpochMillisSerializer::class) val date: Instant,
    val durationMillis: Long? = null,
    val method: String,
    val url: String? = null,
    val host: String,
    val path: String,
    val statusCode: Int? = null,
    val statusText: String? = null,
    val errorDescription: String? = null,
    val bytesSent: Long = 0,
    val bytesReceived: Long = 0,
    val wireBytesSent: Long? = null,
    val wireBytesReceived: Long? = null,
    val connection: String? = null,
    val origin: String? = null,
    val purpose: String? = null,
    val accountName: String? = null,
    val requestHeaders: List<AuditHeader> = emptyList(),
    val responseHeaders: List<AuditHeader> = emptyList(),
    val requestBody: AuditBody = AuditBody.Empty,
    val responseBody: AuditBody = AuditBody.Empty,
    val credential: AuditCredential? = null,
    /** The secret header values, encrypted, Base64. */
    val sealedSecrets: String? = null,
    val source: AuditSource? = null,
    val operation: String? = null,
    val parentOrigin: String? = null,
    val attempt: Int? = null,
    val hidesAppData: Boolean = false,
) {
    val isSuccess: Boolean
        get() = when {
            errorDescription != null -> false
            statusCode == null -> kind != AuditEventKind.HTTP
            else -> statusCode in 200..<400
        }

    val summary: AuditEventSummary
        get() = AuditEventSummary(
            id,
            kind,
            direction,
            category,
            date,
            method,
            host,
            path,
            statusCode,
            statusText,
            isSuccess,
            bytesSent,
            bytesReceived,
        )
}

/** One line of the day's index: what the list shows without opening each event. */
@Serializable
data class AuditEventSummary(
    val id: String,
    val kind: AuditEventKind,
    val direction: AuditDirection,
    val category: AuditCategory,
    @Serializable(EpochMillisSerializer::class) val date: Instant,
    val method: String,
    val host: String,
    val path: String,
    val statusCode: Int? = null,
    val statusText: String? = null,
    val isSuccess: Boolean,
    val bytesSent: Long = 0,
    val bytesReceived: Long = 0,
)

data class AuditStorageStats(val eventCount: Int = 0, val byteCount: Long = 0, val oldestDate: Instant? = null)

internal object EpochMillisSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("EpochMillis", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeLong(value.toEpochMilliseconds())

    override fun deserialize(decoder: Decoder): Instant = Instant.fromEpochMilliseconds(decoder.decodeLong())
}
