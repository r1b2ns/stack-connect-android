package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.feature.code.browsing.CiState
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.home.ForkPhase
import one.zerosixteen.stackconnect.feature.code.home.ForkViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHomeViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryProjectsViewModel
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListViewModel
import one.zerosixteen.stackconnect.feature.code.list.RepositoryScope
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepositoryHomeTest {
    private fun Demo.home(target: RepositoryRef): RepositoryHomeViewModel = keep(koin.get { parametersOf(target) })

    @Test
    fun showsWhatEachHostHas() = demoTest {
        val gitHub = home(repository(GITHUB, "northwind-labs/trailhead-ios"))
        val state = gitHub.state.until {
            it.readme != null && it.commits.value?.any { row -> row.ci != CiState.Unknown } == true &&
                it.counts.contributors != null
        }
        assertEquals("main", state.reference?.name)
        assertEquals(3, state.commits.value?.size)
        assertNotNull(state.extras)
        assertNotNull(
            gitHub.state
                .until { it.counts.latestRelease != null && it.counts.issues != null }
                .counts.pullRequests,
        )

        val azure = home(repository(AZURE, "northwind/Mobile/Trailhead"))
        val other = azure.state.until { it.readme != null && it.counts.issues != null && !it.run.isLoading }
        assertNull(other.extras)
        assertNull(other.counts.latestRelease)
    }

    @Test
    fun anotherBranchReloadsTheRunAndTheCommitsOnly() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val home = home(target)
        val before = home.state.until { it.commits.value != null && it.readme != null }
        koin.get<RefSelections>().of(target).value = CodeRef("spike/icons", CodeRefKind.BRANCH)
        // The branch and its commits are two flows: for a moment the new branch comes with the old commits.
        val after = home.state.until { state ->
            state.reference?.name == "spike/icons" && state.commits.value
                ?.firstOrNull()
                ?.title == "Try the new icons"
        }
        assertEquals(before.readme, after.readme)
    }

    @Test
    fun whatWasClosedElsewhereIsNoLongerCountedOnTheWayBack() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val home = home(target)
        home.shown()
        assertEquals(
            "4",
            home.state
                .until { it.counts.issues != null }
                .counts.issues,
        )
        assertNotNull(
            koin
                .get<CodeHosts>()
                .ask(target) { repository ->
                    val open = issues
                        .list(repository, CodeIssueFilter.OPEN)
                        .getOrNull()
                        ?.items
                        .orEmpty()
                    issues.edit(repository, open.first().number, CodeIssueEdit(state = CodeIssueState.CLOSED))
                }.getOrNull(),
        )
        home.shown()
        home.state.until { it.counts.issues == "3" }
    }

    /** The user comes back from the form of the token. */
    @Test
    fun anotherTokenShowsWhatTheFirstCouldNotRead() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        useToken(GITHUB, "fake-invalid")
        val home = home(target)
        home.shown()
        home.state.until { it.run.problem != null && it.commits.problem != null }
        assertNull(home.state.value.extras)
        useToken(GITHUB, "fake-token")
        home.shown()
        home.state.until { it.run.value?.run != null && it.extras != null && it.readme != null }
    }

    @Test
    fun aStarShowsAtOnceAndGoesBackWithATokenThatOnlyReads() = demoTest {
        val home = home(repository(GITHUB, "northwind-labs/design-tokens"))
        val before = home.state.until { it.extras != null }.extras
        home.toggleStar()
        home.toggleStar()
        home.isWriting.until { !it }
        assertEquals(
            before?.isStarred != true,
            home.state.value.extras
                ?.isStarred,
        )
        assertEquals(1, tracker.count(AnalyticsAction.STAR_REPOSITORY))

        useToken(GITHUB, "fake-read-only")
        val shown = home.state.value.extras
        home.toggleStar()
        assertEquals(CodeHostWrite.DISCOVERY, home.missingPermission.until { it != null }?.write)
        home.state.until { it.extras == shown }
    }

    @Test
    fun aFailedRunRestartsOnce() = demoTest {
        val home = home(repository(GITHUB, "northwind-labs/ledger-pocket"))
        home.state.until {
            it.run.value
                ?.run
                ?.pipelineStatus == CodePipelineStatus.FAILED && !it.run.isLoading
        }
        home.restartFailed()
        home.restartFailed()
        home.state.until {
            it.run.value
                ?.run
                ?.isLive == true
        }
        assertEquals(1, tracker.count(AnalyticsAction.RESTART_FAILED_JOBS))
    }

    @Test
    fun linksToProjects() = demoTest {
        val target = repository(GITLAB, "northwind/platform/api-gateway")
        val home = home(target)
        val projects = keep(koin.get<RepositoryProjectsViewModel> { parametersOf(target) })
        val choice = projects.choices
            .until { !it.isNullOrEmpty() }
            .orEmpty()
            .first { !it.isLinked }
        assertFalse(home.state.until { it.repository.value != null }.isInProject)
        projects.setLinked(choice.id, true)
        home.state.until { it.isInProject }
        projects.setLinked(choice.id, false)
        home.state.until { !it.isInProject }
    }

    @Test
    fun forksIntoAnotherPlace() = demoTest {
        for ((account, path) in listOf(
            GITHUB to "northwind-labs/design-tokens",
            GITLAB to "northwind/platform/api-gateway",
            AZURE to "northwind/Mobile/Trailhead",
        )) {
            val fork = keep(koin.get<ForkViewModel> { parametersOf(repository(account, path)) })
            val form = fork.state.until { it.selected != null }
            form.destinations.value
                ?.lastOrNull { !it.isDisabled }
                ?.let(fork::select)
            fork.name.setTextAndPlaceCursorAtEnd("bad/name")
            fork.create()
            assertTrue(fork.state.value.showsNameError)
            fork.name.setTextAndPlaceCursorAtEnd("my-copy")
            fork.create()
            fork.create()
            val done = assertIs<ForkPhase.Done>(fork.state.until { it.phase is ForkPhase.Done || it.phase is ForkPhase.Failed }.phase)
            fork.isWriting.until { !it }
            fork.create()
            assertEquals(done, fork.state.value.phase)
            val home = home(RepositoryRef(account, done.id))
            assertEquals(
                "my-copy",
                home.state
                    .until { it.repository.value != null }
                    .repository.value
                    ?.name,
            )
        }
        assertEquals(3, tracker.count(AnalyticsAction.FORK_REPOSITORY))
    }

    @Test
    fun aRepositoryOfSomebodyElseOpens() = demoTest {
        val list = keep(koin.get<RepositoryListViewModel> { parametersOf(GITHUB) })
        val starred = list.state.until { it.counts.size == 3 }
        list.show(RepositoryScope.STARRED)
        val row = list.state
            .until {
                it.scope == RepositoryScope.STARRED && it.rows.any { row ->
                    !row.isImported
                }
            }.rows
            .first { !it.isImported }
        assertTrue(starred.rows.none { it.id == row.id })
        val home = home(RepositoryRef(GITHUB, row.id))
        assertNotNull(
            home.state
                .until { it.commits.value != null }
                .commits.value
                ?.firstOrNull(),
        )
    }
}
