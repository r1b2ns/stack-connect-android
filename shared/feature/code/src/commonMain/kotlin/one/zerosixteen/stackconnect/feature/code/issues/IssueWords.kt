package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.StackBrandTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.WorkItemColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.labelColorOf
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueCloseReason
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_active
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_assigned
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_closed
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_mine
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_new
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_open
import one.zerosixteen.stackconnect.core.resources.code_issues_filter_resolved
import one.zerosixteen.stackconnect.core.resources.code_issues_state_closed
import one.zerosixteen.stackconnect.core.resources.code_issues_state_closed_accessibility
import one.zerosixteen.stackconnect.core.resources.code_issues_state_not_planned
import one.zerosixteen.stackconnect.core.resources.code_issues_state_open
import one.zerosixteen.stackconnect.core.resources.code_issues_state_open_accessibility
import one.zerosixteen.stackconnect.core.resources.code_issues_work_item
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val CodeHostKind.isAzure: Boolean get() = this == CodeHostKind.AZURE_DEV_OPS

/** `#117`, or `Bug 4821` on Azure DevOps. */
@Composable
internal fun CodeIssue.reference(): String =
    workItem?.let { stringResource(Res.string.code_issues_work_item, it.itemType, number.toString()) } ?: "#$number"

internal val CodeIssueFilter.title: StringResource
    get() = when (this) {
        CodeIssueFilter.OPEN -> Res.string.code_issues_filter_open
        CodeIssueFilter.ASSIGNED_TO_ME -> Res.string.code_issues_filter_assigned
        CodeIssueFilter.MINE -> Res.string.code_issues_filter_mine
        CodeIssueFilter.CLOSED -> Res.string.code_issues_filter_closed
        CodeIssueFilter.ACTIVE -> Res.string.code_issues_filter_active
        CodeIssueFilter.NEW -> Res.string.code_issues_filter_new
        CodeIssueFilter.RESOLVED -> Res.string.code_issues_filter_resolved
    }

internal val CodeIssue.isNotPlanned: Boolean get() = state == CodeIssueState.CLOSED && closeReason == CodeIssueCloseReason.NOT_PLANNED

/** Azure DevOps has the words of the process, which the team may have made up. */
@Composable
internal fun IssueStateLabel(issue: CodeIssue) {
    val text = issue.workItem?.processState ?: stringResource(
        when {
            issue.state == CodeIssueState.OPEN -> Res.string.code_issues_state_open
            issue.isNotPlanned -> Res.string.code_issues_state_not_planned
            else -> Res.string.code_issues_state_closed
        },
    )
    StackStatusLabel(text, issue.state.tone(issue.isNotPlanned), icon = issue.state.icon)
}

/** The state alone, before the title of a row. */
@Composable
internal fun IssueStateIcon(state: CodeIssueState, isNotPlanned: Boolean = false) {
    val isOpen = state == CodeIssueState.OPEN
    StackIcon(
        state.icon,
        stringResource(if (isOpen) Res.string.code_issues_state_open_accessibility else Res.string.code_issues_state_closed_accessibility),
        tint = state.tone(isNotPlanned).colors.color,
    )
}

private val CodeIssueState.icon: DrawableResource get() = if (this == CodeIssueState.OPEN) StackIcons.Adjust else StackIcons.CheckCircle

private fun CodeIssueState.tone(isNotPlanned: Boolean): StatusTone = when {
    this == CodeIssueState.OPEN -> StatusTone.SUCCESS
    isNotPlanned -> StatusTone.NEUTRAL
    else -> StatusTone.MERGED
}

/** Each kind of work item has a color people know from the website. */
@Composable
internal fun WorkItemMark(type: String) {
    val color = when (type) {
        "Bug" -> WorkItemColors.bug
        "User Story", "Product Backlog Item" -> WorkItemColors.story
        "Task" -> WorkItemColors.task
        "Feature" -> WorkItemColors.feature
        "Epic" -> WorkItemColors.epic
        else -> TileColors.gray
    }
    StackIconTile(StackIcons.WorkFilled, color, Modifier.semantics { contentDescription = type }, size = Sizes.icon)
}

@Composable
internal fun IssueLabels(labels: List<CodeLabel>, modifier: Modifier = Modifier) = FlowRow(
    modifier,
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    labels.forEach { label ->
        val color = labelColorOf(label.colorHex)
        if (color == null) StackTag(label.name) else StackBrandTag(label.name, color)
    }
}
