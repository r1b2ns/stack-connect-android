package one.zerosixteen.stackconnect.core.network

import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.save
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.util.toMap
import one.zerosixteen.stackconnect.core.networkaudit.AUDIT_MAX_BODY_BYTES
import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations
import one.zerosixteen.stackconnect.core.networkaudit.AuditExchange
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditSource
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class NetworkAuditConfig {
    var recorder: () -> AuditRecorder? = { null }
}

/** Hands each exchange to the audit, one per attempt, after it finished. The request and the answer stay untouched. */
internal val NetworkAuditPlugin = createClientPlugin("NetworkAudit", ::NetworkAuditConfig) {
    val recorder = pluginConfig.recorder
    on(Send) { request ->
        val audit = recorder() ?: return@on proceed(request)
        val sent = SentRequest(request, Clock.System.now(), TimeSource.Monotonic.markNow())
        try {
            val call = proceed(request)
            val isKept = request.attributes.getOrNull(AuditTagKey)?.isStream != true &&
                (call.response.contentLength() ?: 0) <= AUDIT_MAX_BODY_BYTES
            val answered = if (isKept) call.save() else call
            val body = if (isKept) answered.response.bodyAsBytes() else null
            audit.record(sent.exchange(answered, body), sent.annotations(isKept))
            answered
        } catch (error: IOException) {
            audit.record(sent.failure(error))
            throw error
        }
    }
}

private class SentRequest(request: HttpRequestBuilder, private val startedAt: Instant, private val start: TimeMark) {
    private val tag = request.attributes.getOrNull(AuditTagKey)
    private val method = request.method.value
    private val url = request.url.buildString()
    private val content = request.body as? OutgoingContent
    private val body: ByteArray? = (content as? OutgoingContent.ByteArrayContent)?.bytes()
    private val headers: List<Pair<String, String>> = request.headers.build().pairs() +
        listOfNotNull(content?.contentType?.let { HttpHeaders.ContentType to it.toString() })

    fun exchange(call: HttpClientCall, responseBody: ByteArray?) = AuditExchange(
        source = AuditSource.APP,
        startedAt = startedAt,
        durationMillis = start.elapsedNow().inWholeMilliseconds,
        method = method,
        url = url,
        requestHeaders = headers,
        requestBody = body,
        requestBodyLength = content?.contentLength ?: body?.size?.toLong() ?: 0,
        statusCode = call.response.status.value,
        responseHeaders = call.response.headers.pairs(),
        responseBody = responseBody,
        responseBodyLength = responseBody?.size?.toLong() ?: call.response.contentLength() ?: 0,
        httpVersion = call.response.version.let {
            if (it.minor == 0 &&
                it.major > 1
            ) {
                "HTTP/${it.major}"
            } else {
                "HTTP/${it.major}.${it.minor}"
            }
        },
        origin = tag?.origin,
        purpose = tag?.purpose,
        accountName = tag?.accountName,
    )

    /** The type of the exception, not its text: that one can carry the address. */
    fun failure(error: IOException) = AuditExchange(
        source = AuditSource.APP,
        startedAt = startedAt,
        durationMillis = start.elapsedNow().inWholeMilliseconds,
        method = method,
        url = url,
        requestHeaders = headers,
        requestBody = body,
        errorDescription = error::class.simpleName ?: "IOException",
        origin = tag?.origin,
        purpose = tag?.purpose,
        accountName = tag?.accountName,
    )

    fun annotations(isResponseKept: Boolean) = AuditAnnotations(
        requestBodyState = AuditAnnotations.BodyState.UNAVAILABLE.takeIf { body == null && (content?.contentLength ?: 0) > 0 },
        responseBodyState = AuditAnnotations.BodyState.NOT_CAPTURED.takeIf { !isResponseKept },
    )

    private fun Headers.pairs() = toMap().flatMap { (name, values) -> values.map { name to it } }.sortedBy { it.first.lowercase() }
}
