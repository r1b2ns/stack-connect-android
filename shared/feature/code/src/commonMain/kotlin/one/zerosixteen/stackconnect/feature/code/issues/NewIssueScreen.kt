package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownEditor
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_issue_title_empty
import one.zerosixteen.stackconnect.core.resources.code_issues_assignee
import one.zerosixteen.stackconnect.core.resources.code_issues_bold
import one.zerosixteen.stackconnect.core.resources.code_issues_bold_sample
import one.zerosixteen.stackconnect.core.resources.code_issues_code
import one.zerosixteen.stackconnect.core.resources.code_issues_code_sample
import one.zerosixteen.stackconnect.core.resources.code_issues_create
import one.zerosixteen.stackconnect.core.resources.code_issues_created
import one.zerosixteen.stackconnect.core.resources.code_issues_created_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_description
import one.zerosixteen.stackconnect.core.resources.code_issues_labels
import one.zerosixteen.stackconnect.core.resources.code_issues_me
import one.zerosixteen.stackconnect.core.resources.code_issues_new
import one.zerosixteen.stackconnect.core.resources.code_issues_new_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_no_labels
import one.zerosixteen.stackconnect.core.resources.code_issues_no_one
import one.zerosixteen.stackconnect.core.resources.code_issues_open_issue
import one.zerosixteen.stackconnect.core.resources.code_issues_open_work_item
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_banner
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_banner_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_title
import one.zerosixteen.stackconnect.core.resources.code_issues_repository
import one.zerosixteen.stackconnect.core.resources.code_issues_task_list
import one.zerosixteen.stackconnect.core.resources.code_issues_task_sample
import one.zerosixteen.stackconnect.core.resources.code_issues_title_field
import one.zerosixteen.stackconnect.core.resources.code_issues_title_placeholder
import one.zerosixteen.stackconnect.core.resources.code_issues_type
import one.zerosixteen.stackconnect.core.resources.code_issues_update_token
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class NewIssueActions(
    val onClose: () -> Unit,
    val onCreate: () -> Unit,
    val onToggleLabel: (CodeLabel) -> Unit,
    val onRetryLabels: () -> Unit,
    val onType: (String) -> Unit,
    val onMine: (Boolean) -> Unit,
    val onTool: (AnalyticsButton) -> Unit,
    val onOpen: (Int) -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun NewIssueScreen(
    state: NewIssueState,
    title: TextFieldState,
    body: TextFieldState,
    hasChanges: Boolean,
    actions: NewIssueActions,
) {
    val phase = state.phase
    StackFormDialog(
        stringResource(if (state.host.isAzure) Res.string.code_issues_new_azure else Res.string.code_issues_new),
        onClose = { if (phase != NewIssuePhase.Creating) actions.onClose() },
        confirmText = stringResource(Res.string.code_issues_create).takeIf { phase !is NewIssuePhase.Created && !state.isReadOnly },
        onConfirm = actions.onCreate,
        hasChanges = hasChanges && phase == NewIssuePhase.Editing,
        isSaving = phase == NewIssuePhase.Creating,
    ) { padding ->
        if (phase is NewIssuePhase.Created) {
            val isAzure = state.host.isAzure
            StackDoneState(
                stringResource(
                    if (isAzure) Res.string.code_issues_created_azure else Res.string.code_issues_created,
                    phase.number.toString(),
                ),
                phase.title,
                stringResource(if (isAzure) Res.string.code_issues_open_work_item else Res.string.code_issues_open_issue),
                { actions.onOpen(phase.number) },
                Modifier.padding(padding),
            )
            return@StackFormDialog
        }
        val isEnabled = phase == NewIssuePhase.Editing
        StackFormColumn(padding) {
            if (state.isReadOnly) ReadOnly(state.host, actions.onUpdateToken)
            StackListRow(stringResource(Res.string.code_issues_repository), subtitle = state.path, position = RowPosition(0, 1))
            StackTextField(
                title,
                stringResource(Res.string.code_issues_title_field),
                placeholder = stringResource(Res.string.code_issues_title_placeholder),
                errorText = stringResource(
                    Res.string.android_code_issue_title_empty,
                ).takeIf { state.showsProblems && title.text.isBlank() },
                enabled = isEnabled,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
            StackMarkdownEditor(body, stringResource(Res.string.code_issues_description), enabled = isEnabled) {
                MarkdownTools(body, isEnabled, actions.onTool)
            }
            if (state.host.isAzure) {
                StackDropdownField(
                    stringResource(Res.string.code_issues_type),
                    WORK_ITEM_TYPES,
                    state.type,
                    { it },
                    actions.onType,
                    enabled = isEnabled,
                )
            } else {
                Labels(state, isEnabled, actions)
            }
            state.me?.let { me ->
                val noOne = stringResource(Res.string.code_issues_no_one)
                val mine = stringResource(Res.string.code_issues_me, me.displayName.takeIf { state.host.isAzure } ?: me.login)
                StackDropdownField(
                    stringResource(Res.string.code_issues_assignee),
                    listOf(false, true),
                    state.isMine,
                    { if (it) mine else noOne },
                    actions.onMine,
                    enabled = isEnabled,
                )
            }
        }
    }
}

@Composable
private fun ReadOnly(host: CodeHostKind, onUpdateToken: () -> Unit) = StackMessageCard(
    stringResource(if (host.isAzure) Res.string.code_issues_read_only_banner_azure else Res.string.code_issues_read_only_banner),
    title = stringResource(Res.string.code_issues_read_only_title),
    tone = StatusTone.WARNING,
    actions = { StackButton(stringResource(Res.string.code_issues_update_token), onUpdateToken, emphasis = ButtonEmphasis.TEXT) },
)

@Composable
private fun Labels(state: NewIssueState, isEnabled: Boolean, actions: NewIssueActions) = Column {
    StackSectionHeader(stringResource(Res.string.code_issues_labels))
    val labels = state.labels.value
    when {
        labels == null && state.labels.isLoading -> StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))

        state.labels.problem != null -> ProblemRow(state.labels.problem, onRetry = actions.onRetryLabels)

        labels.isNullOrEmpty() -> StackPlaceholderRow(stringResource(Res.string.code_issues_no_labels))

        else -> StackFilterChipFlow(
            labels,
            { it.name in state.chosenLabels },
            CodeLabel::name,
            { if (isEnabled) actions.onToggleLabel(it) },
        )
    }
}

/** Each puts its marks around what is selected, or an example where the cursor is. */
@Composable
private fun MarkdownTools(state: TextFieldState, isEnabled: Boolean, onTool: (AnalyticsButton) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val bold = stringResource(Res.string.code_issues_bold_sample)
        val code = stringResource(Res.string.code_issues_code_sample)
        val task = stringResource(Res.string.code_issues_task_sample)
        val tools = listOf(
            Triple(Res.string.code_issues_bold, AnalyticsButton.ISSUE_MARKDOWN_BOLD) { state.surround("**", bold) },
            Triple(Res.string.code_issues_code, AnalyticsButton.ISSUE_MARKDOWN_CODE) { state.surround("`", code) },
            Triple(Res.string.code_issues_task_list, AnalyticsButton.ISSUE_MARKDOWN_TASK_LIST) { state.addTask(task) },
        )
        for ((name, button, insert) in tools) {
            StackButton(
                stringResource(name),
                {
                    onTool(button)
                    insert()
                },
                emphasis = ButtonEmphasis.TONAL,
                size = ButtonSize.EXTRA_SMALL,
                enabled = isEnabled,
            )
        }
    }

internal fun TextFieldState.surround(mark: String, sample: String) = edit {
    val from = selection.min
    val text = asCharSequence().substring(from, selection.max).ifEmpty { sample }
    replace(from, selection.max, "$mark$text$mark")
    selection = TextRange(from + mark.length, from + mark.length + text.length)
}

/** On a line of its own. */
internal fun TextFieldState.addTask(sample: String) = edit {
    val at = selection.max
    val breaksLine = at > 0 && asCharSequence()[at - 1] != '\n'
    val start = (if (breaksLine) "\n" else "") + "- [ ] "
    replace(at, at, start + sample)
    selection = TextRange(at + start.length, at + start.length + sample.length)
}

private val previewState = NewIssueState(
    CodeHostKind.GITHUB,
    "northwind-labs/trailhead-ios",
    Part(previewIssues.first().labels, isLoading = false),
    setOf("bug"),
    me = CodeHostUser("avery-j"),
)
private val noActions = NewIssueActions({}, {}, {}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun NewIssuePreview() = PreviewTheme {
    NewIssueScreen(previewState.copy(showsProblems = true), TextFieldState(), TextFieldState("Steps:"), true, noActions)
}

@StackScreenPreview
@Composable
private fun NewWorkItemPreview() = PreviewTheme {
    NewIssueScreen(
        previewState.copy(host = CodeHostKind.AZURE_DEV_OPS, isReadOnly = true),
        TextFieldState("Crash"),
        TextFieldState(),
        true,
        noActions,
    )
}

@StackScreenPreview
@Composable
private fun IssueCreatedPreview() = PreviewTheme {
    NewIssueScreen(
        previewState.copy(phase = NewIssuePhase.Created(118, "Offline maps")),
        TextFieldState(),
        TextFieldState(),
        false,
        noActions,
    )
}
