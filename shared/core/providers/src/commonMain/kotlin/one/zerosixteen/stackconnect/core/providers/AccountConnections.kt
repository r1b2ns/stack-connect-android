package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.ServiceKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.coreAccountId
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyFormat
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionWatch
import one.zerosixteen.stackconnect.core.providers.appstore.CoreAppStoreConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnectionFactory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCoreOrNull
import one.zerosixteen.stackconnect.core.providers.firebase.CoreFirebaseConnection
import one.zerosixteen.stackconnect.core.providers.firebase.CorePubSubConnection
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.firebase.PubSubConnection
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginTokens
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountKey
import one.zerosixteen.stackconnect.core.providers.googleplay.CorePlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.rustcore.ConnectionCredentials
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/** Connections from credentials that are not saved yet: adding an account, checking an import. Close them after use. */
interface ConnectionFactory : CodeHostConnectionFactory {
    fun appStore(credentials: AppleCredentials): AppStoreConnection

    fun play(credentials: GooglePlayCredentials): PlayConnection

    fun firebase(credentials: FirebaseCredentials): FirebaseConnection

    /** Throws [AppError.Unauthorized] for a Google login: Pub/Sub needs a service account. */
    fun pubSub(serviceAccountJson: String): PubSubConnection
}

/**
 * The connections of the saved accounts, by the id of the account. They are shared and stay open: do not close them.
 *
 * Without usable credentials they answer `Refused(MISSING_CREDENTIALS)`, or `Storage` while the device is locked, which
 * is worth another try later.
 */
interface AccountConnections {
    suspend fun appStore(accountId: String): Outcome<AppStoreConnection>

    suspend fun play(accountId: String): Outcome<PlayConnection>

    suspend fun firebase(accountId: String): Outcome<FirebaseConnection>
}

/** What the connections of the core share. */
class CoreConnectionDependencies(
    val connector: CoreConnector,
    val connectivity: Connectivity,
    val sessions: AppleSessionStore,
    val sessionStatus: AppleSessionStatus,
    val googleTokens: GoogleAccessTokens,
    val io: CoroutineDispatcher,
)

class CoreConnectionFactory(private val core: CoreConnectionDependencies) : ConnectionFactory {
    override fun appStore(credentials: AppleCredentials): AppStoreConnection {
        val id = credentials.coreAccountId
        val session = credentials.webSession
        val connection = CoreSession(core.connectivity, core.io) {
            if (session == null) {
                core.connector.connect(ServiceKind.APP_STORE_CONNECT, id, credentials.toCore())
            } else {
                core.connector.connectWithAppleSession(session.appleId, session.teamId.toULong(), core.sessions)
            }
        }
        return CoreAppStoreConnection(connection, session?.let { AppleSessionWatch(it.appleId, core.sessionStatus) })
    }

    override fun play(credentials: GooglePlayCredentials): PlayConnection {
        val login = credentials.googleLoginId?.let { GoogleLoginTokens(it, core.googleTokens) }
        val connection = CoreSession(core.connectivity, core.io) {
            if (login == null) {
                val key = serviceAccount(credentials.serviceAccountJson)
                core.connector.connect(ServiceKind.GOOGLE_PLAY, key.clientEmail, key.credentials)
            } else {
                core.connector.connectWithAccessToken(ServiceKind.GOOGLE_PLAY, login.loginId, login)
            }
        }
        return CorePlayConnection(connection, login)
    }

    override fun firebase(credentials: FirebaseCredentials): FirebaseConnection {
        val login = credentials.googleLoginId?.let { GoogleLoginTokens(it, core.googleTokens) }
        val connection = CoreSession(core.connectivity, core.io) {
            if (login == null) {
                val key = serviceAccount(credentials.serviceAccountJson)
                core.connector.connectFirebase(key.clientEmail, key.credentials)
            } else {
                core.connector.connectFirebaseWithAccessToken(login.loginId, login)
            }
        }
        return CoreFirebaseConnection(connection, login)
    }

    override fun pubSub(serviceAccountJson: String): PubSubConnection = CorePubSubConnection(
        CoreSession(core.connectivity, core.io) {
            val key = serviceAccount(serviceAccountJson)
            core.connector.connectPubSub(key.clientEmail, key.credentials)
        },
    )

    override fun codeHost(credentials: CodeHostCredentials, accountId: String?): CodeHostConnection = CoreCodeHostConnection(
        credentials.host,
        CoreSession(core.connectivity, core.io) {
            // An account from a newer version of the app.
            val host = credentials.host.toCoreOrNull() ?: throw AppError.Refused(Reason.HOST_NOT_AVAILABLE)
            core.connector.connectCodeHost(host, accountId ?: credentials.host.raw, credentials.toCore())
        },
        isSelfManaged = credentials.instanceUrl.let { it != null && it != CodeHostInput.GITLAB },
    )

    private fun CodeHostCredentials.toCore() = ConnectionCredentials(
        buildMap {
            put("token", token)
            instanceUrl?.let { put(if (host == CodeHostKind.GITLAB) "instanceUrl" else "baseUrl", it) }
            organization?.let { put("organization", it) }
        },
    )

    /** An individual key has no issuer: the core then signs in as the person. */
    private fun AppleCredentials.toCore() = ConnectionCredentials(
        buildMap {
            if (issuerId.isNotBlank()) put("issuerId", issuerId)
            put("keyId", privateKeyId)
            put("privateKeyP8", AppStoreKeyFormat.normalizedPrivateKey(privateKey))
        },
    )

    /** Saved keys were checked when they were added; here only what the core needs. */
    private fun serviceAccount(json: String): ServiceAccountKey {
        val file = ServiceAccountFile.parse(json)
        val email = file?.clientEmail
        val key = file?.privateKey
        if (email == null || key == null) throw AppError.Unauthorized("The service account key cannot be read", isUnusable = true)
        return ServiceAccountKey(email, file.privateKeyId, key, file.projectId)
    }
}

class StoredAccountConnections(private val secrets: SecretStore, private val factory: ConnectionFactory) : AccountConnections {
    private val mutex = Mutex()
    private val open = mutableMapOf<String, Entry>()

    override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> =
        connection(accountId, secrets.readObject<AppleCredentials>(SecretKeys.credentials(accountId)), factory::appStore)

    override suspend fun play(accountId: String): Outcome<PlayConnection> =
        connection(accountId, secrets.readObject<GooglePlayCredentials>(SecretKeys.credentials(accountId)), factory::play)

    override suspend fun firebase(accountId: String): Outcome<FirebaseConnection> =
        connection(accountId, secrets.readObject<FirebaseCredentials>(SecretKeys.credentials(accountId)), factory::firebase)

    /** Changed credentials open another connection. The old one is left to calls that still use it. */
    private suspend inline fun <C : Any, reified T : AutoCloseable> connection(
        accountId: String,
        read: SecretRead<C>,
        crossinline connect: (C) -> T,
    ): Outcome<T> = outcomeOf {
        val credentials = read.orThrow()
        mutex.withLock {
            val known = open[accountId]?.takeIf { it.credentials == credentials }?.connection as? T
            known ?: connect(credentials).also { open[accountId] = Entry(credentials, it) }
        }
    }

    private class Entry(val credentials: Any, val connection: AutoCloseable)
}

/** Locked is worth another try later; missing and damaged credentials have to be given again. */
internal fun <C : Any> SecretRead<C>.orThrow(): C = when (this) {
    is SecretRead.Found -> value

    is SecretRead.Missing -> throw AppError.Refused(Reason.MISSING_CREDENTIALS)

    is SecretRead.Unreadable -> throw when (reason) {
        SecretRead.Reason.LOCKED -> AppError.Storage(cause)
        SecretRead.Reason.LOST -> AppError.Refused(Reason.MISSING_CREDENTIALS)
    }
}
