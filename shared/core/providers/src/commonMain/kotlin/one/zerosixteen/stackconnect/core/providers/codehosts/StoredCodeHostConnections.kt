package one.zerosixteen.stackconnect.core.providers.codehosts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.providers.orThrow
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/**
 * One open connection for each account. It is closed as soon as its credentials change or go away, by a new token, by
 * deleting the account or by erasing the app: a connection in memory would still work after that.
 */
class StoredCodeHostConnections(
    private val secrets: SecretStore,
    private val factory: CodeHostConnectionFactory,
    scope: CoroutineScope,
) : CodeHostConnections {
    private val mutex = Mutex()
    private val open = mutableMapOf<String, Entry>()

    init {
        scope.launch { secrets.versions(SecretKeys.credentials("")).collect { closeChanged() } }
    }

    override suspend fun codeHost(accountId: String): Outcome<CodeHostConnection> = outcomeOf {
        mutex.withLock {
            val credentials = read(accountId).orThrow()
            val known = open[accountId]
            if (known != null && known.credentials == credentials) return@withLock known.connection
            known?.connection?.close()
            factory.codeHost(credentials, accountId).also { open[accountId] = Entry(credentials, it) }
        }
    }

    /** While the device is locked nothing can be compared, and nothing was changed either. */
    private suspend fun closeChanged() = mutex.withLock {
        val changed = open.filter { (accountId, entry) ->
            when (val read = read(accountId)) {
                is SecretRead.Found -> read.value != entry.credentials
                is SecretRead.Missing -> true
                is SecretRead.Unreadable -> read.reason == SecretRead.Reason.LOST
            }
        }
        for ((accountId, entry) in changed) {
            entry.connection.close()
            open -= accountId
        }
    }

    private suspend fun read(accountId: String): SecretRead<CodeHostCredentials> = secrets.readObject(SecretKeys.credentials(accountId))

    private class Entry(val credentials: CodeHostCredentials, val connection: CodeHostConnection)
}
