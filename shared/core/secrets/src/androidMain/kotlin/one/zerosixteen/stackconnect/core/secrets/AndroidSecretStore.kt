package one.zerosixteen.stackconnect.core.secrets

import android.app.KeyguardManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toOkioPath
import kotlin.coroutines.CoroutineContext

/** The production [SecretStore]. Create one per process. */
fun createAndroidSecretStore(
    context: Context,
    scope: CoroutineScope,
    ioContext: CoroutineContext,
    fileName: String = "secrets.preferences_pb",
): SecretStore {
    // No corruption handler: a damaged file must surface as "cannot be read", not as "no accounts".
    val file: DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(scope = scope) {
        context.noBackupFilesDir.resolve(fileName).toOkioPath()
    }
    val keyguard = context.getSystemService(KeyguardManager::class.java)
    val ciphers = SecretProtection.entries.associateWith { AndroidKeystoreCipher(it, isDeviceLocked = keyguard::isDeviceLocked) }
    return EncryptedSecretStore(file, ioContext) { ciphers.getValue(it) }
}
