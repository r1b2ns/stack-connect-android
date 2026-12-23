package one.zerosixteen.stackconnect.feature.code

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.feature.code.browsing.CiState
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.day
import one.zerosixteen.stackconnect.feature.code.diff.DiffContent
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import one.zerosixteen.stackconnect.feature.code.history.CommitFileViewModel
import one.zerosixteen.stackconnect.feature.code.history.CommitViewModel
import one.zerosixteen.stackconnect.feature.code.history.CommitsViewModel
import one.zerosixteen.stackconnect.feature.code.history.HistoryStore
import one.zerosixteen.stackconnect.feature.code.history.byDay
import one.zerosixteen.stackconnect.feature.code.history.route
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class HistoryTest {
    private val trailhead = "northwind-labs/trailhead-ios"
    private val main = codeRef("main", isTag = false)

    private fun Demo.commits(target: RepositoryRef): CommitsViewModel = keep(koin.get { parametersOf(target, main) })

    @Test
    fun theHistoryComesInPagesByDay() = demoTest {
        val commits = commits(repository(GITHUB, trailhead))
        val first = commits.state.until { it.commits.items?.any { row -> row.ci != CiState.Unknown } == true }
        assertEquals(30, first.commits.items?.size)
        assertTrue(first.days.size > 5)
        commits.loadMore()
        commits.loadMore()
        commits.state.until { it.commits.items?.size == 60 }
        commits.loadMore()
        val all = commits.state.until { it.commits.items?.size == 74 }
        assertFalse(all.commits.hasMore)
        assertEquals(all.commits.items, all.days.flatMap { it.commits })
        assertEquals(
            2,
            tracker.events.count { it.parameters[AnalyticsParameterKey.BUTTON_NAME] == AnalyticsButton.LOAD_MORE.value.analytics },
        )
    }

    @Test
    fun aTokenThatIsNotAcceptedSaysSoAndTriesAgain() = demoTest {
        useToken(GITLAB, "fake-invalid")
        val commits = commits(repository(GITLAB, "northwind/mobile/trailhead-android"))
        assertTrue(
            commits.state
                .until { it.commits.problem != null }
                .commits.problem
                ?.needsToken == true,
        )
        useToken(GITLAB, "works")
        commits.retry()
        commits.state.until { it.commits.items?.isNotEmpty() == true }
    }

    @Test
    fun daysKeepTheOrderOfTheHistory() {
        val noon = Instant.parse("2026-05-20T12:00:00Z")

        fun commit(sha: String, daysAgo: Int?) = CommitRow(sha, sha, date = daysAgo?.let { noon - it.days })
        val days = listOf(commit("a", null), commit("b", 0), commit("c", null), commit("d", 3), commit("e", 0)).byDay()
        assertEquals(listOf("a", "bc", "d", "e"), days.map { day -> day.commits.joinToString("") { it.sha } })
        assertEquals(days.size, days.distinctBy { it.id }.size)
        assertNull(days.first().day)
    }

    @Test
    fun aCommitShowsWhatTheListKnewThenEverything() = demoTest {
        for ((account, path) in listOf(
            GITHUB to trailhead,
            GITLAB to "northwind/mobile/trailhead-android",
            AZURE to "northwind/Mobile/Trailhead",
        )) {
            val target = repository(account, path)
            val row = commits(target)
                .state
                .until { !it.commits.items.isNullOrEmpty() }
                .commits.items
                ?.first()
            val commit = keep(koin.get<CommitViewModel> { parametersOf(target, row?.sha.orEmpty()) })
            assertEquals(
                row?.title,
                commit.state.value.row
                    ?.title,
            )
            val state = commit.state.until { it.detail.value != null }
            assertTrue(
                state.detail.value
                    ?.files
                    .orEmpty()
                    .size > 2,
            )
        }
    }

    @Test
    fun checksOpenARunOrTheirList() {
        val target = RepositoryRef("a", "github:northwind-labs/trailhead-ios")
        val run = CodePipelineRun("7", state = CodePipelineState.COMPLETED, rawStatus = "success")
        assertNull(CommitChecks(CodePipelineStatus.SUCCEEDED).route(target, "sha", "main"))
        assertEquals(
            PipelineRunRoute("a", target.id, "7"),
            CommitChecks(CodePipelineStatus.SUCCEEDED, listOf(run)).route(target, "sha", "main"),
        )
        assertEquals(
            PipelineRunsRoute("a", target.id, "main", commitSha = "sha"),
            CommitChecks(CodePipelineStatus.FAILED, listOf(run, run)).route(target, "sha", "main"),
        )
    }

    @Test
    fun theDiffsOfACommitGoRound() = demoTest {
        val target = repository(GITHUB, trailhead)
        val sha = commits(target)
            .state
            .until { !it.commits.items.isNullOrEmpty() }
            .commits.items
            ?.first()
            ?.sha
            .orEmpty()
        val files = koin
            .get<HistoryStore>()
            .detail(target, sha)
            .getOrNull()
            ?.files
            .orEmpty()
        val diff = keep(koin.get<CommitFileViewModel> { parametersOf(target, sha, files.first().path) })
        val first = diff.state.until { it.content is DiffContent.Lines }
        assertEquals(0 to files.size, first.index to first.total)
        diff.setWrapsLines(true)
        diff.step(-1)
        assertEquals(files.lastIndex, diff.state.until { it.content != DiffContent.Loading }.index)
        assertTrue(diff.state.value.wrapsLines)
        val seen = files.map {
            diff.step(1)
            diff.state.until { it.content != DiffContent.Loading }.content::class
        }
        assertTrue(DiffContent.Binary::class in seen && DiffContent.TooLarge::class in seen && DiffContent.OnlyRenamed::class in seen)
    }
}
