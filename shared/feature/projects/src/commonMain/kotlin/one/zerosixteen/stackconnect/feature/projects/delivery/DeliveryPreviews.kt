package one.zerosixteen.stackconnect.feature.projects.delivery

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryApp
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStage
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageStatus
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStore
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStoreBuild
import one.zerosixteen.stackconnect.core.deliveries.DeliveryTarget
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val start = Instant.fromEpochSeconds(1_796_000_000)

private val repository = CodeRepository(
    host = CodeHostKind.GITHUB,
    externalId = "1",
    name = "amperia-ios",
    fullPath = "amperia/amperia-ios",
    visibility = CodeRepositoryVisibility.PRIVATE,
)

private val app = DeliveryApp(DeliveryStore.TEST_FLIGHT, "a", "1", "Amperia QA")

private fun previewDelivery(state: DeliveryState): Delivery {
    val isFailed = state == DeliveryState.FAILED
    val run = CodePipelineRun(
        id = "8119",
        name = "Deploy QA",
        branch = "deploy/qa/3.6.0",
        commitSha = "62415931",
        state = CodePipelineState.COMPLETED,
        conclusion = if (isFailed) CodePipelineConclusion.FAILED else CodePipelineConclusion.SUCCEEDED,
        rawStatus = "completed",
        startedAt = start,
        finishedAt = start + 21.minutes,
        title = "Bump version to 3.6.0",
        author = "Jordan Avery",
    )
    val ends = start + 21.minutes
    val build = DeliveryStoreBuild("b", app.key, "3.6.0", "2041", ends, ends, DeliveryStoreBuild.State.READY)
    val later = if (isFailed) DeliveryStageStatus.NOT_STARTED else DeliveryStageStatus.DONE
    return Delivery(
        id = "d",
        accountId = "h",
        repository = repository,
        run = run,
        apps = listOf(app),
        targets = if (isFailed) emptyList() else listOf(DeliveryTarget(app, build)),
        state = state,
        stages = listOf(
            DeliveryStage(DeliveryStageKind.PUSH, DeliveryStageStatus.DONE, start, start),
            DeliveryStage(DeliveryStageKind.CI, if (isFailed) DeliveryStageStatus.FAILED else DeliveryStageStatus.DONE, start, ends),
            DeliveryStage(DeliveryStageKind.UPLOAD, later, ends.takeIf { !isFailed }, ends.takeIf { !isFailed }),
            DeliveryStage(DeliveryStageKind.PROCESSING, later),
            DeliveryStage(DeliveryStageKind.READY, later),
        ),
        endedAt = ends,
    )
}

@Composable
private fun PreviewDelivery(state: DeliveryUiState) = PreviewTheme { DeliveryScreen(state, { start + 24.minutes }, DeliveryActions()) }

@StackScreenPreview
@Composable
private fun ReadyDeliveryPreview() = PreviewDelivery(
    DeliveryUiState(
        isLoading = false,
        previewDelivery(DeliveryState.READY),
        job = "Archive and upload to TestFlight",
        testers = TestFlightSummary(groupCount = 2, externalGroupCount = 1, testerCount = 18),
        links = listOf(DeliveryLink.TestFlight("a", "1", "42"), DeliveryLink.CodeHost(ProviderType.GITHUB, "https://github.com")),
    ),
)

@StackScreenPreview
@Composable
private fun FailedDeliveryPreview() = PreviewDelivery(DeliveryUiState(isLoading = false, previewDelivery(DeliveryState.FAILED)))

@StackPreview
@Composable
private fun MissingDeliveryPreview() = PreviewDelivery(DeliveryUiState(isLoading = false))
