package one.zerosixteen.stackconnect.feature.accounts.platform

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/** Reads through the permission that the picker gave. */
internal class DocumentFile(private val context: Context, private val uri: Uri) : ChosenFile {
    override suspend fun name(): String = reading {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { row ->
            if (row.moveToFirst()) row.getString(0) else null
        }
    }.orEmpty()

    override suspend fun read(limit: Int): ByteArray? = reading {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val content = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            var count = stream.read(buffer)
            while (count >= 0 && content.size() <= limit) {
                content.write(buffer, 0, count)
                count = stream.read(buffer)
            }
            content.toByteArray().takeIf { it.size <= limit }
        }
    }

    /** `null` when the file is gone or cannot be read. Its name stays out of the log. */
    private suspend fun <T> reading(block: () -> T?): T? = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (error: IOException) {
            failed(error)
        } catch (error: SecurityException) {
            failed(error)
        } catch (error: IllegalArgumentException) {
            failed(error)
        }
    }

    private fun failed(error: Exception): Nothing? {
        StackLog.tag("Accounts").w { "The chosen file could not be read: ${error::class.simpleName}" }
        return null
    }

    private companion object {
        const val BUFFER_BYTES = 16 * 1024
    }
}

/**
 * The exported files that other apps read. Android does not say when they have finished, so each file stays for an hour
 * and is deleted with the next one, or when the app starts.
 */
class SharedExports internal constructor(private val context: Context, private val clock: Clock, private val io: CoroutineDispatcher) {
    private val folder get() = context.cacheDir.resolve("exports")

    internal suspend fun put(file: OutgoingFile): Uri? = withContext(io) {
        deleteOldFiles()
        try {
            val target = folder.apply { mkdirs() }.resolve(file.name)
            target.writeBytes(file.bytes)
            FileProvider.getUriForFile(context, context.packageName + AUTHORITY, target)
        } catch (error: IOException) {
            StackLog.tag("Accounts").w { "The file could not be shared: ${error::class.simpleName}" }
            null
        }
    }

    suspend fun deleteOld() = withContext(io) { deleteOldFiles() }

    private fun deleteOldFiles() {
        val oldest = (clock.now() - 1.hours).toEpochMilliseconds()
        folder
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < oldest }
            .forEach(File::delete)
    }

    private companion object {
        /** As in the manifest. */
        const val AUTHORITY = ".accounts.exports"
    }
}

/** A class of its own: the manifest can hold each provider only once, and another feature may share files too. */
internal class ExportsProvider : FileProvider()
