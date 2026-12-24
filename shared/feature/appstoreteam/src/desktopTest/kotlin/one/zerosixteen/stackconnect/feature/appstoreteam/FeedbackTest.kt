package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.CrashLogState
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.exportName
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.imageExtension
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.systemName
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.toShareProblem
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.uptimeText
import org.koin.core.parameter.parametersOf
import java.io.File
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.time.Instant

class FeedbackTest {
    private val crashes = FeedbackSource(STUDIO, TRAILHEAD, BetaFeedbackKind.CRASH)
    private val screenshots = crashes.copy(kind = BetaFeedbackKind.SCREENSHOT)

    private suspend fun Demo.list(source: FeedbackSource) =
        keep(koin.get<FeedbackListViewModel> { parametersOf(source) }).also { list -> list.state.until { it.load.hasContent } }

    private suspend fun Demo.detail(source: FeedbackSource, id: String) =
        keep(koin.get<FeedbackDetailViewModel> { parametersOf(source, id) }).also { detail -> detail.state.until { it.load.hasContent } }

    private fun entries(file: File): Map<String, String> = ZipFile(file).use { zip ->
        zip.entries().asSequence().associate { entry -> entry.name to zip.getInputStream(entry).readBytes().decodeToString() }
    }

    @Test
    fun aDetailTakesTheRowAway() = demoTest {
        val list = list(crashes)
        val feedback = list.state.value.items
            .first()
        val detail = detail(crashes, feedback.id)
        detail.askToDelete(feedback)
        detail.confirmDelete()
        detail.confirmDelete()
        detail.state.until { it.isDeleted }
        list.state.until { state -> state.items.none { it.id == feedback.id } }
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_BETA_FEEDBACK))
    }

    @Test
    fun aDetailWithoutItsListReadsIt() = demoTest {
        assertEquals(
            "crash-trailhead-0",
            detail(crashes, "crash-trailhead-0")
                .state.value.feedback
                ?.id,
        )
        val gone = keep(koin.get<FeedbackDetailViewModel> { parametersOf(crashes, "nothing") })
        assertNotNull(
            gone.state
                .until { it.load.error != null }
                .load.error,
        )
    }

    @Test
    fun aCrashIsSharedWithItsLog() = demoTest {
        val detail = detail(crashes, "crash-trailhead-0")
        assertEquals(CrashLogState.NotLoaded, detail.state.value.log)
        detail.share(assertNotNull(detail.state.value.feedback))
        val export = detail.exports.first()
        assertEquals(ExportType.ZIP, export.type)
        val entries = entries(export.file)
        assertEquals(setOf("crashlog.crash", "feedback.json"), entries.keys)
        val log = assertIs<CrashLogState.Loaded>(detail.state.until { it.log is CrashLogState.Loaded }.log)
        assertEquals(entries["crashlog.crash"], log.text)
    }

    @Test
    fun aCrashWithoutAConnectionDoesNotSpeakOfAScreenshot() {
        val error = AppError.Network()
        assertNotEquals(error.toShareProblem(BetaFeedbackKind.SCREENSHOT).text, error.toShareProblem(BetaFeedbackKind.CRASH).text)
    }

    @Test
    fun allScreenshotsAreInTheFile() = demoTest {
        val list = list(screenshots)
        val feedback = list.state.value.items
            .first { it.screenshots.size > 1 }
        areFilesReady.value = false
        list.share(feedback)
        list.share(feedback)
        areFilesReady.value = true
        val entries = entries(list.exports.first().file)
        assertEquals(feedback.screenshots.size + 1, entries.size)
        val json = Json.parseToJsonElement(entries.getValue("feedback.json")).jsonObject
        assertEquals(json.keys.sorted(), json.keys.toList())
        assertEquals(feedback.screenshots.size, json.getValue("screenshots").jsonArray.size)
        list.work.until { !it.isPreparing }
        assertEquals(1, tracker.count(AnalyticsAction.SHARE_FEEDBACK_SCREENSHOTS))
    }

    @Test
    fun aShortLogIsATextAndALongOneAFile() = demoTest {
        val detail = detail(crashes, "crash-trailhead-0")
        detail.loadLog()
        val log = assertIs<CrashLogState.Loaded>(detail.state.until { it.log is CrashLogState.Loaded }.log)
        var shared: String? = null
        detail.shareText { shared = it }
        assertEquals(log.text, shared)
        var copied: String? = null
        detail.copyLog {
            copied = it
            true
        }
        assertEquals(log.text, copied)
    }

    @Test
    fun whoOnlyLooksDeletesNothing() = demoTest {
        setRules { it.copy(testFlight = listOf(AccountPermission.VIEW)) }
        assertFalse(list(crashes).state.value.canDelete)
    }

    @Test
    fun aNameOfTheServiceChoosesNoFolder() {
        val feedback = BetaFeedbackModel("../a-b/c1234567890", BetaFeedbackKind.CRASH, buildNumber = "1.2/../3")
        assertEquals("CrashFeedback-1.2-..-3-abc12345", feedback.exportName)
        val dated = BetaFeedbackModel("--", BetaFeedbackKind.SCREENSHOT, createdDate = Instant.parse("2026-11-20T10:30:00Z"))
        assertEquals("ScreenshotFeedback-20261120-103000", dated.exportName)
    }

    @Test
    fun anImageIsWhatItsBytesSay() {
        assertEquals("png", imageExtension(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), "https://a.example/x.jpg"))
        assertEquals("jpg", imageExtension(byteArrayOf(-1, -40, -1), "https://a.example/x"))
        assertEquals("heic", imageExtension(byteArrayOf(), "https://a.example/x.HEIC?token=1"))
        assertEquals("jpg", imageExtension(byteArrayOf(), "https://a.example/x.exe"))
    }

    @Test
    fun theFactsAreInTheWordsOfTheDevice() {
        assertEquals("2h 14m", uptimeText(8_057_000))
        assertEquals("1m 41s", uptimeText(101_350))
        assertEquals("0s", uptimeText(20))
        assertEquals("visionOS", systemName("VISION_OS"))
        assertEquals("BEOS", systemName("BEOS"))
    }
}
