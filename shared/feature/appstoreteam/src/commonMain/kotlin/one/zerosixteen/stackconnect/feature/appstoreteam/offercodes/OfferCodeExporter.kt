package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.appstoreui.shareFolder
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.feature.appstoreteam.common.newExportFolder
import java.io.File
import java.io.IOException
import kotlin.time.Clock

/** Writes the codes of a batch as a CSV file: one code a line, with the page that redeems it. */
class OfferCodeExporter(private val clock: Clock, private val root: File = shareFolder()) {
    internal suspend fun create(batchId: String, rows: List<Pair<String, String>>): Outcome<File> = outcomeOf {
        withContext(Dispatchers.IO) {
            val folder = newExportFolder(root, clock.now())
            try {
                File(folder, "offer-codes-${safeName(batchId)}.csv").apply { writeText(csv(rows)) }
            } catch (error: IOException) {
                val _ = folder.deleteRecursively()
                throw AppError.Storage(error)
            }
        }
    }

    private companion object {
        fun safeName(id: String): String = id.filter { it.isLetterOrDigit() || it == '-' }.take(MAX_NAME).ifEmpty { "batch" }

        const val MAX_NAME = 40
    }
}

/** Codes and addresses have no comma or quote, so no cell needs quotes. */
internal fun csv(rows: List<Pair<String, String>>): String =
    (listOf("code,redemption_url") + rows.map { (code, url) -> "$code,$url" }).joinToString("\n", postfix = "\n")
