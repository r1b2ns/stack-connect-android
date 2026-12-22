package one.zerosixteen.stackconnect.core.secrets

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Forgets everything with the process: the fake data mode, and desktop until it has a real store. */
class InMemorySecretStore : SecretStore {
    private val mutex = Mutex()
    private val values = mutableMapOf<String, String>()

    override suspend fun read(key: String): SecretRead<String> = mutex.withLock {
        values[key]?.let { SecretRead.Found(it) } ?: SecretRead.Missing
    }

    override suspend fun write(key: String, value: String, protection: SecretProtection) = mutex.withLock { values[key] = value }

    override suspend fun delete(key: String) {
        mutex.withLock { values.remove(key) }
    }

    override suspend fun keys(prefix: String): Set<String> = mutex.withLock {
        values.keys.filterTo(mutableSetOf()) { it.startsWith(prefix) }
    }

    override suspend fun clear(keep: (String) -> Boolean) {
        mutex.withLock { values.keys.retainAll(keep) }
    }
}
