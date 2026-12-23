package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import one.zerosixteen.stackconnect.core.appstoreui.RemoteFiles
import one.zerosixteen.stackconnect.core.appstoreui.shareFolder
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.kind
import java.io.File
import java.io.IOException
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** The share sheet of a phone and the file picker want to know what they get. */
internal enum class ExportType(val mime: String) { ZIP("application/zip"), IMAGE("image/*"), TEXT("text/plain") }

/** A file for another app. @param saves the user asked for a copy on the device, and not to share it. */
internal class Export(val file: File, val type: ExportType, val saves: Boolean)

/** What goes into a file. */
internal sealed interface ExportContent {
    /** The log, when there is one, and what is known about the crash. */
    data class Crash(val log: String?) : ExportContent

    data object Screenshots : ExportContent

    data class Screenshot(val index: Int) : ExportContent

    /** The log alone, for one that is too long for a text. */
    data class Log(val log: String) : ExportContent
}

/**
 * Writes what App Store Connect gives with its "Download". Every file has a folder of its own, because its name has to stay as it
 * is. Android does not say when the other app has read it: the folders go away with the first export after a day.
 */
class FeedbackExporter(private val files: RemoteFiles, private val clock: Clock, private val root: File = shareFolder()) {
    internal suspend fun create(feedback: BetaFeedbackModel, content: ExportContent): Outcome<File> = outcomeOf {
        withContext(Dispatchers.IO) {
            deleteOld()
            val folder = File(root, "$FOLDER/${UUID.randomUUID()}")
            try {
                if (!folder.mkdirs()) throw AppError.Storage()
                write(feedback, content, folder)
            } catch (error: IOException) {
                val _ = folder.deleteRecursively()
                throw AppError.Storage(error)
            } catch (error: AppError) {
                val _ = folder.deleteRecursively()
                throw error
            }
        }
    }

    private suspend fun write(feedback: BetaFeedbackModel, content: ExportContent, folder: File): File = when (content) {
        is ExportContent.Crash -> {
            zip(File(folder, "${feedback.exportName}.zip")) {
                content.log?.let { add(LOG_FILE, it.encodeToByteArray()) }
                add(JSON_FILE, feedbackJson(feedback, emptyList()).encodeToByteArray())
            }
        }

        ExportContent.Screenshots -> {
            zip(File(folder, "${feedback.exportName}.zip")) {
                // One that cannot be read fails all of it: a part would look like everything.
                val names = feedback.screenshots.mapIndexed { index, shot ->
                    val image = files.read(shot.url).getOrThrow()
                    "screenshot-${index + 1}.${imageExtension(image, shot.url)}".also { add(it, image) }
                }
                add(JSON_FILE, feedbackJson(feedback, names).encodeToByteArray())
            }
        }

        is ExportContent.Screenshot -> {
            val shot = feedback.screenshots.getOrNull(content.index) ?: throw AppError.NotFound()
            val image = files.read(shot.url).getOrThrow()
            File(folder, "${feedback.exportName}-${content.index + 1}.${imageExtension(image, shot.url)}").apply { writeBytes(image) }
        }

        is ExportContent.Log -> {
            File(folder, "${feedback.exportName}.crash").apply { writeText(content.log) }
        }
    }

    private suspend fun zip(target: File, content: suspend ZipOutputStream.() -> Unit): File {
        ZipOutputStream(target.outputStream().buffered()).use { it.content() }
        return target
    }

    private fun ZipOutputStream.add(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private fun deleteOld() {
        val oldest = (clock.now() - 1.days).toEpochMilliseconds()
        File(root, FOLDER)
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < oldest }
            .forEach { val _ = it.deleteRecursively() }
    }

    private companion object {
        const val FOLDER = "feedback"
        const val LOG_FILE = "crashlog.crash"
        const val JSON_FILE = "feedback.json"
    }
}

/** `CrashFeedback-<build>-<id>`: what the service sent must not choose where the file goes. */
internal val BetaFeedbackModel.exportName: String
    get() {
        val kind = if (this.kind == BetaFeedbackKind.CRASH) "CrashFeedback" else "ScreenshotFeedback"
        val build = buildNumber?.replace(Regex("[^A-Za-z0-9.]"), "-")?.ifBlank { null }
        val shortId = id.filter { it.isLetterOrDigit() && it.code < ASCII }.take(ID_LENGTH).ifEmpty {
            createdDate?.let { fileDate.format(it.toJavaInstant()) }
        }
        return listOfNotNull(kind, build, shortId).joinToString("-")
    }

private const val ASCII = 128
private const val ID_LENGTH = 8
private val fileDate = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT).withZone(ZoneOffset.UTC)

/** By what is in it: the address of an image does not have to say it, and what the server says does not come this far. */
internal fun imageExtension(image: ByteArray, url: String): String {
    val start = image.copyOf(SIGNATURE_LENGTH).toString(Charsets.ISO_8859_1)
    val known = signatures.firstOrNull { (at, text, _) -> start.startsWith(text, at) }?.third
    val named = url
        .substringBefore('?')
        .substringAfterLast('/')
        .substringAfterLast('.', "")
        .lowercase()
    return known ?: named.takeIf { it in extensions } ?: "jpg"
}

private const val SIGNATURE_LENGTH = 12

/** Where a file says what it is, how, and its extension. */
private val signatures = listOf(
    Triple(0, "\u00FF\u00D8", "jpg"),
    Triple(1, "PNG", "png"),
    Triple(0, "GIF8", "gif"),
    Triple(8, "WEBP", "webp"),
    Triple(4, "ftyphei", "heic"),
    Triple(4, "ftyphev", "heic"),
    Triple(4, "ftypmif1", "heif"),
    Triple(0, "II*", "tiff"),
    Triple(0, "MM", "tiff"),
)
private val extensions = setOf("jpg", "jpeg", "png", "heic", "heif", "gif", "webp", "tiff")

/** The facts of a feedback, sorted by name. What is not known is left out. */
internal fun feedbackJson(feedback: BetaFeedbackModel, files: List<String>): String {
    val isCrash = feedback.kind == BetaFeedbackKind.CRASH
    val facts = mapOf(
        "id" to feedback.id.json,
        "type" to (if (isCrash) "betaFeedbackCrashSubmissions" else "betaFeedbackScreenshotSubmissions").json,
        "createdDate" to feedback.createdDate.json,
        "comment" to feedback.comment.json,
        "email" to feedback.email.json,
        "tester" to jsonOf(
            "firstName" to feedback.testerFirstName.json,
            "lastName" to feedback.testerLastName.json,
            "email" to feedback.email.json,
        ),
        "build" to jsonOf(
            "id" to feedback.buildId.json,
            "version" to feedback.buildNumber.json,
            "bundleId" to feedback.buildBundleId.json,
            "uploadedDate" to feedback.buildUploadedDate.json,
        ),
        "buildBundleId" to feedback.buildBundleId.json,
        "deviceModel" to feedback.deviceModel.json,
        "osVersion" to feedback.osVersion.json,
        "deviceFamily" to feedback.deviceFamily.json,
        "devicePlatform" to feedback.devicePlatform.json,
        "appPlatform" to feedback.appPlatform.json,
        "locale" to feedback.locale.json,
        "timeZone" to feedback.timeZone.json,
        "architecture" to feedback.architecture.json,
        "connectionType" to feedback.connectionType.json,
        "pairedAppleWatch" to feedback.pairedAppleWatch.json,
        "batteryPercentage" to feedback.batteryPercentage.json,
        "appUptimeInMilliseconds" to feedback.appUptimeMillis.json,
        "diskBytesAvailable" to feedback.diskBytesAvailable.json,
        "diskBytesTotal" to feedback.diskBytesTotal.json,
        "screenWidthInPoints" to feedback.screenWidthInPoints.json,
        "screenHeightInPoints" to feedback.screenHeightInPoints.json,
        "screenshots" to files
            .mapIndexed { index, name ->
                val shot = feedback.screenshots.getOrNull(index)
                jsonOf("fileName" to name.json, "width" to shot?.width.json, "height" to shot?.height.json)
            }.filterNotNull()
            .takeIf { it.isNotEmpty() }
            ?.let(::JsonArray),
    )
    return readableJson.encodeToString(JsonElement.serializer(), jsonOf(*facts.toList().toTypedArray()) ?: JsonObject(emptyMap()))
}

private val readableJson = Json { prettyPrint = true }

private fun jsonOf(vararg facts: Pair<String, JsonElement?>): JsonObject? = facts
    .mapNotNull { (name, value) -> value?.let { name to it } }
    .sortedBy { it.first }
    .toMap()
    .takeIf { it.isNotEmpty() }
    ?.let(::JsonObject)

private val String?.json: JsonElement? get() = this?.let { JsonPrimitive(it) }
private val Number?.json: JsonElement? get() = this?.let { JsonPrimitive(it) }

/** Without the fractions of a second. */
private val Instant?.json: JsonElement? get() = this?.let { JsonPrimitive(Instant.fromEpochSeconds(it.epochSeconds).toString()) }
