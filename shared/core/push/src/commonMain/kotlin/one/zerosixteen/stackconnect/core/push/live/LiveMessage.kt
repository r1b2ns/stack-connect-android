package one.zerosixteen.stackconnect.core.push.live

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.push.messages.child
import one.zerosixteen.stackconnect.core.push.messages.isTrue
import one.zerosixteen.stackconnect.core.push.messages.long
import one.zerosixteen.stackconnect.core.push.messages.number
import one.zerosixteen.stackconnect.core.push.messages.text
import kotlin.time.Instant

/** Something followed until its end. Each message says all of it, so the last one is enough to draw it. */
internal class LiveMessage(
    /** One notification for each. */
    val key: String,
    /** Grows with each message of a key: Firebase does not keep the order. */
    val seq: Long,
    /** A run started again counts from the start, with a higher attempt. */
    val attempt: Int,
    val isEnd: Boolean,
    /** Take the notification away, instead of leaving how it ended. */
    val dismisses: Boolean,
    /** Without news by then, what it says may no longer hold. */
    val staleAt: Instant?,
) {
    companion object {
        fun of(payload: JsonObject): LiveMessage? {
            val event = payload.text("event")?.takeIf { it in events } ?: return null
            return LiveMessage(
                key = payload.text("key") ?: return null,
                seq = payload.long("seq") ?: return null,
                attempt = payload.long("attempt")?.toInt() ?: 1,
                isEnd = event == "end",
                dismisses = payload.isTrue("dismiss"),
                staleAt = payload.instant("staleAt"),
            )
        }

        private val events = setOf("start", "update", "end")
    }
}

/** Unix seconds. */
internal fun JsonObject.instant(name: String): Instant? = long(name)?.let(Instant::fromEpochSeconds)

enum class LiveTone { DONE, RUNNING, FAILED, ATTENTION, PENDING }

/** One stage of the strip. */
data class LiveStage(val title: String, val tone: LiveTone, val isHighlighted: Boolean, val isActive: Boolean)

enum class RunPhase(val isFinal: Boolean = false) {
    QUEUED,
    RUNNING,
    WAITING_FOR_APPROVAL,
    SUCCEEDED(true),
    FAILED(true),
    CANCELLED(true),
    FINISHED(true),
}

/** Where a CI run stands. */
internal class RunState(
    val phase: RunPhase,
    val stages: List<LiveStage>,
    val currentStage: String?,
    val currentJob: String?,
    val currentStep: String?,
    val completedFraction: Double?,
    val startedAt: Instant?,
    val expectedEndAt: Instant?,
    val finishedAt: Instant?,
    /** What GitLab and Azure DevOps need to approve. */
    val approvalJobId: String?,
) {
    companion object {
        fun of(state: JsonObject) = RunState(
            phase = phases[state.text("phase")] ?: RunPhase.RUNNING,
            stages = (state["stages"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().map(::stage),
            currentStage = state.text("currentStage"),
            currentJob = state.text("currentJob"),
            currentStep = state.text("currentStep"),
            completedFraction = state.number("completedFraction"),
            startedAt = state.instant("startedAt"),
            expectedEndAt = state.instant("expectedEndAt"),
            finishedAt = state.instant("finishedAt"),
            approvalJobId = state.text("approvalJobId"),
        )

        private fun stage(json: JsonObject) = LiveStage(
            title = json.text("title").orEmpty(),
            tone = LiveTone.entries.find { it.name.equals(json.text("tone"), ignoreCase = true) } ?: LiveTone.PENDING,
            isHighlighted = json.isTrue("isHighlighted"),
            isActive = json.isTrue("isActive"),
        )

        private val phases = mapOf(
            "queued" to RunPhase.QUEUED,
            "running" to RunPhase.RUNNING,
            "waitingForApproval" to RunPhase.WAITING_FOR_APPROVAL,
            "succeeded" to RunPhase.SUCCEEDED,
            "failed" to RunPhase.FAILED,
            "cancelled" to RunPhase.CANCELLED,
            "finished" to RunPhase.FINISHED,
        )
    }
}

/** What never changes in a run. */
internal class RunFacts(
    val accountId: String,
    val repositoryId: String,
    val runId: String,
    val host: String,
    val repositoryName: String,
    val title: String,
    val triggerLine: String?,
    val deepLink: String?,
) {
    companion object {
        fun of(attributes: JsonObject): RunFacts? {
            val repositoryId = attributes.text("repositoryId") ?: return null
            val name = attributes.text("repositoryName").orEmpty()
            return RunFacts(
                accountId = attributes.text("accountId") ?: return null,
                repositoryId = repositoryId,
                runId = attributes.text("runId") ?: return null,
                host = attributes.text("host") ?: repositoryId.substringBefore(':'),
                repositoryName = attributes.text("repositoryShortName") ?: name,
                title = attributes.text("title") ?: attributes.text("workflowName") ?: name,
                triggerLine = attributes.text("triggerLine"),
                deepLink = attributes.text("deepLink"),
            )
        }

        fun of(payload: JsonObject, name: String): RunFacts? = payload.child(name)?.let(::of)
    }
}
