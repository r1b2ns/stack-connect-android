package one.zerosixteen.stackconnect.core.push.relay

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.requireOnline
import one.zerosixteen.stackconnect.core.network.AuditTag
import one.zerosixteen.stackconnect.core.network.auditTag
import one.zerosixteen.stackconnect.core.network.httpOutcomeOf
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.push_notifications

/** One call. `toString` hides the headers and the body. */
class RelayRequest(val method: String, val path: String, val headers: Map<String, String>, val body: ByteArray?) {
    override fun toString(): String = "$method ${logPath(path)}"
}

class RelayResponse(val status: Int, val body: String) {
    override fun toString(): String = "RelayResponse($status)"
}

/** Carries the calls to the push service. The demo answers them itself. Throws an `AppError` when there is no answer. */
fun interface RelayTransport {
    suspend fun send(request: RelayRequest): RelayResponse
}

class KtorRelayTransport(
    private val client: HttpClient,
    private val baseUrl: String,
    private val connectivity: Connectivity,
) : RelayTransport {
    override suspend fun send(request: RelayRequest): RelayResponse {
        connectivity.requireOnline()
        return httpOutcomeOf {
            val response = client.request(baseUrl.trimEnd('/') + request.path) {
                method = HttpMethod.parse(request.method)
                timeout { requestTimeoutMillis = TIMEOUT }
                auditTag(AuditTag(UiText.of(Res.string.push_notifications)))
                accept(ContentType.Application.Json)
                request.headers.forEach { (name, value) -> header(name, value) }
                // The bytes are what the signature covers: they go as they are.
                request.body?.let { setBody(ByteArrayContent(it, ContentType.Application.Json)) }
            }
            RelayResponse(response.status.value, response.bodyAsText())
        }.getOrThrow()
    }

    private companion object {
        const val TIMEOUT = 20_000L
    }
}

/** `/v1/hooks/{id}` as `/v1/hooks`: no id in the log. */
internal fun logPath(path: String): String = path
    .split('/')
    .filter { it.isNotEmpty() }
    .take(2)
    .joinToString("") { "/$it" }
