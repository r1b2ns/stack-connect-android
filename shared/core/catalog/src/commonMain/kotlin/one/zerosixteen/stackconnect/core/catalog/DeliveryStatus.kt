package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStage
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageStatus
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStore
import one.zerosixteen.stackconnect.core.deliveries.DeliveryTarget
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.today_delivery_line_failed
import one.zerosixteen.stackconnect.core.resources.today_delivery_line_in_progress
import one.zerosixteen.stackconnect.core.resources.today_delivery_line_ready
import one.zerosixteen.stackconnect.core.resources.today_delivery_more_apps
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_ci
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_processing
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_progress
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_push
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_ready
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_upload
import one.zerosixteen.stackconnect.core.resources.today_delivery_state_failed
import one.zerosixteen.stackconnect.core.resources.today_delivery_state_processing
import one.zerosixteen.stackconnect.core.resources.today_delivery_state_ready
import one.zerosixteen.stackconnect.core.resources.today_delivery_state_running
import one.zerosixteen.stackconnect.core.resources.today_delivery_state_waiting
import one.zerosixteen.stackconnect.core.resources.today_delivery_status_current
import one.zerosixteen.stackconnect.core.resources.today_delivery_status_done
import one.zerosixteen.stackconnect.core.resources.today_delivery_status_failed
import one.zerosixteen.stackconnect.core.resources.today_delivery_status_not_started
import one.zerosixteen.stackconnect.core.resources.today_delivery_status_skipped
import one.zerosixteen.stackconnect.core.resources.today_delivery_store_several
import one.zerosixteen.stackconnect.core.resources.today_delivery_title_failed
import one.zerosixteen.stackconnect.core.resources.today_delivery_title_processing
import one.zerosixteen.stackconnect.core.resources.today_delivery_title_ready
import one.zerosixteen.stackconnect.core.resources.today_run_title_failed
import kotlin.time.Duration
import kotlin.time.Instant

/** `ios-release #20261209.3`, or what is known of it. */
fun CodePipelineRun.title(repository: CodeRepository): String {
    val workflow = name?.trim().orEmpty().ifEmpty { return repository.name }
    return runNumber?.ifEmpty { null }?.let { "$workflow #$it" } ?: workflow
}

/** `4:12`, or `1:02:05` from one hour on. */
fun Duration.asElapsed(): String = coerceAtLeast(Duration.ZERO).toComponents { hours, minutes, seconds, _ ->
    val rest = "${if (hours > 0) minutes.toString().padStart(2, '0') else minutes}:${seconds.toString().padStart(2, '0')}"
    if (hours > 0) "$hours:$rest" else rest
}

/**
 * What a delivery is called on its card, its screen and its notification. It has the words of the run until the build is
 * in a store.
 */
val Delivery.title: UiText
    get() = when (state) {
        DeliveryState.RUNNING, DeliveryState.WAITING_FOR_STORE -> {
            UiText.Plain(run.title(repository))
        }

        DeliveryState.PROCESSING -> {
            UiText.of(Res.string.today_delivery_title_processing, subject, DeliveryStore.TEST_FLIGHT.title)
        }

        DeliveryState.READY -> {
            UiText.of(Res.string.today_delivery_title_ready, subject, storeTitle)
        }

        DeliveryState.FAILED -> {
            if (isRunFailed) {
                UiText.of(Res.string.today_run_title_failed, run.title(repository))
            } else {
                UiText.of(Res.string.today_delivery_title_failed, subject)
            }
        }
    }

/** The first app with its version and how many more there are, the only linked app, or the repository. */
private val Delivery.subject: UiText
    get() {
        val first = targets.firstOrNull() ?: return UiText.Plain(apps.singleOrNull()?.name ?: repository.name)
        if (targets.size == 1) return UiText.Plain(first.title)
        return UiText.of(Res.string.today_delivery_more_apps, first.title, targets.size - 1)
    }

/** `Amperia QA 3.6.0 (2041)`. */
val DeliveryTarget.title: String get() = listOfNotNull(app.name, versionLabel).joinToString(" ")

/** Product names are never translated. */
val DeliveryStore.title: String
    get() = when (this) {
        DeliveryStore.TEST_FLIGHT -> "TestFlight"
        DeliveryStore.GOOGLE_PLAY -> "Google Play"
        DeliveryStore.APP_DISTRIBUTION -> "App Distribution"
    }

private val Delivery.storeTitle: UiText
    get() = store?.let { UiText.Plain(it.title) } ?: UiText.of(Res.string.today_delivery_store_several)

private val Delivery.isRunFailed: Boolean get() = run.pipelineStatus == CodePipelineStatus.FAILED

/** The CI run is what matters now, so the card shows the code host and not the app. */
val Delivery.isAboutTheRun: Boolean
    get() = when (state) {
        DeliveryState.RUNNING, DeliveryState.WAITING_FOR_STORE -> true
        DeliveryState.PROCESSING, DeliveryState.READY -> false
        DeliveryState.FAILED -> isRunFailed
    }

val DeliveryState.label: StatusLabel
    get() = when (this) {
        DeliveryState.RUNNING -> UiText.of(Res.string.today_delivery_state_running) with StatusTone.INFO
        DeliveryState.WAITING_FOR_STORE -> UiText.of(Res.string.today_delivery_state_waiting) with StatusTone.INFO
        DeliveryState.PROCESSING -> UiText.of(Res.string.today_delivery_state_processing) with StatusTone.WARNING
        DeliveryState.READY -> UiText.of(Res.string.today_delivery_state_ready) with StatusTone.SUCCESS
        DeliveryState.FAILED -> UiText.of(Res.string.today_delivery_state_failed) with StatusTone.ERROR
    }

val DeliveryStageKind.title: UiText
    get() = UiText.of(
        when (this) {
            DeliveryStageKind.PUSH -> Res.string.today_delivery_stage_push
            DeliveryStageKind.CI -> Res.string.today_delivery_stage_ci
            DeliveryStageKind.UPLOAD -> Res.string.today_delivery_stage_upload
            DeliveryStageKind.PROCESSING -> Res.string.today_delivery_stage_processing
            DeliveryStageKind.READY -> Res.string.today_delivery_stage_ready
        },
    )

val DeliveryStageStatus.text: UiText
    get() = UiText.of(
        when (this) {
            DeliveryStageStatus.DONE -> Res.string.today_delivery_status_done
            DeliveryStageStatus.CURRENT -> Res.string.today_delivery_status_current
            DeliveryStageStatus.FAILED -> Res.string.today_delivery_status_failed
            DeliveryStageStatus.NOT_STARTED -> Res.string.today_delivery_status_not_started
            DeliveryStageStatus.SKIPPED -> Res.string.today_delivery_status_skipped
        },
    )

/** How a stage is drawn, in the strip and in the timeline. */
val DeliveryStageStatus.runState: RunState
    get() = when (this) {
        DeliveryStageStatus.DONE -> RunState.PASSED
        DeliveryStageStatus.CURRENT -> RunState.RUNNING
        DeliveryStageStatus.FAILED -> RunState.FAILED
        DeliveryStageStatus.NOT_STARTED -> RunState.NOT_RUN
        DeliveryStageStatus.SKIPPED -> RunState.SKIPPED
    }

private val Delivery.shownStage: DeliveryStage get() = currentStage ?: stage(DeliveryStageKind.CI)

/** `CI, stage 2 of 5`: what the strip of stages says in words. */
val Delivery.progressText: UiText
    get() = shownStage.let {
        UiText.of(Res.string.today_delivery_stage_progress, it.kind.title, stages.indexOf(it) + 1, stages.size)
    }

/** `CI for 4:12`, `Ready after 18:40`, `Failed at CI`. */
fun Delivery.stageLine(now: Instant): UiText = when (state) {
    DeliveryState.READY -> UiText.of(Res.string.today_delivery_line_ready, totalDuration(now).asElapsed())

    DeliveryState.FAILED -> UiText.of(Res.string.today_delivery_line_failed, shownStage.kind.title)

    else -> UiText.of(
        Res.string.today_delivery_line_in_progress,
        shownStage.kind.title,
        (now - (shownStage.startedAt ?: startedAt)).asElapsed(),
    )
}
