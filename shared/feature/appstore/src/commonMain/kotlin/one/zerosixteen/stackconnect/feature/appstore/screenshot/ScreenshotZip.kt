package one.zerosixteen.stackconnect.feature.appstore.screenshot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.feature.appstore.common.RemoteFiles
import one.zerosixteen.stackconnect.feature.appstore.common.shareFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One file of the zip. */
internal class ZipItem(val path: String, val url: String?)

/** A folder per size, with the screenshots numbered as the store shows them. */
internal fun zipItems(sets: List<ScreenshotSetModel>, sizeName: (String?) -> String): List<ZipItem> = sets.flatMap { set ->
    val folder = safeName(sizeName(set.displayType))
    set.screenshots.mapIndexed { index, shot ->
        ZipItem("$folder/${index + 1}-${safeName(shot.fileName ?: "screenshot.png")}", shot.imageUrl)
    }
}

/** What a server calls a file must not choose where it is unpacked. */
private fun safeName(name: String): String =
    name
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "-")
        .trim()
        .trimStart('.')
        .ifEmpty { "file" }

/** Builds the zip on disk: the images of a version can be more than the memory of a phone. */
internal class ScreenshotZip(private val files: RemoteFiles, private val folder: File = shareFolder()) {
    /** @param onProgress how many files are in the zip. */
    suspend fun create(name: String, items: List<ZipItem>, onProgress: (Int) -> Unit): Outcome<File> = outcomeOf {
        withContext(Dispatchers.IO) {
            // Earlier ones: nobody shares two at a time.
            folder.listFiles().orEmpty().forEach { val _ = it.delete() }
            val target = File(folder.apply { mkdirs() }, "${safeName(name)}.zip")
            val part = File(folder, "${target.name}.part")
            try {
                ZipOutputStream(part.outputStream().buffered()).use { zip ->
                    items.forEachIndexed { index, item ->
                        val content = item.url?.let { files.read(it).getOrThrow() } ?: throw AppError.NotFound()
                        zip.putNextEntry(ZipEntry(item.path))
                        zip.write(content)
                        zip.closeEntry()
                        onProgress(index + 1)
                    }
                }
                if (!part.renameTo(target)) throw AppError.Storage()
                target
            } catch (error: IOException) {
                throw AppError.Storage(error)
            } finally {
                val _ = part.delete()
            }
        }
    }
}
