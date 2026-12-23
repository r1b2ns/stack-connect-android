package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryApp
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStage
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageStatus
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStore
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStoreBuild
import one.zerosixteen.stackconnect.core.deliveries.DeliveryTarget
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.today_delivery_line_in_progress
import one.zerosixteen.stackconnect.core.resources.today_delivery_more_apps
import one.zerosixteen.stackconnect.core.resources.today_delivery_title_failed
import one.zerosixteen.stackconnect.core.resources.today_delivery_title_ready
import one.zerosixteen.stackconnect.core.resources.today_run_title_failed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DeliveryStatusTest {
    private val start = Instant.parse("2026-01-10T10:00:00Z")
    private val repository = CodeRepository(
        host = CodeHostKind.GITHUB,
        externalId = "1",
        name = "trailhead-ios",
        fullPath = "northwind/trailhead-ios",
        visibility = CodeRepositoryVisibility.PRIVATE,
    )
    private val app = DeliveryApp(DeliveryStore.TEST_FLIGHT, "a", "1", "Trailhead")

    private fun target(name: String) = DeliveryTarget(
        app.copy(name = name),
        DeliveryStoreBuild("b", app.key, "2.6.0", "42", start, start, DeliveryStoreBuild.State.READY),
    )

    private fun delivery(
        state: DeliveryState,
        targets: List<DeliveryTarget> = emptyList(),
        conclusion: CodePipelineConclusion? = null,
        name: String? = "Deploy",
    ) = Delivery(
        id = "a.r.1",
        accountId = "a",
        repository = repository,
        run = CodePipelineRun(
            id = "1",
            name = name,
            runNumber = "8123",
            rawStatus = "",
            state = if (conclusion == null) CodePipelineState.RUNNING else CodePipelineState.COMPLETED,
            conclusion = conclusion,
            startedAt = start,
        ),
        apps = listOf(app),
        targets = targets,
        state = state,
        stages = DeliveryStageKind.entries.map { kind ->
            val status = if (kind == DeliveryStageKind.CI) DeliveryStageStatus.CURRENT else DeliveryStageStatus.NOT_STARTED
            DeliveryStage(kind, status, start.takeIf { kind == DeliveryStageKind.CI })
        },
    )

    @Test
    fun `the time is in minutes and seconds until it passes one hour`() {
        assertEquals("0:00", (-5).seconds.asElapsed())
        assertEquals("4:12", (4.minutes + 12.seconds).asElapsed())
        assertEquals("1:02:05", (1.hours + 2.minutes + 5.seconds).asElapsed())
    }

    @Test
    fun `while CI runs the title is the run`() {
        assertEquals(UiText.Plain("Deploy #8123"), delivery(DeliveryState.RUNNING).title)
        assertEquals(UiText.Plain("trailhead-ios"), delivery(DeliveryState.RUNNING, name = " ").title)
    }

    @Test
    fun `a ready build is named with its version, its store and how many more there are`() {
        assertEquals(
            UiText.of(Res.string.today_delivery_title_ready, UiText.Plain("Trailhead 2.6.0 (42)"), UiText.Plain("TestFlight")),
            delivery(DeliveryState.READY, listOf(target("Trailhead"))).title,
        )
        assertEquals(
            UiText.of(
                Res.string.today_delivery_title_ready,
                UiText.of(Res.string.today_delivery_more_apps, "Trailhead 2.6.0 (42)", 1),
                UiText.Plain("TestFlight"),
            ),
            delivery(DeliveryState.READY, listOf(target("Trailhead"), target("Trailhead QA"))).title,
        )
    }

    @Test
    fun `a failure says whether the run or the store failed`() {
        assertEquals(
            UiText.of(Res.string.today_run_title_failed, "Deploy #8123"),
            delivery(DeliveryState.FAILED, conclusion = CodePipelineConclusion.FAILED).title,
        )
        assertEquals(
            UiText.of(Res.string.today_delivery_title_failed, UiText.Plain("Trailhead 2.6.0 (42)")),
            delivery(DeliveryState.FAILED, listOf(target("Trailhead")), CodePipelineConclusion.SUCCEEDED).title,
        )
    }

    @Test
    fun `the line counts from the start of the stage`() {
        assertEquals(
            UiText.of(Res.string.today_delivery_line_in_progress, DeliveryStageKind.CI.title, "4:12"),
            delivery(DeliveryState.RUNNING).stageLine(start + 4.minutes + 12.seconds),
        )
    }
}
