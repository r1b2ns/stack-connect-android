package one.zerosixteen.stackconnect.core.model

import kotlin.time.Instant

/** A label, or an Azure DevOps tag (no color). */
data class CodeLabel(
    val name: String,
    /** Six lowercase hexadecimal digits, without `#`. */
    val colorHex: String? = null,
)

enum class CodeIssueState { OPEN, CLOSED }

/** Why an issue was closed (GitHub). */
enum class CodeIssueCloseReason { COMPLETED, NOT_PLANNED, DUPLICATE }

/** `completed` of `total` tasks. */
data class CodeTaskProgress(val completed: Int, val total: Int)

/** The Azure DevOps fields of a work item. */
data class CodeWorkItemFields(
    /** `Bug`, `User Story`, `Task`. */
    val itemType: String,
    /** As the process names it (`New`, `Active`). */
    val processState: String,
    val areaPath: String? = null,
    val iterationPath: String? = null,
)

/** A sub-issue (GitHub) or a child work item (Azure DevOps). */
data class CodeIssueReference(
    val number: Int,
    val title: String,
    val state: CodeIssueState,
    val webUrl: String? = null,
)

data class CodeIssue(
    val number: Int,
    val title: String,
    val state: CodeIssueState,
    val closeReason: CodeIssueCloseReason? = null,
    /** A login (GitHub, GitLab) or a display name (Azure DevOps). */
    val author: String? = null,
    val labels: List<CodeLabel> = emptyList(),
    val assignees: List<String> = emptyList(),
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null,
    val closedAt: Instant? = null,
    val commentCount: Int? = null,
    /** Markdown, or plain text on Azure DevOps, whose list leaves it out. */
    val body: String? = null,
    /** The tasks done: the host's count, else the body's task list. */
    val taskProgress: CodeTaskProgress? = null,
    /** Only in the detail. */
    val subIssues: List<CodeIssueReference> = emptyList(),
    /** How many sub-issues are done (GitHub's list says it too). */
    val subIssueProgress: CodeTaskProgress? = null,
    val webUrl: String? = null,
    /** Azure DevOps. */
    val workItem: CodeWorkItemFields? = null,
)

/** The chips of the issues list. */
enum class CodeIssueFilter {
    OPEN,
    ASSIGNED_TO_ME,
    MINE,
    CLOSED,

    /** Azure DevOps: work in progress. */
    ACTIVE,

    /** Azure DevOps: not started. */
    NEW,

    /** Azure DevOps: resolved or closed. */
    RESOLVED,
}

data class CodeIssueComment(
    val id: String,
    val author: String? = null,
    val body: String,
    val createdAt: Instant? = null,
    val webUrl: String? = null,
)

data class CodeIssueDraft(
    val title: String,
    val body: String,
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList(),
    /** Azure DevOps: the type to create; a bug when `null`. */
    val workItemType: String? = null,
)

/** The fields of an issue to change; `null` leaves one as it is. */
data class CodeIssueEdit(
    val title: String? = null,
    val body: String? = null,
    val labels: List<String>? = null,
    val assignees: List<String>? = null,
    val state: CodeIssueState? = null,
    val closeReason: CodeIssueCloseReason? = null,
)

/** A piece of a body: Markdown, or one task to draw as a checkbox. */
sealed interface CodeTaskListSegment {
    data class Markdown(val text: String) : CodeTaskListSegment

    /** [index]: its position among the tasks of the body, from 0. [depth]: from 0 to 3. */
    data class Task(val index: Int, val text: String, val isDone: Boolean = false, val depth: Int) : CodeTaskListSegment
}
