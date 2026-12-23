package one.zerosixteen.stackconnect.core.push.live

import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.catalog.asElapsed
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.messages.child
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.channel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_push_joined
import one.zerosixteen.stackconnect.core.resources.canceled
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.finished
import one.zerosixteen.stackconnect.core.resources.passed
import one.zerosixteen.stackconnect.core.resources.queued
import one.zerosixteen.stackconnect.core.resources.running
import one.zerosixteen.stackconnect.core.resources.step_of
import one.zerosixteen.stackconnect.core.resources.widget_approving
import one.zerosixteen.stackconnect.core.resources.widget_open_the_app_to_refresh
import one.zerosixteen.stackconnect.core.resources.widget_rejecting
import one.zerosixteen.stackconnect.core.resources.widget_waiting_for_approval
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Instant

/** Draws a CI run from the last message about it. */
internal class RunPresentation(private val facts: RunFacts, private val state: RunState) {
    /** @param submitting the answer being sent, instead of the buttons */
    fun notification(key: String, isStale: Boolean, submitting: CodeDeploymentDecision?, now: Instant): LiveNotification {
        val phase = state.phase
        val isOld = isStale && !phase.isFinal
        val host = CodeHostKind.fromRaw(facts.host)
        return LiveNotification(
            key = key,
            channel = PushChannel.LIVE_RUNS,
            icon = phase.icon,
            tone = phase.tone,
            title = UiText.Plain(facts.title),
            status = when {
                isOld -> UiText.of(Res.string.widget_open_the_app_to_refresh)
                submitting != null && phase == RunPhase.WAITING_FOR_APPROVAL -> submitting.progressText
                else -> joined(listOf(UiText.of(phase.title)) + statusNames().map(UiText::Plain) + listOfNotNull(duration()))
            },
            details = if (isOld) emptyList() else listOfNotNull(place(), facts.triggerLine?.let(UiText::Plain)),
            chip = UiText.of(phase.title),
            subText = UiText.Plain(listOf(host.displayName, facts.repositoryName).filter { it.isNotEmpty() }.joinToString(SEPARATOR)),
            segments = segments(),
            progress = progress(now),
            since = state.startedAt?.takeIf { !phase.isFinal && !isOld },
            isFinal = phase.isFinal,
            link = link(),
            image = NotificationImage.Host(facts.host),
            approval = approval(key).takeIf { phase == RunPhase.WAITING_FOR_APPROVAL && !isOld && submitting == null },
        )
    }

    /** The stage and the job, once: a job can be named like its stage. */
    private fun statusNames(): List<String> {
        if (state.phase.isFinal) return emptyList()
        val names = listOfNotNull(state.currentStage, state.currentJob).distinct()
        return names.ifEmpty { listOfNotNull(state.currentStep) }
    }

    private fun duration(): UiText? {
        val started = state.startedAt ?: return null
        val finished = state.finishedAt?.takeIf { state.phase.isFinal && it >= started } ?: return null
        return UiText.Plain((finished - started).asElapsed())
    }

    /** "Test, step 2 of 4": the strip has no names on Android. */
    private fun place(): UiText? {
        val index = state.stages.indexOfFirst { it.isHighlighted }
        // Azure DevOps does not say how many come: the strip ends with "…".
        val isOpen = state.stages.lastOrNull()?.title == MORE
        if (index < 0 || isOpen || state.phase.isFinal) return null
        return UiText.of(Res.string.step_of, state.stages[index].title, index + 1, state.stages.size)
    }

    private fun segments(): List<LiveSegment> =
        state.stages.map { LiveSegment(it.tone, it.isHighlighted) }.ifEmpty { listOf(LiveSegment(state.phase.tone)) }

    private fun progress(now: Instant): Double? {
        if (state.phase.isFinal) return 1.0
        val stages = state.stages
        if (stages.isNotEmpty()) {
            val done = stages.count { it.tone == LiveTone.DONE || it.tone == LiveTone.FAILED }
            val active = if (stages.any { it.isActive }) HALF else 0.0
            return ((done + active) / stages.size).coerceIn(0.0, 1.0)
        }
        val started = state.startedAt
        val end = state.expectedEndAt
        if (started != null && end != null && end > started) {
            return ((now - started) / (end - started)).coerceIn(0.0, MOST_WITHOUT_AN_END)
        }
        return state.completedFraction?.coerceIn(0.0, 1.0)
    }

    private fun link(): String = facts.deepLink?.takeIf { DeepLink.parse(it) != null }
        ?: DeepLink.PipelineRun(facts.accountId, facts.repositoryId, facts.runId).url

    private fun approval(key: String): ApprovalRequest? {
        val base = ApprovalRequest(
            facts.accountId,
            facts.repositoryId,
            AnalyticsDeploymentReviewSource.LIVE_ACTIVITY,
            tag = key,
            runId = facts.runId,
        )
        return when (base.host) {
            CodeHostKind.GITHUB -> base
            CodeHostKind.GITLAB -> base.copy(jobId = state.approvalJobId)
            CodeHostKind.AZURE_DEV_OPS -> state.approvalJobId?.let { base.copy(approvalId = it) }
            CodeHostKind.UNKNOWN -> null
        }
    }

    companion object {
        private const val SEPARATOR = " · "
        private const val MORE = "…"
        private const val HALF = 0.5

        /** An estimate never says that it is over. */
        private const val MOST_WITHOUT_AN_END = 0.95

        fun of(payload: JsonObject): RunPresentation? {
            val facts = RunFacts.of(payload, "attributes") ?: return null
            return RunPresentation(facts, RunState.of(payload.child("state") ?: return null))
        }
    }
}

/** Texts with a dot between them, in any language. */
internal fun joined(texts: List<UiText>): UiText = texts.reduce { all, next -> UiText.of(Res.string.android_push_joined, all, next) }

private val CodeDeploymentDecision.progressText: UiText
    get() = UiText.of(if (this == CodeDeploymentDecision.APPROVED) Res.string.widget_approving else Res.string.widget_rejecting)

private val RunPhase.title: StringResource
    get() = when (this) {
        RunPhase.QUEUED -> Res.string.queued
        RunPhase.RUNNING -> Res.string.running
        RunPhase.WAITING_FOR_APPROVAL -> Res.string.widget_waiting_for_approval
        RunPhase.SUCCEEDED -> Res.string.passed
        RunPhase.FAILED -> Res.string.failed_031a
        RunPhase.CANCELLED -> Res.string.canceled
        RunPhase.FINISHED -> Res.string.finished
    }

private val RunPhase.icon: LiveIcon
    get() = when (this) {
        RunPhase.QUEUED -> LiveIcon.QUEUED
        RunPhase.RUNNING -> LiveIcon.RUNNING
        RunPhase.WAITING_FOR_APPROVAL -> LiveIcon.WAITING
        RunPhase.SUCCEEDED -> LiveIcon.PASSED
        RunPhase.FAILED -> LiveIcon.FAILED
        RunPhase.CANCELLED, RunPhase.FINISHED -> LiveIcon.STOPPED
    }

private val RunPhase.tone: LiveTone
    get() = when (this) {
        RunPhase.RUNNING -> LiveTone.RUNNING
        RunPhase.WAITING_FOR_APPROVAL -> LiveTone.ATTENTION
        RunPhase.SUCCEEDED -> LiveTone.DONE
        RunPhase.FAILED -> LiveTone.FAILED
        RunPhase.QUEUED, RunPhase.CANCELLED, RunPhase.FINISHED -> LiveTone.PENDING
    }
