package one.zerosixteen.stackconnect.feature.appstoreteam

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportKey
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.data.ReportAnswer
import one.zerosixteen.stackconnect.core.sync.data.ReportGranularity
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.FileUse
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportCatalog
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportFilesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsReset
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsViewModel
import org.koin.core.parameter.parametersOf
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportsTest {
    private val downloads = "App Store Downloads"
    private val key = AnalyticsReportKey(TRAILHEAD, "COMMERCE", downloads)

    private val Demo.store get() = koin.get<AnalyticsReportStore>()

    private suspend fun Demo.reports() = keep(koin.get<ReportsViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        .also { list -> list.state.until { !it.isLoading } }

    private fun Demo.detail(app: String = TRAILHEAD, account: String = STUDIO) =
        keep(koin.get<ReportDetailViewModel> { parametersOf(account, app, downloads) })

    private suspend fun ReportDetailViewModel.settled() = state.until { !it.isLoading }

    /** The report is asked for first: a new app has none. */
    private suspend fun Demo.enabled(): ReportDetailViewModel {
        val detail = detail()
        if (detail.settled().answer == ReportAnswer.NotEnabled) detail.enable(isAgain = false)
        detail.state.until { it.answer is ReportAnswer.Loaded }
        return detail
    }

    @Test
    fun thePinnedAndTheHiddenOnesLeaveTheirCategory() = demoTest {
        val list = reports()
        assertEquals(29, ReportCatalog.all.size)
        assertTrue(list.state.value.showsIntro)
        list.closeIntro()
        list.state.until { !it.showsIntro }
        val report = checkNotNull(ReportCatalog.find(downloads))
        list.setPinned(report, true)
        val pinned = list.state.until { it.pinned.isNotEmpty() }
        assertFalse(pinned.sections.any { (_, reports) -> report in reports })
        list.setHidden(report, true)
        val hidden = list.state.until { it.hidden.isNotEmpty() && it.pinned.isEmpty() }
        assertEquals(listOf(report), hidden.hidden)
        list.notices.first().onAction()
        list.state.until { it.hidden.isEmpty() && it.pinned == listOf(report) }
    }

    @Test
    fun theReportIsDownloadedOnceAndRead() = demoTest {
        val detail = enabled()
        val loaded = detail.state.value.answer as ReportAnswer.Loaded
        assertNull(loaded.savedAt)
        val series = assertNotNull(loaded.series)
        assertEquals(3, series.parts.size, "first-time, again and updates")
        assertTrue(series.points.single().total > 0)
        val saved = store.reports(key, ReportGranularity.DAILY).single()
        detail.refresh()
        detail.settled()
        assertEquals(listOf(saved), store.reports(key, ReportGranularity.DAILY))
        detail.pick(ReportGranularity.MONTHLY)
        detail.state.until { it.granularity == ReportGranularity.MONTHLY && it.answer is ReportAnswer.Loaded }
        assertEquals(1, store.reports(key, ReportGranularity.MONTHLY).size)
    }

    @Test
    fun aSavedCopyOpensWhenAppleDoesNotAnswer() = demoTest {
        val _ = enabled()
        // The demo is never offline: an account that cannot connect fails the same way.
        val answer = detail(account = "fake.asc.gone").settled().answer as ReportAnswer.Loaded
        assertNotNull(answer.savedAt)
        assertNotNull(answer.series)
    }

    @Test
    fun onlyWhoMayEnablesTheReports() = demoTest {
        setRules { it.copy(analytics = listOf(AccountPermission.VIEW)) }
        val detail = detail(MOSAIC)
        assertFalse(detail.settled().canEnable)
        detail.enable(isAgain = false)
        detail.problem.until { it != null }
    }

    @Test
    fun theSelectedFilesAreShared() = demoTest {
        val detail = enabled()
        detail.pick(ReportGranularity.WEEKLY)
        detail.state.until { it.granularity == ReportGranularity.WEEKLY && it.answer is ReportAnswer.Loaded }
        val files = keep(koin.get<ReportFilesViewModel> { parametersOf(STUDIO, TRAILHEAD, downloads) })
        val all = files.state.until { it.files.size == 2 }.files
        files.startSelecting()
        files.selectAll(all)
        files.use(files.state.value.chosen, FileUse.SHARE)
        val ready = files.readyFiles.first()
        assertTrue(ready.isZip)
        val names = ZipFile(ready.file).use { zip -> zip.entries().toList().map { it.name.substringBefore('-') } }
        assertEquals(listOf("DAILY", "WEEKLY"), names)
        val _ = ready.file.parentFile.deleteRecursively()
        files.delete()
        assertEquals(2, files.state.value.files.size, "not before the question")
        files.askToDelete()
        files.delete()
        files.state.until { it.files.isEmpty() && it.selected == null }
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_FILES))
    }

    @Test
    fun deletingEveryAccountTakesTheFiles() = demoTest {
        val _ = enabled()
        koin.get<ReportsReset>().run()
        assertTrue(store.reports(key, ReportGranularity.DAILY).isEmpty())
    }
}
