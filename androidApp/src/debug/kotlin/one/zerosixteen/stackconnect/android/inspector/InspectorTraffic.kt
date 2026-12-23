package one.zerosixteen.stackconnect.android.inspector

import io.github.r1b2ns.stackaudit.Header
import io.github.r1b2ns.stackaudit.HttpExchange
import io.github.r1b2ns.stackaudit.HttpRecorder
import io.github.r1b2ns.stackaudit.StackAudit
import io.github.r1b2ns.stackaudit.ktor.StackAuditKtor
import io.ktor.client.HttpClientConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.network.HttpClientExtension
import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations
import one.zerosixteen.stackconnect.core.networkaudit.AuditExchange
import one.zerosixteen.stackconnect.core.networkaudit.CoreExchangeObserver

/** Hands requests to StackAudit without their secrets. Returns at once: the cleaning is done in the background. */
class CleanRecorder(
    private val cleaner: InspectorCleaner,
    private val scope: CoroutineScope,
    private val target: HttpRecorder = StackAudit,
) : HttpRecorder {
    override val isCapturing: Boolean get() = target.isCapturing
    override val maxBodySize: Long get() = target.maxBodySize

    override fun record(exchange: HttpExchange) = record(exchange, emptySet())

    fun record(exchange: HttpExchange, secretFields: Set<String>) {
        if (!isCapturing) return
        scope.launch { cleaner.clean(exchange, maxBodySize, secretFields)?.let(target::record) }
    }
}

/** Every Ktor client of the app. The network audit of the user is a plugin of its own beside this one. */
class InspectorKtorExtension(private val clean: CleanRecorder, private val sourceName: String) : HttpClientExtension {
    override fun install(config: HttpClientConfig<*>) = config.install(StackAuditKtor) {
        source = sourceName
        recorder = clean
    }
}

/** What the Rust core sends with its own HTTP stack. */
class InspectorCoreObserver(private val recorder: CleanRecorder) : CoreExchangeObserver {
    override val isObserving: Boolean get() = StackAudit.isStarted

    override fun onExchange(exchange: AuditExchange, annotations: AuditAnnotations) =
        recorder.record(exchange.toHttpExchange(), annotations.extraSecretFields)
}

internal fun AuditExchange.toHttpExchange() = HttpExchange(
    source = "core",
    method = method,
    url = url,
    requestHeaders = requestHeaders.map { (name, value) -> Header(name, value) },
    requestBody = requestBody,
    requestContentType = requestHeaders.contentType(),
    status = statusCode,
    responseHeaders = responseHeaders.map { (name, value) -> Header(name, value) },
    responseBody = responseBody,
    responseContentType = responseHeaders.contentType(),
    startedAt = startedAt.toEpochMilliseconds(),
    durationMs = durationMillis ?: 0,
    error = errorDescription,
    protocol = httpVersion,
    requestBodySize = requestBodyLength,
    responseBodySize = responseBodyLength,
)

private fun List<Pair<String, String>>.contentType(): String? = firstOrNull { it.first.equals("Content-Type", ignoreCase = true) }?.second
