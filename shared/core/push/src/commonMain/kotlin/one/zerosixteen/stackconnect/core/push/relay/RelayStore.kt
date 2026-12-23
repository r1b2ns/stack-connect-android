package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.secrets.writeObject

/** What this device remembers of the push service. */
class RelayStore(private val secrets: SecretStore, private val preferences: PreferenceStore) {
    /** `null` when the device never registered. Throws [RelayError.NotRegistered] while the identity cannot be read. */
    suspend fun identity(): RelayIdentity? = when (val read = secrets.readObject<RelayIdentity>(SecretKeys.PUSH_RELAY_IDENTITY)) {
        is SecretRead.Found -> read.value

        SecretRead.Missing -> null

        is SecretRead.Unreadable -> when (read.reason) {
            // Registering now would leave a second device behind.
            SecretRead.Reason.LOCKED -> throw RelayError.NotRegistered()

            SecretRead.Reason.LOST -> null
        }
    }

    val isRegistered: Flow<Boolean> = secrets
        .versions(SecretKeys.PUSH_RELAY_IDENTITY)
        .map { SecretKeys.PUSH_RELAY_IDENTITY in it }
        .distinctUntilChanged()

    suspend fun save(identity: RelayIdentity) = secrets.writeObject(SecretKeys.PUSH_RELAY_IDENTITY, identity)

    /** The FCM token the push service has. */
    suspend fun lastToken(): String? = (secrets.read(SecretKeys.PUSH_RELAY_LAST_TOKEN) as? SecretRead.Found)?.value

    suspend fun saveLastToken(token: String?) = if (token == null) {
        secrets.delete(SecretKeys.PUSH_RELAY_LAST_TOKEN)
    } else {
        secrets.write(SecretKeys.PUSH_RELAY_LAST_TOKEN, token)
    }

    suspend fun clear() {
        secrets.delete(SecretKeys.PUSH_RELAY_IDENTITY)
        secrets.delete(SecretKeys.PUSH_RELAY_LAST_TOKEN)
    }

    /** The hooks of this device are under an owner that is gone. Kept until all of them were made again. */
    suspend fun areHooksLost(): Boolean = preferences.get(PreferenceKeys.pushHooksLost)

    suspend fun setHooksLost(areLost: Boolean) = preferences.set(PreferenceKeys.pushHooksLost, areLost)
}
