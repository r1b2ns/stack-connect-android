package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPipelines
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.runs.JobGate
import one.zerosixteen.stackconnect.feature.code.runs.RunFilter
import one.zerosixteen.stackconnect.feature.code.runs.RunQuestion
import one.zerosixteen.stackconnect.feature.code.runs.RunScope
import one.zerosixteen.stackconnect.feature.code.runs.RunViewModel
import one.zerosixteen.stackconnect.feature.code.runs.RunWorkflowViewModel
import one.zerosixteen.stackconnect.feature.code.runs.RunsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class RunsTest {
    private val gitHubPath = "northwind-labs/trailhead-ios"
    private val failedPath = "northwind-labs/ledger-pocket"
    private val gitLabPath = "northwind/mobile/trailhead-android"
    private val azurePath = "northwind/Mobile/Trailhead"
    private val main = CodeRef("main", CodeRefKind.BRANCH)

    private fun Demo.list(target: RepositoryRef, scope: RunScope = RunScope(), onlyFailed: Boolean = false) =
        keep(RunsViewModel(target, scope, onlyFailed, koin.get(), koin.get(), koin.get(), tracker))

    private fun Demo.run(target: RepositoryRef, id: String, jobId: String? = null, hosts: CodeHosts = koin.get()) =
        keep(RunViewModel(target, id, jobId, hosts, koin.get(), koin.get(), tracker))

    private fun Demo.form(target: RepositoryRef, hosts: CodeHosts = koin.get()) =
        keep(RunWorkflowViewModel(target, main, hosts, koin.get(), koin.get(), tracker))

    private suspend fun RunsViewModel.runs(filter: RunFilter = RunFilter.ALL): List<CodePipelineRun> {
        setFilter(filter)
        // The filter and the list are two flows: for a moment the new filter comes with the old list.
        delay(50.milliseconds)
        return state
            .until { it.filter == filter && it.list.items != null }
            .list.items
            .orEmpty()
    }

    private suspend fun RunViewModel.ready() = state.until { !it.run.isLoading && it.jobs.value != null && !it.jobs.isLoading }

    private suspend fun RunViewModel.answer(question: RunQuestion) {
        ask(question)
        state.until { it.question == question }
        confirm()
        confirm()
    }

    @Test
    fun theFiltersNarrowTheRunsOfEachHost() = demoTest {
        for (target in listOf(repository(GITHUB, gitHubPath), repository(GITLAB, gitLabPath), repository(AZURE, azurePath))) {
            val model = list(target)
            val all = model.runs()
            assertTrue(all.isNotEmpty())
            assertTrue(model.runs(RunFilter.FAILED).all { it.pipelineStatus == CodePipelineStatus.FAILED })
            assertTrue(model.runs(RunFilter.RUNNING).all { it.isLive })
            assertEquals(all.map { it.id }, model.runs(RunFilter.ALL).map { it.id })
        }
    }

    @Test
    fun aListOfABranchHasOnlyItsRuns() = demoTest {
        val model = list(repository(GITHUB, gitHubPath), RunScope(main))
        assertTrue(model.runs().all { it.branch == "main" })
        assertEquals(main, model.state.value.branch)
    }

    @Test
    fun aRunThatChangedElsewhereIsRenewedWithoutASign() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val model = list(target)
        val live = model.runs().first { it.isLive }
        assertNotNull(koin.get<CodeHosts>().ask(target) { pipelines.cancel(it, live) }.getOrNull())
        model.shown()
        assertFalse(model.state.value.list.isLoading)
        model.state.until { state ->
            state.list.items
                .orEmpty()
                .any { it.id == live.id && !it.isLive }
        }
    }

    @Test
    fun aFailedRunOpensItsFailedJobWithTheLog() = demoTest {
        val target = repository(GITHUB, failedPath)
        val failed = list(target).runs(RunFilter.FAILED).first()
        val model = run(target, failed.id)
        val state = model.state.until { state -> state.logs.values.any { it.value != null } }
        val open = assertNotNull(state.openJobId)
        assertTrue(open in state.logs)
        val job = state.jobs.value
            ?.stages
            .orEmpty()
            .flatMap { it.jobs }
            .first { it.job.id == open }
        model.toggleJob(job.job)
        assertNull(model.state.value.openJobId)
    }

    @Test
    fun restartingWhatFailedRunsOnce() = demoTest {
        val target = repository(GITHUB, failedPath)
        val failed = list(target).runs(RunFilter.FAILED).first()
        val connections = LostAnswers(koin.get(), pipelines = { real ->
            object : CodeHostPipelines by real {
                override suspend fun rerunFailedJobs(repository: CodeRepository, run: CodePipelineRun): Outcome<Unit> {
                    real.rerunFailedJobs(repository, run)
                    return lost
                }
            }
        })
        val model = run(target, failed.id, hosts = CodeHosts(connections, koin.get(), koin.get()))
        model.ready()
        model.answer(RunQuestion.RestartFailed)
        model.state.until { it.run.value?.isLive == true }
        model.isWriting.until { !it }
        assertNull(model.problem.value, "it runs again: the lost answer is no failure")
        assertEquals(1, tracker.count(AnalyticsAction.RESTART_FAILED_JOBS))
    }

    @Test
    fun restartingEverythingGoesOnWithTheNewRun() = demoTest {
        for (target in listOf(repository(GITLAB, gitLabPath), repository(AZURE, azurePath))) {
            val list = list(target)
            val over = list.runs().first { !it.isLive }
            val model = run(target, over.id)
            model.ready()
            model.answer(RunQuestion.RestartAll)
            val state = model.state.until { it.runId != over.id && it.run.value?.isLive == true }
            list.state.until { shown ->
                shown.list.items
                    .orEmpty()
                    .any { it.id == state.runId }
            }
        }
    }

    @Test
    fun aLiveRunIsCanceled() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val live = list(target).runs(RunFilter.RUNNING).first()
        val model = run(target, live.id)
        model.ready()
        model.answer(RunQuestion.Cancel)
        assertEquals(
            CodePipelineStatus.CANCELLED,
            model.state
                .until { it.run.value?.isLive == false }
                .run.value
                ?.pipelineStatus,
        )
    }

    @Test
    fun gitHubSaysWhatTheRunWaitsForAndTakesTheAnswer() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val live = list(target).runs(RunFilter.RUNNING).first()
        val model = run(target, live.id)
        val environment = model.state
            .until { it.deployments.isNotEmpty() }
            .deployments
            .single()
            .environmentName
        model.answer(RunQuestion.Decide(CodeDeploymentDecision.REJECTED, environment))
        val state = model.state.until { it.run.value?.isLive == false }
        assertEquals(CodePipelineStatus.FAILED, state.run.value?.pipelineStatus)
        assertTrue(state.deployments.isEmpty())
        assertEquals(1, tracker.count(AnalyticsAction.REVIEW_DEPLOYMENT))
    }

    @Test
    fun aJobOfGitLabSaysWhetherItNeedsAnApprovalOrAStart() = demoTest {
        val target = repository(GITLAB, gitLabPath)
        val id = list(target).runs().first { it.pipelineStatus == CodePipelineStatus.SUCCEEDED }.id
        val model = run(target, id)
        val jobs = model
            .ready()
            .jobs.value
            ?.stages
            .orEmpty()
            .flatMap { it.jobs }
            .map { it.job }
        val production = jobs.first { it.name == "deploy_production" }
        val testers = jobs.first { it.name == "notify_testers" }
        model.toggleJob(production)
        assertEquals(JobGate.APPROVAL, model.state.until { production.id in it.gates }.gates[production.id])
        model.toggleJob(testers)
        assertEquals(JobGate.START, model.state.until { testers.id in it.gates }.gates[testers.id])

        model.answer(RunQuestion.Decide(CodeDeploymentDecision.APPROVED, production.name, production))
        model.state.until { state -> state.run.value?.isLive == true && production.id !in state.gates }
        model.isWriting.until { !it }
        model.answer(RunQuestion.Play(testers))
        model.state.until { testers.id !in it.gates }
        model.isWriting.until { !it }
        assertNull(model.problem.value)
    }

    @Test
    fun aRequiredInputIsAskedForAndTheRunStartsOnce() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val list = list(target)
        val before = list.runs()
        val connections = LostAnswers(koin.get(), pipelines = { real ->
            object : CodeHostPipelines by real {
                override suspend fun dispatch(
                    repository: CodeRepository,
                    workflow: CodeWorkflow,
                    reference: CodeRef,
                    inputs: Map<String, String>,
                ): Outcome<CodePipelineRun?> {
                    real.dispatch(repository, workflow, reference, inputs)
                    return lost
                }
            }
        })
        val model = form(target, CodeHosts(connections, koin.get(), koin.get()))
        val version = model.state
            .until { it.inputs.isNotEmpty() }
            .inputs
            .first { it.input.isRequired }
        val started = mutableListOf<CodePipelineRun?>()
        model.start { run, _ -> started += run }
        assertEquals(setOf(version.input.name), model.state.until { it.wrong.isNotEmpty() }.wrong)
        version.value.setTextAndPlaceCursorAtEnd("3.3.0")
        model.state.until { it.wrong.isEmpty() && !it.isStarting }
        model.start { run, _ -> started += run }
        model.start { run, _ -> started += run }
        model.state.until { !it.isStarting }
        val run = assertNotNull(started.single())
        list.started(run, "Release")
        val after = list.state.until {
            it.list.items
                .orEmpty()
                .size == before.size + 1
        }
        assertEquals(
            run.id,
            after.list.items
                .orEmpty()
                .first()
                .id,
        )
    }

    @Test
    fun aTokenThatOnlyReadsIsExplainedInTheEnd() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val target = repository(GITHUB, gitHubPath)
        val live = list(target).runs(RunFilter.RUNNING).first()
        val model = run(target, live.id)
        model.ready()
        model.answer(RunQuestion.Cancel)
        assertEquals(CodeHostWrite.PIPELINES, model.missingPermission.until { it != null }?.write)
        model.closeMissingPermission()
        model.isWriting.until { !it }
        // The host said no once: the next time nothing is asked.
        model.ask(RunQuestion.Cancel)
        model.missingPermission.until { it != null }
        assertNull(model.state.value.question)
    }

    @Test
    fun aRunThatIsGoneSaysSo() = demoTest {
        val state = run(repository(GITHUB, gitHubPath), "1").state.until { !it.run.isLoading }
        assertNotNull(state.run.problem)
        assertNull(state.run.value)
    }
}
