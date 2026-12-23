package one.zerosixteen.stackconnect.core.backup

import io.github.r1b2ns.stackcore.ExportFileException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant

class BackupExport(val file: ExportedFile, val summary: BackupExportSummary)

/** Makes the `.scbackup` file. Writing it, and remembering when (`backup.lastExportAt`), is of the screen. */
class BackupExporter(private val snapshots: BackupSnapshotBuilder, private val container: ExportContainer, private val clock: Clock) {
    /** @param password blank for none: any StackConnect then opens the file */
    suspend fun export(
        selection: BackupSelection,
        password: String? = null,
        progress: (BackupExportEvent) -> Unit = {},
    ): Outcome<BackupExport> = outcomeOf {
        if (selection.isEmpty) throw AppError.Validation(detail = "Nothing is selected")
        val key = password.orEmpty()
        val snapshot = snapshots.build(selection, isProtected = key.isNotEmpty(), progress).getOrThrow()
        progress(BackupExportEvent.Started(BackupExportStep.ENCRYPTING))
        val bytes = try {
            container.seal(snapshot.payload.encode(), key)
        } catch (error: ExportFileException) {
            throw AppError.Validation(detail = error::class.simpleName)
        }
        progress(BackupExportEvent.Finished(BackupExportStep.ENCRYPTING))
        BackupExport(ExportedFile(fileName(clock.now()), bytes), snapshot.summary)
    }

    companion object {
        /** The day here, and nothing about whose backup it is. */
        fun fileName(date: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
            "StackConnect-${LocalDate.ofInstant(date.toJavaInstant(), zone)}.scbackup"
    }
}
