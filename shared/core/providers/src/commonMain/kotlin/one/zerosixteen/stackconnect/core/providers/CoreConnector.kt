package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.AccessTokenProvider
import io.github.r1b2ns.stackcore.CredentialStore
import io.github.r1b2ns.stackcore.DebugLogger
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.GooglePubSub
import io.github.r1b2ns.stackcore.NetworkAuditSink
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.SessionStore
import io.github.r1b2ns.stackcore.connect
import io.github.r1b2ns.stackcore.connectFirebase
import io.github.r1b2ns.stackcore.connectFirebaseWithAccessToken
import io.github.r1b2ns.stackcore.connectGooglePubsub
import io.github.r1b2ns.stackcore.connectWithAccessToken
import io.github.r1b2ns.stackcore.connectWithAppleSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.requireOnline
import one.zerosixteen.stackconnect.core.rustcore.coreOutcomeOf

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
}

/** One connection of the core, opened with the first call and kept. */
internal class CoreSession<P : AutoCloseable>(
    private val connectivity: Connectivity,
    private val io: CoroutineDispatcher,
    private val open: () -> P,
) : AutoCloseable {
    private val mutex = Mutex()
    private var opened: P? = null

    private suspend fun provider(): P = opened ?: mutex.withLock { opened ?: withContext(io) { open() }.also { opened = it } }

    /** Reads try even while the system says there is no connection: it can be wrong, and nothing can break. */
    suspend fun <T> read(call: suspend (P) -> T): Outcome<T> = coreOutcomeOf { call(provider()) }

    /** Changes are refused offline before anything is sent. */
    suspend fun <T> write(call: suspend (P) -> T): Outcome<T> = coreOutcomeOf {
        connectivity.requireOnline()
        call(provider())
    }

    override fun close() {
        opened?.close()
        opened = null
    }
}
