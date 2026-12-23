package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.core.common.StackLog
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import kotlin.time.Instant

interface AuditStore {
    /** Grows with every change, so a list knows when to read again. */
    val revision: StateFlow<Long>

    suspend fun append(event: AuditEvent)

    /** Newest first. */
    suspend fun summaries(since: Instant): List<AuditEventSummary>

    suspend fun event(summary: AuditEventSummary): AuditEvent?

    suspend fun count(before: Instant): Int

    /** Returns how many events it deleted. */
    suspend fun purge(before: Instant): Int

    suspend fun deleteAll()

    suspend fun stats(): AuditStorageStats
}

/**
 * One folder per UTC day with `index.jsonl` (a summary per line) and one file per event, the layout of iOS. The
 * folder must be outside of the device's backups. A log that cannot be written is never a reason to fail a request.
 */
class FileAuditStore(private val directory: () -> File, private val dispatcher: CoroutineDispatcher) : AuditStore {
    private val mutex = Mutex()
    private val changes = MutableStateFlow(0L)

    override val revision: StateFlow<Long> = changes.asStateFlow()

    override suspend fun append(event: AuditEvent) = access(Unit) {
        val day = dayDirectory(event.date).apply { mkdirs() }
        eventFile(day, event.id).writeText(json.encodeToString(AuditEvent.serializer(), event))
        day.resolve(INDEX).appendText(line(event.summary))
        changes.update { it + 1 }
    }

    override suspend fun summaries(since: Instant): List<AuditEventSummary> = access(emptyList()) {
        allSummaries().filter { it.date >= since }.sortedByDescending { it.date }
    }

    override suspend fun event(summary: AuditEventSummary): AuditEvent? = access(null) {
        val file = eventFile(dayDirectory(summary.date), summary.id)
        if (file.isFile) decode(AuditEvent.serializer(), file.readText()) else null
    }

    override suspend fun count(before: Instant): Int = access(0) { allSummaries().count { it.date < before } }

    override suspend fun stats(): AuditStorageStats = access(AuditStorageStats()) {
        val summaries = allSummaries()
        val bytes = directory().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        AuditStorageStats(summaries.size, bytes, summaries.minOfOrNull { it.date })
    }

    override suspend fun purge(before: Instant): Int = access(0) {
        val removed = days().sumOf { (day, date) ->
            val summaries = readIndex(day)
            val end = Instant.fromEpochSeconds(date.plusDays(1).atStartOfDay().toEpochSecond(ZoneOffset.UTC))
            val expired = summaries.filter { it.date < before }
            when {
                end <= before -> {
                    day.deleteRecursively()
                }

                expired.isNotEmpty() -> {
                    expired.forEach { eventFile(day, it.id).delete() }
                    replace(day.resolve(INDEX), (summaries - expired.toSet()).joinToString("", transform = ::line))
                }
            }
            expired.size
        }
        if (removed > 0) changes.update { it + 1 }
        removed
    }

    override suspend fun deleteAll() = access(Unit) {
        directory().deleteRecursively()
        changes.update { it + 1 }
    }

    private suspend fun <T> access(fallback: T, block: () -> T): T = withContext(dispatcher) {
        mutex.withLock {
            try {
                block()
            } catch (error: IOException) {
                log.w(error) { "The audit log could not be accessed" }
                fallback
            }
        }
    }

    private fun days(): List<Pair<File, LocalDate>> = directory().listFiles().orEmpty().mapNotNull { folder ->
        try {
            folder to LocalDate.parse(folder.name)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun allSummaries(): List<AuditEventSummary> = days().flatMap { (day, _) -> readIndex(day) }

    private fun readIndex(day: File): List<AuditEventSummary> {
        val index = day.resolve(INDEX)
        if (!index.isFile) return emptyList()
        return index.readLines().filter { it.isNotBlank() }.mapNotNull { decode(AuditEventSummary.serializer(), it) }
    }

    private fun dayDirectory(date: Instant): File {
        val day = java.time.Instant
            .ofEpochSecond(date.epochSeconds)
            .atOffset(ZoneOffset.UTC)
            .toLocalDate()
        return directory().resolve(day.toString())
    }

    private fun eventFile(day: File, id: String) = day.resolve("$id.json")

    private fun line(summary: AuditEventSummary) = json.encodeToString(AuditEventSummary.serializer(), summary) + "\n"

    private fun replace(file: File, text: String) {
        val temporary = File(file.path + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(file)) throw IOException("The index could not be replaced")
    }

    /** A damaged line or file is skipped: the rest of the log stays readable. */
    private fun <T> decode(serializer: KSerializer<T>, text: String): T? = try {
        json.decodeFromString(serializer, text)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private companion object {
        const val INDEX = "index.jsonl"
        val json = Json { ignoreUnknownKeys = true }
        val log = StackLog.tag("NetworkAudit")
    }
}
