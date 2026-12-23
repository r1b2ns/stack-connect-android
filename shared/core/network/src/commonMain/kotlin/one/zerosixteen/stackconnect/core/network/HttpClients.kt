package one.zerosixteen.stackconnect.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.util.AttributeKey
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.resources.UiText
import java.io.IOException

/**
 * Makes every HTTP client of the app, so no request escapes the network audit. What the Rust core covers does not
 * come through here.
 *
 * Redirects are not followed: none of these APIs needs one, and a followed redirect could carry a token to another
 * host.
 */
class HttpClientFactory(
    /** `null` while the audit is turned off. Asked for each request, so a flag takes effect at once. */
    private val audit: () -> AuditRecorder?,
    private val engine: HttpClientEngine? = null,
    private val extension: HttpClientExtension? = null,
) {
    fun create(configure: HttpClientConfig<*>.() -> Unit = {}): HttpClient {
        val settings: HttpClientConfig<*>.() -> Unit = {
            followRedirects = false
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = REQUEST_TIMEOUT
                connectTimeoutMillis = CONNECT_TIMEOUT
                socketTimeoutMillis = REQUEST_TIMEOUT
            }
            install(NetworkAuditPlugin) { recorder = audit }
            extension?.install(this)
            configure()
        }
        return if (engine == null) HttpClient(OkHttp) { settings() } else HttpClient(engine) { settings() }
    }

    /** The same with something more on each client. */
    fun with(extension: HttpClientExtension) = HttpClientFactory(audit, engine, extension)

    private companion object {
        const val REQUEST_TIMEOUT = 60_000L
        const val CONNECT_TIMEOUT = 15_000L
    }
}

/** What a build adds to every client of the app. Bound in Koin by debug builds only. */
fun interface HttpClientExtension {
    fun install(config: HttpClientConfig<*>)
}

/** Why a request is made, for the network audit. Never sent. */
data class AuditTag(
    val origin: UiText,
    val purpose: UiText? = null,
    val accountName: String? = null,
    /** The body is read while it arrives (a live stream) and must not be kept in memory. */
    val isStream: Boolean = false,
)

internal val AuditTagKey = AttributeKey<AuditTag>("StackConnectAuditTag")

/** Every request says who asks for it: without a tag the audit cannot explain it to the user. */
fun HttpRequestBuilder.auditTag(tag: AuditTag) = attributes.put(AuditTagKey, tag)

/** Runs a request; no answer at all becomes [AppError.Network]. Statuses are for the caller to read. */
inline fun <T> httpOutcomeOf(block: () -> T): Outcome<T> = outcomeOf {
    try {
        block()
    } catch (error: IOException) {
        throw AppError.Network(error)
    }
}
