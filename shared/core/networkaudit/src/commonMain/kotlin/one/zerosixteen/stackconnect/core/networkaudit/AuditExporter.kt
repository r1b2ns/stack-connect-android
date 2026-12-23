package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Instant

enum class AuditExportFormat(val fileExtension: String) { JSON("json"), HAR("har"), CSV("csv"), CURL("sh"), TEXT("txt") }

/** Whether the real token of an event may leave the app inside a cURL command. */
sealed interface AuditTokenInclusion {
    data object NotApplicable : AuditTokenInclusion

    data object AlwaysMasked : AuditTokenInclusion

    data object AppTelemetry : AuditTokenInclusion

    data class UnknownValidity(val kind: AuditCredentialKind) : AuditTokenInclusion

    data class Expired(val kind: AuditCredentialKind, val at: Instant) : AuditTokenInclusion

    data class Available(val kind: AuditCredentialKind, val until: Instant) : AuditTokenInclusion

    companion object {
        fun of(event: AuditEvent, now: Instant): AuditTokenInclusion {
            val credential = event.credential
            val expiry = credential?.expiresAt
            return when {
                event.kind == AuditEventKind.HTTP && event.category == AuditCategory.TELEMETRY -> {
                    if (event.requestHeaders.any { it.isSecret }) AppTelemetry else NotApplicable
                }

                event.requestHeaders.none { it.name.equals("Authorization", ignoreCase = true) } -> {
                    NotApplicable
                }

                credential == null || !credential.kind.isShortLived -> {
                    AlwaysMasked
                }

                expiry == null -> {
                    UnknownValidity(credential.kind)
                }

                expiry > now -> {
                    Available(credential.kind, expiry)
                }

                else -> {
                    Expired(credential.kind, expiry)
                }
            }
        }
    }
}

/** Labels of the text format, from resources. */
data class AuditTextLabels(
    val status: (String) -> String,
    val date: (Instant) -> String,
    val origin: (String) -> String,
    val purpose: (String) -> String,
    val sizes: (sent: Long, received: Long) -> String,
    val request: String,
    val response: String,
    val failed: String,
)

/** Writes events as files. Everything is masked again on the way out. */
class AuditExporter(private val appVersion: String, private val zone: ZoneId = ZoneId.systemDefault()) {
    fun json(events: List<AuditEvent>, includesBodies: Boolean): String = pretty(JsonArray(events.map { json(it, includesBodies) }))

    fun json(event: AuditEvent, includesBody: Boolean, isSingle: Boolean): String =
        if (isSingle) pretty(json(event, includesBody)) else json(listOf(event), includesBody)

    private fun json(event: AuditEvent, includesBody: Boolean): JsonObject = objectOf(
        "id" to event.id,
        "time" to timestamp(event.date),
        "kind" to event.kind.rawValue,
        "direction" to event.direction.rawValue,
        "category" to event.category.rawValue,
        "method" to event.method,
        "url" to event.url,
        "host" to event.host,
        "path" to event.path,
        "status" to event.statusCode,
        "statusText" to event.statusText,
        "error" to event.errorDescription,
        "durationMs" to event.durationMillis,
        "bytesSent" to event.bytesSent,
        "bytesReceived" to event.bytesReceived,
        "connection" to event.connection,
        "origin" to event.origin,
        "purpose" to event.purpose,
        "account" to event.accountName,
        "requestHeaders" to event.requestHeaders.asObject(),
        "responseHeaders" to event.responseHeaders.asObject(),
        "requestBody" to event.requestBody.text.takeIf { includesBody },
        "responseBody" to event.responseBody.text.takeIf { includesBody },
    )

    private fun List<AuditHeader>.asObject() =
        JsonObject(groupBy({ it.name }, { it.value }).mapValues { (_, values) -> JsonPrimitive(values.joinToString(", ")) })

    /** HTTP Archive 1.2. */
    fun har(events: List<AuditEvent>, includesBodies: Boolean): String {
        val entries = events.filter { it.kind == AuditEventKind.HTTP }.map { harEntry(it, includesBodies) }
        val creator = objectOf("name" to "StackConnect", "version" to appVersion)
        return pretty(objectOf("log" to objectOf("version" to "1.2", "creator" to creator, "entries" to JsonArray(entries))))
    }

    private fun harEntry(event: AuditEvent, includesBodies: Boolean): JsonObject {
        val url = event.fullUrl
        val version = event.connection?.split(" · ")?.lastOrNull { it.startsWith("HTTP") } ?: "HTTP/1.1"
        val duration = event.durationMillis ?: 0
        val requestText = event.requestBody.text.takeIf { includesBodies }
        val request = objectOf(
            "method" to event.method,
            "url" to url,
            "httpVersion" to version,
            "headers" to event.requestHeaders.asPairs(),
            "queryString" to queryItems(url),
            "cookies" to JsonArray(emptyList()),
            "headersSize" to -1,
            "bodySize" to event.bytesSent,
            "postData" to requestText?.let {
                objectOf("mimeType" to (event.requestBody.contentType ?: "application/octet-stream"), "text" to it)
            },
        )
        val response = objectOf(
            "status" to (event.statusCode ?: 0),
            "statusText" to (event.statusCode?.let(AuditStatus::reason) ?: event.errorDescription.orEmpty()),
            "httpVersion" to version,
            "headers" to event.responseHeaders.asPairs(),
            "cookies" to JsonArray(emptyList()),
            "content" to objectOf(
                "size" to event.bytesReceived,
                "mimeType" to event.responseBody.contentType.orEmpty(),
                "text" to event.responseBody.text.takeIf { includesBodies },
            ),
            "redirectURL" to "",
            "headersSize" to -1,
            "bodySize" to (event.wireBytesReceived ?: event.bytesReceived),
        )
        return objectOf(
            "startedDateTime" to timestamp(event.date),
            "time" to duration,
            "request" to request,
            "response" to response,
            "cache" to JsonObject(emptyMap()),
            "timings" to objectOf("send" to 0, "wait" to duration, "receive" to 0),
            "comment" to listOfNotNull(event.origin, event.purpose).joinToString(" · "),
        )
    }

    private fun List<AuditHeader>.asPairs() = JsonArray(map { objectOf("name" to it.name, "value" to it.value) })

    private fun queryItems(url: String): JsonArray {
        val query = url.substringAfter('?', "").substringBefore('#')
        return JsonArray(
            query.split('&').filter { it.isNotEmpty() }.map {
                objectOf("name" to it.substringBefore('=').percentDecoded(), "value" to it.substringAfter('=', "").percentDecoded())
            },
        )
    }

    fun csv(events: List<AuditEvent>): String {
        val lines = events.map { event ->
            listOf(
                timestamp(event.date),
                event.direction.rawValue,
                event.method,
                event.host,
                event.path,
                event.statusCode?.toString() ?: event.statusText ?: event.errorDescription.orEmpty(),
                event.bytesSent.toString(),
                event.bytesReceived.toString(),
                event.category.rawValue,
            ).joinToString(",", transform = ::csvField)
        }
        return AuditSecretMasker.maskFreeText((listOf(CSV_HEADER) + lines).joinToString("\n", postfix = "\n"))
    }

    private fun csvField(value: String) = if (value.any { it in ",\"\n\r" }) "\"${value.replace("\"", "\"\"")}\"" else value

    /** [realAuthorization] only for a token that [AuditTokenInclusion] says is available, after the user unlocked it. */
    fun curl(event: AuditEvent, includesBody: Boolean, realAuthorization: String? = null): String {
        val method = if (event.method == "GET") "" else " -X ${event.method}"
        val body = event.requestBody.text?.takeIf { includesBody && it.isNotEmpty() }
        // The body goes out decoded: its Content-Encoding would lie.
        val sendsDecoded = body != null && event.requestBody.isDecoded
        val headers = event.requestHeaders
            .filterNot {
                it.name.lowercase() in skippedCurlHeaders ||
                    (sendsDecoded && it.name.equals("Content-Encoding", ignoreCase = true))
            }.map { header ->
                val isAuthorization = header.name.equals("Authorization", ignoreCase = true)
                val value = realAuthorization?.takeIf { isAuthorization } ?: AuditSecretMasker.maskFreeText(header.value)
                "-H ${quoted("${header.name}: $value")}"
            }
        val data = body?.let { "--data-raw ${quoted(AuditSecretMasker.maskFreeText(it))}" }
        val command = (listOf("curl$method ${quoted(AuditSecretMasker.maskFreeText(event.fullUrl))}") + headers + listOfNotNull(data))
            .joinToString(" \\\n  ")
        val note = "# The body was sent ${event.requestBody.encoding}-compressed; " +
            "it is shown decompressed and Content-Encoding is left out.\n"
        return if (sendsDecoded) note + command else command
    }

    private fun quoted(value: String) = "'" + value.replace("'", "'\\''") + "'"

    fun text(event: AuditEvent, includesBody: Boolean, labels: AuditTextLabels): String {
        val status = AuditStatus.title(event, labels.failed) + event.durationMillis?.let { " · $it ms" }.orEmpty()
        val lines = buildList {
            add("${event.method} ${event.url ?: "${event.host} ${event.path}"}")
            add(labels.status(status))
            add(labels.date(event.date))
            event.origin?.let { add(labels.origin(it)) }
            event.purpose?.let { add(labels.purpose(it)) }
            add(labels.sizes(event.bytesSent, event.bytesReceived))
            event.requestHeaders.forEach { add("${it.name}: ${it.value}") }
            if (includesBody) {
                event.requestBody.text
                    ?.ifEmpty { null }
                    ?.let { addAll(listOf("", labels.request, it)) }
                event.responseBody.text
                    ?.ifEmpty { null }
                    ?.let { addAll(listOf("", labels.response, it)) }
            }
        }
        return AuditSecretMasker.maskFreeText(lines.joinToString("\n"))
    }

    private fun timestamp(date: Instant): String =
        isoFormat.format(
            java.time.Instant
                .ofEpochMilli(date.toEpochMilliseconds())
                .atZone(zone),
        )

    private fun pretty(element: JsonElement) =
        AuditSecretMasker.maskFreeText(prettyJson.encodeToString(JsonElement.serializer(), element.sorted()))

    private companion object {
        const val CSV_HEADER = "time,direction,method,host,path,status,sent,received,category"
        val skippedCurlHeaders = setOf("content-length", "host", "connection")
        val isoFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")

        @OptIn(ExperimentalSerializationApi::class)
        val prettyJson = Json {
            prettyPrint = true
            prettyPrintIndent = "  "
        }
    }
}

private val AuditEvent.fullUrl: String get() = url ?: "https://$host$path"

/** Fields without a value are left out. */
private fun objectOf(vararg fields: Pair<String, Any?>) = JsonObject(
    fields
        .mapNotNull { (name, value) ->
            when (value) {
                null, JsonNull -> null
                is JsonElement -> name to value
                is Number -> name to JsonPrimitive(value)
                else -> name to JsonPrimitive(value.toString())
            }
        }.toMap(),
)

private fun JsonElement.sorted(): JsonElement = when (this) {
    is JsonObject -> JsonObject(entries.sortedBy { it.key }.associate { it.key to it.value.sorted() })
    is JsonArray -> JsonArray(map { it.sorted() })
    is JsonPrimitive -> this
}

object AuditStatus {
    private val reasons = mapOf(
        200 to "OK",
        201 to "Created",
        202 to "Accepted",
        204 to "No Content",
        301 to "Moved Permanently",
        302 to "Found",
        304 to "Not Modified",
        307 to "Temporary Redirect",
        308 to "Permanent Redirect",
        400 to "Bad Request",
        401 to "Unauthorized",
        403 to "Forbidden",
        404 to "Not Found",
        409 to "Conflict",
        410 to "Gone",
        422 to "Unprocessable Content",
        429 to "Too Many Requests",
        500 to "Internal Server Error",
        502 to "Bad Gateway",
        503 to "Service Unavailable",
        504 to "Gateway Timeout",
    )

    fun reason(code: Int): String = reasons[code].orEmpty()

    /** `404 Not Found`, or what a local event says about itself. */
    fun title(event: AuditEvent, failed: String): String = when {
        event.statusCode != null -> "${event.statusCode} ${reason(event.statusCode)}".trim()
        event.statusText != null -> event.statusText
        event.errorDescription != null -> failed
        else -> "—"
    }
}
