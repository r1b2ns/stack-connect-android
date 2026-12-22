package one.zerosixteen.stackconnect.core.testing

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.secrets.InMemorySecretStore
import one.zerosixteen.stackconnect.core.secrets.SecretProtection
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore

/** An in-memory store that can also behave as a locked or damaged one. */
class FakeSecretStore(private val memory: InMemorySecretStore = InMemorySecretStore()) : SecretStore by memory {
    /** While set, every read of a stored value answers this and every write fails. */
    var unreadable: SecretRead.Reason? = null

    override suspend fun read(key: String): SecretRead<String> {
        val read = memory.read(key)
        val reason = unreadable ?: return read
        return if (read is SecretRead.Found) SecretRead.Unreadable(reason) else read
    }

    override suspend fun write(key: String, value: String, protection: SecretProtection) {
        if (unreadable != null) throw AppError.Storage()
        memory.write(key, value, protection)
    }
}
