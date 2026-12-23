package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import java.io.File
import java.io.IOException
import java.util.UUID

/** The photos picked as project icons (`StackProjectIcon.Photo`), in the app's private folder. */
class ProjectPhotoStore(private val directory: () -> File, private val dispatcher: CoroutineDispatcher) {
    /** Each photo is a new file: the old one goes only after the project was saved with the new name. */
    suspend fun save(bytes: ByteArray): Outcome<String> = outcomeOf {
        withContext(dispatcher) {
            val name = "${UUID.randomUUID()}.jpg"
            val target = File(directory().apply { mkdirs() }, name)
            try {
                target.writeBytes(bytes)
            } catch (error: IOException) {
                target.delete()
                throw AppError.Storage(error)
            }
            name
        }
    }

    /** `null` when the file is gone. */
    fun file(name: String): File? = File(directory(), name).takeIf { isValid(name) && it.isFile }

    suspend fun read(name: String): ByteArray? = withContext(dispatcher) {
        try {
            file(name)?.readBytes()?.takeIf { it.isNotEmpty() }
        } catch (_: IOException) {
            null
        }
    }

    suspend fun delete(name: String) = withContext(dispatcher) {
        val _ = file(name)?.delete()
    }

    suspend fun deleteAll() = withContext(dispatcher) {
        val _ = directory().deleteRecursively()
    }

    // The name comes from stored JSON: it must stay inside the folder.
    private fun isValid(name: String) = name.isNotEmpty() && name.none { it == '/' || it == '\\' } && ".." !in name
}
