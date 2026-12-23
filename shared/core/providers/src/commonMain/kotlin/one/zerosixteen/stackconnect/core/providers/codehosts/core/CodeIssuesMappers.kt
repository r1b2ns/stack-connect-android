package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueCloseReason
import one.zerosixteen.stackconnect.core.model.CodeIssueComment
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueReference
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.model.CodeTaskProgress
import one.zerosixteen.stackconnect.core.model.CodeWorkItemFields
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeIssue as CoreCodeIssue
import io.github.r1b2ns.stackcore.CodeIssueCloseReason as CoreCodeIssueCloseReason
import io.github.r1b2ns.stackcore.CodeIssueComment as CoreCodeIssueComment
import io.github.r1b2ns.stackcore.CodeIssueDraft as CoreCodeIssueDraft
import io.github.r1b2ns.stackcore.CodeIssueEdit as CoreCodeIssueEdit
import io.github.r1b2ns.stackcore.CodeIssueFilter as CoreCodeIssueFilter
import io.github.r1b2ns.stackcore.CodeIssueReference as CoreCodeIssueReference
import io.github.r1b2ns.stackcore.CodeIssueState as CoreCodeIssueState
import io.github.r1b2ns.stackcore.CodeLabel as CoreCodeLabel
import io.github.r1b2ns.stackcore.CodeTaskListSegment as CoreCodeTaskListSegment
import io.github.r1b2ns.stackcore.CodeTaskProgress as CoreCodeTaskProgress
import io.github.r1b2ns.stackcore.CodeWorkItemFields as CoreCodeWorkItemFields

fun CoreCodeLabel.toModel() = CodeLabel(name, colorHex)

fun CodeLabel.toCore() = CoreCodeLabel(name, colorHex)

fun CoreCodeIssueState.toModel(): CodeIssueState = when (this) {
    CoreCodeIssueState.OPEN -> CodeIssueState.OPEN
    CoreCodeIssueState.CLOSED -> CodeIssueState.CLOSED
}

fun CodeIssueState.toCore(): CoreCodeIssueState = when (this) {
    CodeIssueState.OPEN -> CoreCodeIssueState.OPEN
    CodeIssueState.CLOSED -> CoreCodeIssueState.CLOSED
}

fun CoreCodeIssueCloseReason.toModel(): CodeIssueCloseReason = when (this) {
    CoreCodeIssueCloseReason.COMPLETED -> CodeIssueCloseReason.COMPLETED
    CoreCodeIssueCloseReason.NOT_PLANNED -> CodeIssueCloseReason.NOT_PLANNED
    CoreCodeIssueCloseReason.DUPLICATE -> CodeIssueCloseReason.DUPLICATE
}

fun CodeIssueCloseReason.toCore(): CoreCodeIssueCloseReason = when (this) {
    CodeIssueCloseReason.COMPLETED -> CoreCodeIssueCloseReason.COMPLETED
    CodeIssueCloseReason.NOT_PLANNED -> CoreCodeIssueCloseReason.NOT_PLANNED
    CodeIssueCloseReason.DUPLICATE -> CoreCodeIssueCloseReason.DUPLICATE
}

fun CoreCodeTaskProgress.toModel() = CodeTaskProgress(completed.toInt(), total.toInt())

fun CodeTaskProgress.toCore() = CoreCodeTaskProgress(completed.toUInt(), total.toUInt())

fun CoreCodeWorkItemFields.toModel() = CodeWorkItemFields(
    itemType = itemType,
    processState = processState,
    areaPath = areaPath,
    iterationPath = iterationPath,
)

fun CodeWorkItemFields.toCore() = CoreCodeWorkItemFields(
    itemType = itemType,
    processState = processState,
    areaPath = areaPath,
    iterationPath = iterationPath,
)

fun CoreCodeIssueReference.toModel() = CodeIssueReference(
    number = number.toInt(),
    title = title,
    state = state.toModel(),
    webUrl = webUrl,
)

fun CodeIssueReference.toCore() = CoreCodeIssueReference(
    number = number.toLong(),
    title = title,
    state = state.toCore(),
    webUrl = webUrl,
)

fun CoreCodeIssue.toModel() = CodeIssue(
    number = number.toInt(),
    title = title,
    state = state.toModel(),
    closeReason = closeReason?.toModel(),
    author = author,
    labels = labels.map { it.toModel() },
    assignees = assignees,
    createdAt = createdAtMs?.let { Instant.fromEpochMilliseconds(it) },
    updatedAt = updatedAtMs?.let { Instant.fromEpochMilliseconds(it) },
    closedAt = closedAtMs?.let { Instant.fromEpochMilliseconds(it) },
    commentCount = commentCount?.toInt(),
    body = body,
    taskProgress = taskProgress?.toModel(),
    subIssues = subIssues.map { it.toModel() },
    subIssueProgress = subIssueProgress?.toModel(),
    webUrl = webUrl,
    workItem = workItem?.toModel(),
)

fun CodeIssue.toCore() = CoreCodeIssue(
    number = number.toLong(),
    title = title,
    state = state.toCore(),
    closeReason = closeReason?.toCore(),
    author = author,
    labels = labels.map { it.toCore() },
    assignees = assignees,
    createdAtMs = createdAt?.toEpochMilliseconds(),
    updatedAtMs = updatedAt?.toEpochMilliseconds(),
    closedAtMs = closedAt?.toEpochMilliseconds(),
    commentCount = commentCount?.toUInt(),
    body = body,
    taskProgress = taskProgress?.toCore(),
    subIssues = subIssues.map { it.toCore() },
    subIssueProgress = subIssueProgress?.toCore(),
    webUrl = webUrl,
    workItem = workItem?.toCore(),
)

fun CoreCodeIssueFilter.toModel(): CodeIssueFilter = when (this) {
    CoreCodeIssueFilter.OPEN -> CodeIssueFilter.OPEN
    CoreCodeIssueFilter.ASSIGNED_TO_ME -> CodeIssueFilter.ASSIGNED_TO_ME
    CoreCodeIssueFilter.MINE -> CodeIssueFilter.MINE
    CoreCodeIssueFilter.CLOSED -> CodeIssueFilter.CLOSED
    CoreCodeIssueFilter.ACTIVE -> CodeIssueFilter.ACTIVE
    CoreCodeIssueFilter.NEW -> CodeIssueFilter.NEW
    CoreCodeIssueFilter.RESOLVED -> CodeIssueFilter.RESOLVED
}

fun CodeIssueFilter.toCore(): CoreCodeIssueFilter = when (this) {
    CodeIssueFilter.OPEN -> CoreCodeIssueFilter.OPEN
    CodeIssueFilter.ASSIGNED_TO_ME -> CoreCodeIssueFilter.ASSIGNED_TO_ME
    CodeIssueFilter.MINE -> CoreCodeIssueFilter.MINE
    CodeIssueFilter.CLOSED -> CoreCodeIssueFilter.CLOSED
    CodeIssueFilter.ACTIVE -> CoreCodeIssueFilter.ACTIVE
    CodeIssueFilter.NEW -> CoreCodeIssueFilter.NEW
    CodeIssueFilter.RESOLVED -> CoreCodeIssueFilter.RESOLVED
}

fun CoreCodeIssueComment.toModel() = CodeIssueComment(
    id = id,
    author = author,
    body = body,
    createdAt = createdAtMs?.let { Instant.fromEpochMilliseconds(it) },
    webUrl = webUrl,
)

fun CodeIssueDraft.toCore() = CoreCodeIssueDraft(
    title = title,
    body = body,
    labels = labels,
    assignees = assignees,
    workItemType = workItemType,
)

fun CodeIssueEdit.toCore() = CoreCodeIssueEdit(
    title = title,
    body = body,
    labels = labels,
    assignees = assignees,
    state = state?.toCore(),
    closeReason = closeReason?.toCore(),
)

fun CoreCodeTaskListSegment.toModel(): CodeTaskListSegment = when (this) {
    is CoreCodeTaskListSegment.Markdown -> CodeTaskListSegment.Markdown(text)
    is CoreCodeTaskListSegment.Task -> CodeTaskListSegment.Task(index.toInt(), text, isDone, depth.toInt())
}
