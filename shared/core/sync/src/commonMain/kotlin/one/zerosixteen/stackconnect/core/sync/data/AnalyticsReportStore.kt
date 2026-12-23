package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.time.Instant

/** One of the reports of Apple, of one app. @param name as Apple writes it. */
data class AnalyticsReportKey(val appId: String, val category: String, val name: String)

enum class ReportGranularity { DAILY, WEEKLY, MONTHLY }

/** A report that is on the device. */
data class SavedReport(val file: File, val granularity: ReportGranularity, val savedAt: Instant, val size: Long) {
    val id: String get() = file.path
    val name: String get() = file.nameWithoutExtension
}

/**
 * The analytics reports that were downloaded, as CSV files. They stay until the user deletes them.
 *
 * `<folder>/<app>/<category>/<report>/<DAILY, WEEKLY or MONTHLY>/<name>.csv`, as on iOS.
 */
class AnalyticsReportStore(private val directory: () -> File, private val dispatcher: CoroutineDispatcher) {
    /** The newest first. */
    suspend fun reports(key: AnalyticsReportKey, granularity: ReportGranularity): List<SavedReport> = withContext(dispatcher) {
        folder(key, granularity)
            .listFiles { file -> file.isFile && file.extension == EXTENSION }
            .orEmpty()
            .map { SavedReport(it, granularity, Instant.fromEpochMilliseconds(it.lastModified()), it.length()) }
            .sortedByDescending { it.savedAt }
    }

    suspend fun find(key: AnalyticsReportKey, granularity: ReportGranularity, name: String): File? = withContext(dispatcher) {
        file(key, granularity, name).takeIf { it.isFile }
    }

    /** The file only gets its name once all of it is there. */
    suspend fun save(key: AnalyticsReportKey, granularity: ReportGranularity, name: String, write: suspend (Appendable) -> Unit): File =
        withContext(dispatcher) {
            val folder = folder(key, granularity)
            val target = file(key, granularity, name)
            val part = File(folder, "${UUID.randomUUID()}.part")
            try {
                val _ = folder.mkdirs()
                part.bufferedWriter().use { write(it) }
                if (!part.renameTo(target)) throw AppError.Storage()
                target
            } catch (error: IOException) {
                throw AppError.Storage(error)
            } finally {
                val _ = part.delete()
            }
        }

    /** Returns how many could not be deleted. */
    suspend fun delete(reports: Collection<SavedReport>): Int = withContext(dispatcher) {
        reports.count { !it.file.delete() && it.file.exists() }
    }

    suspend fun clear() = withContext(dispatcher) {
        val _ = directory().deleteRecursively()
    }

    private fun file(key: AnalyticsReportKey, granularity: ReportGranularity, name: String) =
        File(folder(key, granularity), "${safeName(name)}.$EXTENSION")

    private fun folder(key: AnalyticsReportKey, granularity: ReportGranularity) =
        listOf(
            key.appId,
            key.category,
            key.name,
        ).fold(directory()) { folder, name -> File(folder, safeName(name)) }.resolve(granularity.name)

    companion object {
        private const val EXTENSION = "csv"
        private val unsafe = Regex("[^\\p{L}\\p{N}._ -]")

        /** What any system takes as the name of a file. */
        fun safeName(name: String): String = name
            .replace(unsafe, "-")
            .trim()
            .trimStart('.')
            .ifEmpty { "report" }
    }
}
