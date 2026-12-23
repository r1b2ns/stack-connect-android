package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.AccessTokenProvider
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CredentialStore
import io.github.r1b2ns.stackcore.DebugLogger
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.GooglePubSub
import io.github.r1b2ns.stackcore.NetworkAuditSink
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.SessionStore
import io.github.r1b2ns.stackcore.connect
import io.github.r1b2ns.stackcore.connectCodeHost
import io.github.r1b2ns.stackcore.connectFirebase
import io.github.r1b2ns.stackcore.connectFirebaseWithAccessToken
import io.github.r1b2ns.stackcore.connectGooglePubsub
import io.github.r1b2ns.stackcore.connectWithAccessToken
import io.github.r1b2ns.stackcore.connectWithAppleSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.requireOnline
import one.zerosixteen.stackconnect.core.rustcore.coreOutcomeOf
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException

/**
 * Opens connections of the Rust core. The one seam of the fake data mode: it answers with fakes, and everything
 * above (mapping, permissions, errors) is the code of the real app.
 *
 * These calls block while they read a key: use the `io` dispatcher.
 */
interface CoreConnector {
    fun connect(kind: ServiceKind, accountId: String, credentials: CredentialStore): Provider

    fun connectWithAccessToken(kind: ServiceKind, accountId: String, tokens: AccessTokenProvider): Provider

    fun connectWithAppleSession(appleId: String, teamId: ULong, sessions: SessionStore): Provider

    fun connectFirebase(accountId: String, credentials: CredentialStore): FirebaseProvider

    fun connectFirebaseWithAccessToken(accountId: String, tokens: AccessTokenProvider): FirebaseProvider

    fun connectPubSub(accountId: String, credentials: CredentialStore): GooglePubSub

    /** Throws `StackException.Unsupported` for a host the core cannot connect to yet. */
    fun connectCodeHost(host: CodeHostKind, accountId: String, credentials: CredentialStore): CodeHostProvider
}

/** [audit] is asked for each connection, so a flag counts from the next one. [debugLogger] only in debug builds. */
class RustCoreConnector(private val audit: () -> NetworkAuditSink?, private val debugLogger: DebugLogger? = null) : CoreConnector {
    override fun connect(kind: ServiceKind, accountId: String, credentials: CredentialStore): Provider =
        connect(kind, accountId, credentials, debugLogger, audit())

    override fun connectWithAccessToken(kind: ServiceKind, accountId: String, tokens: AccessTokenProvider): Provider =
        connectWithAccessToken(kind, accountId, tokens, debugLogger, audit())

    override fun connectWithAppleSession(appleId: String, teamId: ULong, sessions: SessionStore): Provider =
        connectWithAppleSession(appleId, teamId, sessions, debugLogger, audit())

    override fun connectFirebase(accountId: String, credentials: CredentialStore): FirebaseProvider =
        connectFirebase(accountId, credentials, debugLogger, audit())

    override fun connectFirebaseWithAccessToken(accountId: String, tokens: AccessTokenProvider): FirebaseProvider =
        connectFirebaseWithAccessToken(accountId, tokens, debugLogger, audit())

    override fun connectPubSub(accountId: String, credentials: CredentialStore): GooglePubSub =
        connectGooglePubsub(accountId, credentials, debugLogger, audit())

    override fun connectCodeHost(host: CodeHostKind, accountId: String, credentials: CredentialStore): CodeHostProvider =
        connectCodeHost(host, accountId, credentials, debugLogger, audit())
}

/**
 * One connection of the core, opened with the first call and kept. Once closed it stays closed: its credentials are gone,
 * so a call that comes later answers that they are missing.
 */
internal class CoreSession<P : AutoCloseable>(
    private val connectivity: Connectivity,
    private val io: CoroutineDispatcher,
    private val open: () -> P,
) : AutoCloseable {
    private val mutex = Mutex()

    @Volatile
    private var opened: P? = null

    @Volatile
    private var isClosed = false

    /** Reads try even while the system says there is no connection: it can be wrong, and nothing can break. */
    suspend fun <T> read(call: suspend (P) -> T): Outcome<T> = coreOutcomeOf { whileOpen(call) }

    /** Changes are refused offline before anything is sent. */
    suspend fun <T> write(call: suspend (P) -> T): Outcome<T> = coreOutcomeOf {
        connectivity.requireOnline()
        whileOpen(call)
    }

    private suspend fun <T> whileOpen(call: suspend (P) -> T): T = try {
        call(provider())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: IllegalStateException) {
        // The core refuses a connection that was closed between two calls.
        throw if (isClosed) AppError.Refused(Reason.MISSING_CREDENTIALS) else error
    }

    private suspend fun provider(): P {
        requireOpen()
        val provider = opened ?: mutex.withLock { opened ?: withContext(io) { open() }.also { opened = it } }
        // It can be closed while it opens.
        if (isClosed) close()
        requireOpen()
        return provider
    }

    private fun requireOpen() {
        if (isClosed) throw AppError.Refused(Reason.MISSING_CREDENTIALS)
    }

    /** A call that is on its way still gets its answer. */
    override fun close() {
        isClosed = true
        opened?.close()
        opened = null
    }
}
