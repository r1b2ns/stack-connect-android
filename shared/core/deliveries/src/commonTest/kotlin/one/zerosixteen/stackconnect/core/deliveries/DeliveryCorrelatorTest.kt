package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import one.zerosixteen.stackconnect.core.model.id
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class DeliveryCorrelatorTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val repository = repository("acme/lumen-ios")
    private val app = DeliveryApp(DeliveryStore.TEST_FLIGHT, "asc", "1", "Lumen")
    private val playApp = DeliveryApp(DeliveryStore.GOOGLE_PLAY, "play", "com.acme.lumen", "Lumen")

    private fun ago(minutes: Int) = now - minutes.minutes

    private fun run(
        id: String,
        startedAgo: Int,
        finishedAgo: Int? = null,
        conclusion: CodePipelineConclusion? = CodePipelineConclusion.SUCCEEDED.takeIf { finishedAgo != null },
        branch: String = "deploy/qa",
    ) = CodePipelineRun(
        id = id,
        name = "Deploy",
        branch = branch,
        state = if (finishedAgo == null) CodePipelineState.RUNNING else CodePipelineState.COMPLETED,
        conclusion = conclusion,
        rawStatus = "",
        startedAt = ago(startedAgo),
        finishedAt = finishedAgo?.let(::ago),
    )

    private fun build(
        id: String,
        minutesAgo: Int,
        state: DeliveryStoreBuild.State = DeliveryStoreBuild.State.READY,
        app: DeliveryApp = this.app,
        seenMissingAgo: Int = minutesAgo,
        processedAgo: Int? = null,
    ) = DeliveryStoreBuild(
        id,
        app.key,
        "1.0",
        id,
        ago(seenMissingAgo),
        ago(minutesAgo),
        state,
        processedAgo?.let(::ago),
    )

    private fun deliveries(
        vararg runs: CodePipelineRun,
        builds: List<DeliveryStoreBuild> = emptyList(),
        memory: DeliveryMemory = DeliveryMemory(),
        events: List<CodeActivityEvent> = emptyList(),
        apps: List<DeliveryApp> = listOf(app, playApp),
    ) = DeliveryCorrelator.deliveries(
        DeliveryInput(
            listOf(DeliveryRepositoryRuns("code", repository, runs.toList(), events)),
            mapOf(repository.id to apps),
            builds.groupBy { it.appKey },
            memory,
            now,
        ),
    )

    private fun Delivery.statuses() = stages.map { it.status }

    @Test
    fun aRunOnADeliveryBranchIsOneFromItsFirstMinute() {
        val delivery = deliveries(run("1", 5)).single()
        assertEquals(DeliveryState.RUNNING, delivery.state)
        assertEquals("code.github:acme/lumen-ios.1", delivery.id)
        assertEquals(DeliveryStageKind.CI, delivery.currentStage?.kind)
        assertNull(delivery.endedAt)
        assertEquals(5.minutes, delivery.totalDuration(now))
        assertNull(delivery.store, "It could go to two stores")
    }

    @Test
    fun otherBranchesNeedTheMemory() {
        val main = run("1", 20, 5, branch = "main")
        val feature = run("2", 20, 5, branch = "feature/x")
        assertTrue(deliveries(main, feature).isEmpty())
        assertTrue(deliveries(run("3", 9, branch = "deploy/")).isEmpty(), "Nothing after the slash")

        val knows = DeliveryMemory(matchedRepositories = mapOf(repository.id to now))
        assertTrue(deliveries(main, feature, memory = knows).isEmpty(), "The main branch only counts with a build")
        assertEquals(listOf("1"), deliveries(main, feature, memory = knows, builds = listOf(build("b", 4))).map { it.run.id })

        val workflow = DeliveryMemory(matchedWorkflowBranches = mapOf("${repository.id}|Deploy.feature/x" to now))
        assertEquals(DeliveryState.WAITING_FOR_STORE, deliveries(feature, memory = workflow).single().state)
    }

    @Test
    fun aCanceledRunIsNeverOne() {
        assertTrue(deliveries(run("1", 20, 5, CodePipelineConclusion.CANCELLED), run("2", 20, 5, CodePipelineConclusion.SKIPPED)).isEmpty())
    }

    @Test
    fun theStoreHasHalfAnHourToShowTheBuild() {
        val waiting = deliveries(run("1", 60, 29)).single()
        assertEquals(DeliveryState.WAITING_FOR_STORE, waiting.state)
        assertEquals(DeliveryStageStatus.CURRENT, waiting.stage(DeliveryStageKind.UPLOAD).status)
        assertTrue(deliveries(run("1", 60, 31)).isEmpty())
        assertEquals(1, deliveries(run("1", 90, 60), builds = listOf(build("b", 30))).size)
        assertTrue(deliveries(run("1", 90, 60), builds = listOf(build("b", 29))).isEmpty())
        assertTrue(deliveries(run("1", 90, 60), builds = listOf(build("b", 91))).isEmpty(), "Older than the run")
    }

    @Test
    fun aBuildIsOfTheRunThatStartedLast() {
        val found = deliveries(run("1", 60, 20), run("2", 40, 15), builds = listOf(build("b", 10)))
        assertEquals(listOf(DeliveryState.READY, DeliveryState.WAITING_FOR_STORE), found.map { it.state })
        assertEquals(listOf("2", "1"), found.map { it.run.id })
    }

    @Test
    fun aRunHasTheLatestBuildOfEachApp() {
        val builds = listOf(build("41", 18), build("42", 12), build("9", 10, app = playApp, seenMissingAgo = 50))
        val delivery = deliveries(run("1", 40, 15), builds = builds).single()
        assertEquals(setOf("42", "9"), delivery.targets.map { it.build.id }.toSet())
        assertNull(delivery.store)
        assertEquals("1.0 (42)", delivery.targets.first { it.app == app }.versionLabel)
        assertEquals(ago(12), delivery.stage(DeliveryStageKind.UPLOAD).startedAt)
    }

    @Test
    fun appleProcessesABuildAndGoogleDoesNot() {
        val processing = deliveries(run("1", 40, 15), builds = listOf(build("b", 14, DeliveryStoreBuild.State.PROCESSING))).single()
        assertEquals(DeliveryState.PROCESSING, processing.state)
        assertEquals(DeliveryStageKind.PROCESSING, processing.currentStage?.kind)

        val ready = deliveries(run("1", 40, 15), builds = listOf(build("b", 14, processedAgo = 3))).single()
        assertEquals(ago(3), ready.endedAt)
        assertEquals(ago(3), ready.stage(DeliveryStageKind.PROCESSING).endedAt)
        assertEquals("today.delivery.${ready.id}.ready", ready.cardId)

        val play = deliveries(run("1", 40, 15), builds = listOf(build("b", 14, app = playApp))).single()
        assertEquals(DeliveryStageStatus.SKIPPED, play.stage(DeliveryStageKind.PROCESSING).status)
        assertEquals(DeliveryStore.GOOGLE_PLAY, play.store)
    }

    @Test
    fun whatFailedStopsTheRest() {
        val ci = deliveries(run("1", 40, 15, CodePipelineConclusion.FAILED)).single()
        assertEquals(DeliveryState.FAILED, ci.state)
        assertEquals(
            listOf(DeliveryStageStatus.DONE, DeliveryStageStatus.FAILED) + List(3) { DeliveryStageStatus.NOT_STARTED },
            ci.statuses(),
        )
        assertEquals(ago(15), ci.endedAt)

        val apple = deliveries(
            run("1", 40, 15),
            builds = listOf(build("b", 14, DeliveryStoreBuild.State.FAILED, processedAgo = 2)),
        ).single()
        assertEquals(DeliveryStageKind.PROCESSING, apple.currentStage?.kind)
        assertEquals(ago(2), apple.endedAt)
        assertFalse(apple.state.isInProgress)
    }

    @Test
    fun theLastPushOfTheHourStartsIt() {
        fun push(id: String, minutesAgo: Int, ref: String = "deploy/qa") =
            CodeActivityEvent(id, CodeActivityKind.PUSH, ref = ref, date = ago(minutesAgo))
        val events = listOf(push("1", 30), push("2", 25), push("3", 22, "main"), push("4", 81), push("5", 10))
        assertEquals(25.minutes, deliveries(run("1", 20), events = events).single().totalDuration(now))
        assertEquals(20.minutes, deliveries(run("1", 20), events = events.takeLast(2)).single().totalDuration(now))
    }
}

internal fun repository(path: String, name: String = path.substringAfterLast('/')) =
    CodeRepository(CodeHostKind.GITHUB, path, path, name, visibility = CodeRepositoryVisibility.PRIVATE)
