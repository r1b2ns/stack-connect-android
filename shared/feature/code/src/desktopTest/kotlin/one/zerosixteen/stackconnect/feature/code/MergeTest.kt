package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.merge.MergePhase
import one.zerosixteen.stackconnect.feature.code.merge.MergeViewModel
import one.zerosixteen.stackconnect.feature.code.merge.readiness
import one.zerosixteen.stackconnect.feature.code.pulls.MergeProgress
import one.zerosixteen.stackconnect.feature.code.pulls.PullRequestStore
import one.zerosixteen.stackconnect.feature.code.pulls.pull
import one.zerosixteen.stackconnect.feature.code.review.isHeadChanged
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MergeTest {
    private fun Demo.merge(target: RepositoryRef, number: Int, hosts: CodeHosts = koin.get()) =
        keep(MergeViewModel(target, number, hosts, koin.get(), tracker))

    /** The first one that nothing stands in the way of. */
    private suspend fun Demo.ready(target: RepositoryRef): Int {
        val hosts = koin.get<CodeHosts>()
        return assertNotNull(hosts.ask(target) { pullRequests.open(it) }.getOrNull())
            .first { pull ->
                val detail = hosts.ask(target) { pullRequests.detail(it, pull.number) }.getOrNull()
                detail?.state == CodePullRequestState.OPEN && detail.mergeability.blocks.isEmpty()
            }.number
    }

    @Test
    fun aMergeIsMadeOnceAndTheListKnows() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val number = ready(target)
        val model = merge(target, number)
        val state = model.state.until { it.canMerge }
        assertTrue(state.readiness.isNotEmpty())
        model.setMethod(CodeMergeMethod.SQUASH)
        assertTrue(
            model.title.text
                .toString()
                .endsWith("(#$number)"),
        )
        model.merge()
        model.merge()
        assertIs<MergePhase.Merged>(model.state.until { it.phase is MergePhase.Merged }.phase)
        assertEquals(1, tracker.count(AnalyticsAction.MERGE_PULL_REQUEST))
        assertTrue(target.pull(number) in koin.get<PullRequestStore>().merges.value)
        val detail = koin
            .get<PullRequestStore>()
            .of(target, number)
            .detail.value.value
        assertEquals(CodePullRequestState.MERGED, detail?.state)
    }

    @Test
    fun aMessageTheUserWroteStaysWithAnotherMethod() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val model = merge(target, ready(target))
        model.state.until { it.canMerge }
        model.setMethod(CodeMergeMethod.SQUASH)
        model.title.setTextAndPlaceCursorAtEnd("My own words")
        model.setMethod(CodeMergeMethod.MERGE)
        assertEquals("My own words", model.title.text.toString())
        assertEquals(CodeMergeMethod.MERGE, model.state.until { it.method == CodeMergeMethod.MERGE }.method)
    }

    @Test
    fun aQueuedMergeIsNotDone() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val number = ready(target)
        val model = merge(target, number)
        model.state.until { it.canMerge }
        model.setMethod(CodeMergeMethod.REBASE)
        model.state.until { it.method == CodeMergeMethod.REBASE }
        model.merge()
        assertEquals(MergePhase.InProgress(MergeProgress.QUEUED), model.state.until { it.phase is MergePhase.InProgress }.phase)
        assertNull(model.problem.value)
        assertFalse(target.pull(number) in koin.get<PullRequestStore>().merges.value)
        assertEquals(
            MergeProgress.QUEUED,
            koin
                .get<PullRequestStore>()
                .of(target, number)
                .merge.value,
        )
    }

    @Test
    fun aMergeStillBeingMadeEndsWhenTheHostSaysSo() = demoTest {
        val target = repository(GITLAB, "northwind/mobile/trailhead-android")
        val number = ready(target)
        val model = merge(target, number)
        model.state.until { it.canMerge }
        model.merge()
        assertEquals(MergePhase.InProgress(MergeProgress.PROCESSING), model.state.until { it.phase is MergePhase.InProgress }.phase)
        assertFalse(target.pull(number) in koin.get<PullRequestStore>().merges.value, "not done yet")
        model.state.until { it.phase is MergePhase.Merged }
        assertTrue(target.pull(number) in koin.get<PullRequestStore>().merges.value)
    }

    @Test
    fun newCommitsMakeThePersonLookAgain() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val number = ready(target)
        val model = merge(target, number)
        model.state.until { it.canMerge }
        val pull = koin.get<PullRequestStore>().of(target, number)
        pull.change { it.copy(headSha = "older") }
        model.state.until { it.detail.value?.headSha == "older" }
        model.merge()
        assertEquals(MergePhase.Editing, model.state.until { it.isHeadChanged && it.phase == MergePhase.Editing }.phase)
        assertNull(model.problem.value)
        model.reload()
        assertTrue(model.state.until { !it.isHeadChanged && it.detail.value?.headSha != "older" }.canMerge)
    }

    @Test
    fun aMergeWhoseAnswerIsLostIsLookedUp() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        var asked = 0
        val connections = LostAnswers(koin.get(), pullRequests = { real ->
            object : CodeHostPullRequests by real {
                override suspend fun merge(
                    repository: CodeRepository,
                    pullRequest: CodePullRequestDetail,
                    options: CodeMergeOptions,
                ): Outcome<Unit> {
                    asked++
                    real.merge(repository, pullRequest, options)
                    return lost
                }
            }
        })
        val model = merge(target, ready(target), CodeHosts(connections, koin.get(), koin.get()))
        model.state.until { it.canMerge }
        model.merge()
        assertIs<MergePhase.Merged>(model.state.until { it.phase is MergePhase.Merged }.phase)
        assertEquals(1, asked)
    }

    @Test
    fun theRulesAreBypassedOnlyWhenAsked() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val model = merge(target, 42)
        val state = model.state.until { it.detail.value != null }
        assertTrue(state.offersBypass)
        assertFalse(state.canMerge)
        model.merge()
        assertEquals(0, tracker.count(AnalyticsAction.MERGE_PULL_REQUEST))
        model.setBypasses(true)
        model.state.until { it.canMerge }
        model.merge()
        assertIs<MergePhase.Merged>(model.state.until { it.phase is MergePhase.Merged }.phase)
    }

    @Test
    fun azureAsksWhyItsPoliciesAreSkipped() = demoTest {
        val target = repository(AZURE, "northwind/Mobile/Trailhead")
        val number = assertNotNull(koin.get<CodeHosts>().ask(target) { pullRequests.open(it) }.getOrNull()).first().number
        val pull = koin.get<PullRequestStore>().of(target, number)
        pull.readDetail()
        pull.change {
            it.copy(
                state = CodePullRequestState.OPEN,
                mergeability = CodeMergeability(listOf(CodeMergeBlock.Policy("Two reviewers"))),
            )
        }
        val model = merge(target, number)
        model.state.until { it.offersBypass }
        model.setBypasses(true)
        model.state.until { it.canMerge }
        model.merge()
        assertTrue(model.state.until { it.showsReasonNeeded }.showsReasonNeeded)
        assertEquals(0, tracker.count(AnalyticsAction.MERGE_PULL_REQUEST))
    }

    @Test
    fun aTokenThatOnlyReadsMergesNothing() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val model = merge(target, ready(target))
        model.state.until { it.canMerge }
        model.merge()
        assertEquals(CodeHostWrite.MERGE, model.missingPermission.until { it != null }?.write)
        assertTrue(model.state.until { it.isReadOnly && it.phase == MergePhase.Editing }.isReadOnly)
        useToken(GITHUB, "fake-token")
        model.state.until { !it.isReadOnly }
    }
}
