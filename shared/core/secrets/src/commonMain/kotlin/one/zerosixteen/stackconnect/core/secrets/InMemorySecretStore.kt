package one.zerosixteen.stackconnect.core.secrets

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Forgets everything with the process: the fake data mode, and desktop until it has a real store. */
class InMemorySecretStore : SecretStore {
    private val values = MutableStateFlow<Map<String, String>>(emptyMap())

    override suspend fun read(key: String): SecretRead<String> = values.value[key]?.let { SecretRead.Found(it) } ?: SecretRead.Missing

    override suspend fun write(key: String, value: String, protection: SecretProtection) = values.update { it + (key to value) }

    override suspend fun delete(key: String) = values.update { it - key }

    override suspend fun keys(prefix: String): Set<String> = values.value.keys.filterTo(mutableSetOf()) { it.startsWith(prefix) }

    override fun versions(prefix: String): Flow<Map<String, Int>> = values
        .map { all -> all.filterKeys { it.startsWith(prefix) }.mapValues { it.value.hashCode() } }
        .distinctUntilChanged()

    override suspend fun clear(keep: (String) -> Boolean) = values.update { all -> all.filterKeys(keep) }
}
