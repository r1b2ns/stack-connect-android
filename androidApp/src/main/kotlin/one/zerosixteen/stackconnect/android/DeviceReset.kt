package one.zerosixteen.stackconnect.android

import android.app.NotificationManager
import android.content.Context
import coil3.SingletonImageLoader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep

/**
 * "Delete All Accounts" outside of the stores: the files made for other apps, such as backups and reports, the pictures
 * of the screens and what the notifications say.
 */
internal class DeviceReset(private val context: Context, private val io: CoroutineDispatcher) : ResetStep {
    override val phase = ResetStep.Phase.LOCAL

    override suspend fun run() = withContext(io) {
        context.getSystemService(NotificationManager::class.java).cancelAll()
        val images = SingletonImageLoader.get(context)
        images.memoryCache?.clear()
        images.diskCache?.clear()
        // Its files are open: the library empties the folder itself.
        val open = images.diskCache?.directory?.toFile()
        context.cacheDir
            .listFiles()
            .orEmpty()
            .filter { it != open }
            .forEach { val _ = it.deleteRecursively() }
    }
}
