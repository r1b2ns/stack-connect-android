package one.zerosixteen.stackconnect.core.networkaudit

import io.github.r1b2ns.stackcore.NetworkAuditBodyState
import io.github.r1b2ns.stackcore.NetworkAuditCredentialKind
import io.github.r1b2ns.stackcore.NetworkAuditEntry
import io.github.r1b2ns.stackcore.NetworkAuditProvider
import io.github.r1b2ns.stackcore.NetworkAuditSink
import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations.BodyState
import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations.CredentialHint
import kotlin.time.Instant

/** Receives every exchange of the Rust core, raw, on threads of the core: it must return at once. */
class AuditCoreSink(private val recorder: AuditRecorder, private val settings: AuditSettings) : NetworkAuditSink {
    override fun record(entry: NetworkAuditEntry) = recorder.record(entry.toExchange(), entry.toAnnotations())

    override fun captureBodies(): Boolean = settings.capturesBodies.value
}

/** A second reader of what the core sends, raw. Bound in Koin by debug builds only. It must return at once. */
interface CoreExchangeObserver {
    /** Asked for each connection. */
    val isObserving: Boolean

    fun onExchange(exchange: AuditExchange, annotations: AuditAnnotations)
}

/** Hands each exchange to the [observer] and, unless the user's audit is off, to the [audit]. The core takes one sink only. */
class ObservedCoreSink(private val audit: AuditCoreSink?, private val observer: CoreExchangeObserver) : NetworkAuditSink {
    override fun record(entry: NetworkAuditEntry) {
        audit?.record(entry)
        observer.onExchange(entry.toExchange(), entry.toAnnotations())
    }

    /** The audit leaves out by itself the bodies that the user does not want kept. */
    override fun captureBodies(): Boolean = true
}

internal fun NetworkAuditEntry.toExchange() = AuditExchange(
    source = AuditSource.RUST_CORE,
    startedAt = Instant.fromEpochMilliseconds(startedAtMs),
    durationMillis = durationMs.toLong(),
    method = method,
    url = url,
    requestHeaders = requestHeaders.map { it.name to it.value },
    requestBody = requestBody?.encodeToByteArray(),
    requestBodyLength = requestSizeBytes.toLong(),
    statusCode = responseStatus?.toInt(),
    responseHeaders = responseHeaders.map { it.name to it.value },
    responseBody = responseBody?.encodeToByteArray(),
    responseBodyLength = responseSizeBytes.toLong(),
    httpVersion = httpVersion?.uppercase()?.removeSuffix(".0")?.let { if (it == "HTTP/1") "HTTP/1.0" else it },
    errorDescription = error,
    origin = AuditOperationCatalog.title(operation, codeHostName),
    purpose = AuditOperationCatalog.purpose(operation),
)

private val NetworkAuditEntry.codeHostName: String?
    get() = if (AuditOperationCatalog.isCodeHost(
            operation,
        )
    ) {
        AuditUrl.of(url).let { AuditHostCatalog.codeHostName(it.host, it.path) }
    } else {
        null
    }

internal fun NetworkAuditEntry.toAnnotations(): AuditAnnotations {
    val isAppleSignIn = operation.startsWith("apple_id.") || AuditUrl.of(url).host.equals("idmsa.apple.com", ignoreCase = true)
    val isCodeHost = AuditOperationCatalog.isCodeHost(operation)
    val expiry = tokenExpiresAtMs?.let(Instant::fromEpochMilliseconds)
    return AuditAnnotations(
        category = when (provider) {
            NetworkAuditProvider.APPLE_API, NetworkAuditProvider.APPLE_WEB_SESSION -> AuditCategory.APPLE
            NetworkAuditProvider.GOOGLE_PLAY, NetworkAuditProvider.GOOGLE_OAUTH, NetworkAuditProvider.FIREBASE -> AuditCategory.GOOGLE
            NetworkAuditProvider.OTHER -> if (isCodeHost) AuditCategory.CODE else null
        },
        credential = when (credentialKind) {
            NetworkAuditCredentialKind.ASC_JWT -> {
                CredentialHint.Known(AuditCredentialKind.APP_STORE_CONNECT_JWT, expiry)
            }

            NetworkAuditCredentialKind.GOOGLE_ACCESS_TOKEN -> {
                // The core has one kind for every bearer that is not a JWT.
                if (isCodeHost) {
                    CredentialHint.Known(AuditCredentialKind.ACCESS_TOKEN, null)
                } else {
                    CredentialHint.Known(AuditCredentialKind.GOOGLE_ACCESS_TOKEN, expiry)
                }
            }

            NetworkAuditCredentialKind.APPLE_SESSION_COOKIE -> {
                CredentialHint.Known(AuditCredentialKind.APPLE_SESSION_COOKIE, null)
            }

            NetworkAuditCredentialKind.OAUTH_ASSERTION -> {
                CredentialHint.Known(AuditCredentialKind.OAUTH_ASSERTION, null)
            }

            NetworkAuditCredentialKind.UNAUTHENTICATED -> {
                CredentialHint.Unauthenticated
            }
        },
        requestBodyState = requestBodyState.toBodyState(),
        responseBodyState = responseBodyState.toBodyState(),
        operation = operation,
        parentOrigin = parentOperation?.let { AuditOperationCatalog.title(it, codeHostName) },
        attempt = attempt.toInt(),
        coreAccountId = accountId,
        extraSecretFields = if (isAppleSignIn) AuditSecretMasker.appleSignInFields else emptySet(),
    )
}

private fun NetworkAuditBodyState.toBodyState(): BodyState = when (this) {
    NetworkAuditBodyState.CAPTURED -> BodyState.CAPTURED
    NetworkAuditBodyState.EMPTY -> BodyState.EMPTY
    NetworkAuditBodyState.TRUNCATED -> BodyState.TRUNCATED
    NetworkAuditBodyState.BINARY -> BodyState.BINARY
    NetworkAuditBodyState.NOT_CAPTURED -> BodyState.NOT_CAPTURED
    NetworkAuditBodyState.UNAVAILABLE -> BodyState.UNAVAILABLE
}
