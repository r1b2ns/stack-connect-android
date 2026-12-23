package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.now.NowLayouts.add
import one.zerosixteen.stackconnect.core.now.NowLayouts.move
import one.zerosixteen.stackconnect.core.now.NowLayouts.remove
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class NowBoardTest {
    private val data = NowData(now, accounts)

    private fun board(data: NowData) = NowBoard(data, feed(data), ZoneOffset.UTC)

    private val target = NowWidgetTarget.Project("p")

    @Test
    fun aKindIsOnTheBoardOnceAndAPinnedOneOnceForEachProject() {
        val layout = NowLayouts.default
        assertEquals(layout, layout.add(NowWidgetKind.LIVE))
        assertEquals(layout, layout.add(NowWidgetKind.PROJECT_SPOTLIGHT), "It needs a project")
        val pinned = layout.add(NowWidgetKind.PROJECT_SPOTLIGHT, target)
        assertEquals(pinned, pinned.add(NowWidgetKind.PROJECT_SPOTLIGHT, target))
        assertEquals(7, pinned.add(NowWidgetKind.PROJECT_SPOTLIGHT, NowWidgetTarget.Project("q")).widgets.size)
    }

    @Test
    fun widgetsMoveAndLeave() {
        fun NowWidgetLayout.kinds() = widgets.map { it.kind }
        val first = NowLayouts.default.widgets.first()
        assertEquals(NowWidgetKind.LIVE, NowLayouts.default.move(first.id, toIndex = 2).kinds()[2])
        assertEquals(
            NowWidgetKind.LIVE,
            NowLayouts.default
                .move(first.id, toIndex = 99)
                .kinds()
                .last(),
        )
        assertEquals(
            NowWidgetKind.ATTENTION,
            NowLayouts.default
                .remove(first.id)
                .kinds()
                .first(),
        )
    }

    @Test
    fun aKindOfANewerVersionIsLeftOut() {
        val stored =
            NowWidgetLayout(9, listOf(NowWidgetConfiguration("1", NowWidgetKind.UNKNOWN), NowWidgetConfiguration("2", NowWidgetKind.LIVE)))
        assertEquals(listOf("2"), NowLayouts.sanitized(stored).widgets.map { it.id })
    }

    @Test
    fun theRadarGoesFromRejectedToPublished() {
        val summaries = listOf(
            GooglePlayReleaseSummaryModel("production", "3.0", GooglePlayReleaseLifecycleState.Published, listOf("30")),
            GooglePlayReleaseSummaryModel("beta", "3.1", GooglePlayReleaseLifecycleState.InReview, listOf("31")),
        )
        val play = PlayAppReleases("play", GooglePlayAppItem("a", "com.contoso.play", "Contoso Play"), summaries)
        val apps =
            listOf(
                app(AppStoreState.PENDING_DEVELOPER_RELEASE, "3"),
                app(AppStoreState.WAITING_FOR_REVIEW, "2"),
                app(AppStoreState.REJECTED),
            )
        val rows = NowRowReaders.releases(data.copy(apps = apps, playApps = listOf(play)))
        assertEquals(
            listOf(
                ReleaseRow.Stage.REJECTED,
                ReleaseRow.Stage.IN_REVIEW,
                ReleaseRow.Stage.WAITING_FOR_REVIEW,
                ReleaseRow.Stage.AWAITING_RELEASE,
                ReleaseRow.Stage.PUBLISHED,
            ),
            rows.map { it.stage },
        )
        assertEquals(NowDestination.Submissions(APPLE, "1"), rows.first().destination)
        assertIs<NowDestination.PlayTracks>(rows.last().destination, "The release was never read with its track")
    }

    @Test
    fun aRolloutEndsWhenGooglePlaySaysTheReleaseIsNotOutAnyMore() {
        val release = GooglePlayReleaseModel("3.0", GooglePlayReleaseStatus.IN_PROGRESS, listOf("30"), userFraction = 0.2)
        val tracks = GooglePlayTracksCache("play", "com.contoso.play", listOf(GooglePlayTrackModel("production", listOf(release))), now)

        fun rollouts(state: GooglePlayReleaseLifecycleState) = Releases.awaitingRelease(
            data.copy(
                playApps = listOf(
                    PlayAppReleases(
                        "play",
                        GooglePlayAppItem("a", "com.contoso.play"),
                        listOf(GooglePlayReleaseSummaryModel("production", "3.0", state, listOf("30"))),
                        tracks,
                    ),
                ),
            ),
        )
        assertEquals(ReleaseProgress.Rollout(0.2, false, now), rollouts(GooglePlayReleaseLifecycleState.Published).single().progress)
        assertEquals(emptyList(), rollouts(GooglePlayReleaseLifecycleState.Draft))
    }

    @Test
    fun aFailingRepositoryComesFirstWithTheRunsOfItsMainBranch() {
        val passing = snapshot(run("1", CodePipelineConclusion.SUCCEEDED, minutesAgo = 5), repository = repository("contoso/web"))
        val failing = snapshot(
            run("1", CodePipelineConclusion.FAILED, minutesAgo = 60),
            run("2", CodePipelineConclusion.SUCCEEDED, minutesAgo = 90),
            run("3", CodePipelineConclusion.SUCCEEDED, branch = "feature", minutesAgo = 120),
        )
        val rows = NowRowReaders.pipelines(data.copy(repositories = listOf(passing, failing)))
        assertEquals(listOf("app", "web"), rows.map { it.repository.name })
        assertEquals(listOf(CodePipelineStatus.SUCCEEDED, CodePipelineStatus.FAILED), rows.first().strip)
        assertEquals(0.5, rows.first().passShare)
        assertEquals("main", rows.first().branch)
    }

    @Test
    fun aPullRequestComesFromTheAccountItAsksForAReview() {
        val pull = CodePullRequest(7, "Fix it", author = "bob", createdAt = now - 1.hours, requestedReviewers = listOf("ana"))
        val rows = NowRowReaders.pullRequests(
            data.copy(
                repositories = listOf(
                    snapshot(accountId = "github0").copy(pullRequests = listOf(pull)),
                    snapshot().copy(pullRequests = listOf(pull, pull.copy(number = 8, createdAt = now, requestedReviewers = null))),
                ),
                codeUsers = mapOf(GITHUB to CodeHostUser("ana"), "github0" to CodeHostUser("bob")),
            ),
        )
        assertEquals(listOf(8, 7), rows.map { it.pullRequest.number }, "The newest first")
        assertEquals(GITHUB to PullRequestRow.Role.REVIEW_REQUESTED, rows.last().accountId to rows.last().role)
    }

    @Test
    fun aProjectTellsAboutItsAppsAndItsRepositories() {
        val project = StackProject(
            "p",
            "Contoso",
            listOf(StackProjectItem.AppStoreApp(APPLE, "1"), StackProjectItem.Repository(GITHUB, CodeHostKind.GITHUB, "contoso/app")),
            now,
            0,
        )
        val board = board(
            data.copy(
                apps = listOf(app(AppStoreState.IN_REVIEW), app(AppStoreState.IN_REVIEW, id = "2")),
                repositories = listOf(snapshot(run("1", CodePipelineConclusion.FAILED), run("2", workflow = "Deploy"))),
                reviews = listOf(review("a", 4), review("b", 5, reply = "Thanks")),
                projects = listOf(project),
            ),
        )
        val body = assertIs<NowWidgetBody.Project>(board.preview(NowWidgetKind.PROJECT_SPOTLIGHT))
        val (version, pipelines, reviews) = body.spotlight.facts
        assertEquals(1, assertIs<ProjectFact.Version>(version).releases.size)
        assertEquals(RunCounts(failed = 1, running = 1), assertIs<ProjectFact.Pipelines>(pipelines).counts)
        assertEquals(1, assertIs<ProjectFact.Reviews>(reviews).unreplied)
    }

    @Test
    fun aWidgetOfAProjectThatIsGoneStaysEmpty() {
        val layout = NowWidgetLayout(1, listOf(NowWidgetConfiguration("1", NowWidgetKind.PROJECT_SPOTLIGHT, target)))
        val widget = board(data).widgets(layout).single()
        assertTrue(widget.body.isEmpty)
        assertNull(widget.body.targetName)
    }

    @Test
    fun accountsGetHeadersOnlyWhenThereAreTwo() {
        val ids = listOf(APPLE, "gone", GITHUB, APPLE)
        val groups = ids.groupedByAccount(accounts) { it }
        assertEquals(listOf(APPLE, null, GITHUB), groups.map { it.account?.id })
        assertEquals(1, listOf(APPLE, "gone").groupedByAccount(accounts) { it }.size)
    }

    @Test
    fun theTotalIsNeverSentExactly() {
        assertEquals(listOf("1-4", "5-20", "21+"), listOf(4, 5, 21).map(::totalBucket))
    }
}
