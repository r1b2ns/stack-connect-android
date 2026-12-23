package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// The keys are stored, and the same as on iOS.

internal fun runKey(repositoryId: String, runId: String) = "$repositoryId|$runId"

/** One workflow on one branch: when it delivered once, its next runs are deliveries from their first minute. */
internal fun workflowKey(repositoryId: String, run: CodePipelineRun) =
    "$repositoryId|${run.workflowId ?: run.name ?: "pipeline"}.${run.branch ?: "-"}"

/** Only a delivery that reached a store teaches something. */
internal fun DeliveryMemory.remembering(delivery: Delivery, at: Instant): DeliveryMemory {
    if (delivery.targets.isEmpty()) return this
    val repositoryId = delivery.repositoryId
    return copy(
        matchedRuns = matchedRuns + (runKey(repositoryId, delivery.run.id) to at),
        matchedWorkflowBranches = matchedWorkflowBranches + (workflowKey(repositoryId, delivery.run) to at),
        matchedRepositories = matchedRepositories + (repositoryId to at),
        matchedApps = matchedApps + delivery.targets.associate { it.app.key to at },
    )
}

internal fun DeliveryMemory.pruned(now: Instant): DeliveryMemory {
    fun Map<String, Instant>.recent() = entries
        .filter { it.value >= now - MEMORY_AGE }
        .sortedWith(compareByDescending<Map.Entry<String, Instant>> { it.value }.thenByDescending { it.key })
        .take(MEMORY_SIZE)
        .associate { it.toPair() }
    return copy(
        matchedRuns = matchedRuns.recent(),
        matchedWorkflowBranches = matchedWorkflowBranches.recent(),
        matchedRepositories = matchedRepositories.recent(),
        matchedApps = matchedApps.recent(),
        endedDeliveries = endedDeliveries.recent(),
    )
}

private val MEMORY_AGE = 30.days
internal const val MEMORY_SIZE = 200
