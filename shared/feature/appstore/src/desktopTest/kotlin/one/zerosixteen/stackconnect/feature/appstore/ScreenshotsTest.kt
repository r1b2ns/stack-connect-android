package one.zerosixteen.stackconnect.feature.appstore

import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.ScreenshotModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.appstore.screenshot.ScreenshotDevice
import one.zerosixteen.stackconnect.feature.appstore.screenshot.ScreenshotZip
import one.zerosixteen.stackconnect.feature.appstore.screenshot.ScreenshotsViewModel
import one.zerosixteen.stackconnect.feature.appstore.screenshot.devices
import one.zerosixteen.stackconnect.feature.appstore.screenshot.zipItems
import org.koin.core.parameter.parametersOf
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ScreenshotsTest {
    private val sets = listOf(
        ScreenshotSetModel("a", "APP_IPHONE_67", listOf(ScreenshotModel("1", "u1", "../../evil.png"), ScreenshotModel("2", "u2", "b.png"))),
        ScreenshotSetModel("b", "APP_WATCH_ULTRA"),
        ScreenshotSetModel("c", "IMESSAGE_APP_IPHONE_67", listOf(ScreenshotModel("3", "u3", null))),
    )

    @Test
    fun screenshotsAreGroupedByDevice() {
        val devices = devices(AppPlatform.IOS, sets)
        assertEquals(
            listOf(ScreenshotDevice.IPHONE to 2, ScreenshotDevice.IPAD to 0, ScreenshotDevice.WATCH to 0, ScreenshotDevice.MESSAGES to 1),
            devices.map { it.device to it.count },
        )
        assertEquals(listOf(ScreenshotDevice.MAC, ScreenshotDevice.OTHER), devices(AppPlatform.MAC_OS, listOf(unknown())).map { it.device })
    }

    private fun unknown() = ScreenshotSetModel("x", "APP_GLASSES", listOf(ScreenshotModel("9")))

    @Test
    fun theZipHasAFolderPerSizeAndNoPathOfTheServer(): Unit = runBlocking {
        val folder = createTempDirectory().toFile()
        val zip = ScreenshotZip({ url -> Outcome.Success(url.encodeToByteArray()) }, folder)
        val progress = mutableListOf<Int>()
        val file = zip.create("Screenshots-1", zipItems(sets) { "iPhone 6.7\" Display" }, progress::add).getOrThrow()
        ZipFile(file).use { content ->
            assertEquals(
                listOf(
                    "iPhone 6.7- Display/1--..-evil.png",
                    "iPhone 6.7- Display/2-b.png",
                    "iPhone 6.7- Display/1-screenshot.png",
                ),
                content
                    .entries()
                    .toList()
                    .map { it.name },
            )
            assertEquals("u2", content.getInputStream(content.getEntry("iPhone 6.7- Display/2-b.png")).readBytes().decodeToString())
        }
        assertEquals(listOf(1, 2, 3), progress)
        folder.deleteRecursively().let(::assertTrue)
    }

    @Test
    fun aFileThatCannotBeReadLeavesNoZip(): Unit = runBlocking {
        val folder = createTempDirectory().toFile()
        val answer = ScreenshotZip({ Outcome.Failure(AppError.Network()) }, folder).create("a", zipItems(sets) { "x" }) { }
        assertIs<AppError.Network>(answer.errorOrNull())
        assertEquals(0, folder.listFiles().orEmpty().count())
    }

    @Test
    fun onlyAVersionThatWasNotSentLosesScreenshots() = demoTest {
        fun screenshots(versionId: String, localizationId: String) =
            keep(koin.get<ScreenshotsViewModel> { parametersOf(ScreenshotsRoute(STUDIO, TRAILHEAD, versionId, localizationId)) })

        val metadata = koin.get<AppStoreMetadataRepository>()
        val live = version(TRAILHEAD, AppStoreState.READY_FOR_SALE)
        val text = metadata.refreshLocalizations(STUDIO, live.id).getOrThrow().first()
        val state = screenshots(live.id, text.id).state.until { it.count > 0 }
        assertFalse(state.canDelete)

        // The demo has no unsent version with screenshots: the texts of the live one stand in for it.
        val account = checkNotNull(koin.get<AccountRepository>().find(STUDIO))
        val draft = koin.get<AppStoreVersionWriter>().create(account, TRAILHEAD, AppPlatform.IOS, "9.0.0").getOrThrow()
        koin.get<AppStoreAppRepository>().refreshVersions(STUDIO, TRAILHEAD, AppStoreAppRepository.ALL_VERSIONS).getOrThrow()
        val model = screenshots(draft.id, text.id)
        val before = model.state.until { it.canDelete && it.count > 0 }
        val shots = before.devices.flatMap { it.sets }.flatMap { it.screenshots }
        model.delete(listOf(shots.first().id), AnalyticsScreen.SCREENSHOT_GRID)
        assertEquals(before.count - 1, model.state.until { it.count != before.count }.count)
        model.isWriting.until { !it }
        model.deleteAll()
        model.state.until { it.count == 0 }
    }
}
