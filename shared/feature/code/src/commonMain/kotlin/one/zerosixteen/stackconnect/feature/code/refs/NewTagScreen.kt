package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeVersionBump
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestion
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_tag_message_empty
import one.zerosixteen.stackconnect.core.resources.android_tag_pick_commit
import one.zerosixteen.stackconnect.core.resources.android_tag_reads_only_hint
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_title_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_title_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_title_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_tag_bump_major
import one.zerosixteen.stackconnect.core.resources.code_new_tag_bump_minor
import one.zerosixteen.stackconnect.core.resources.code_new_tag_bump_patch
import one.zerosixteen.stackconnect.core.resources.code_new_tag_create
import one.zerosixteen.stackconnect.core.resources.code_new_tag_create_release
import one.zerosixteen.stackconnect.core.resources.code_new_tag_created
import one.zerosixteen.stackconnect.core.resources.code_new_tag_created_annotated
import one.zerosixteen.stackconnect.core.resources.code_new_tag_created_lightweight
import one.zerosixteen.stackconnect.core.resources.code_new_tag_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_footer_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from_branch
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from_branch_footer
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from_commit
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from_commit_footer
import one.zerosixteen.stackconnect.core.resources.code_new_tag_message
import one.zerosixteen.stackconnect.core.resources.code_new_tag_name_accessibility
import one.zerosixteen.stackconnect.core.resources.code_new_tag_name_empty
import one.zerosixteen.stackconnect.core.resources.code_new_tag_name_exists
import one.zerosixteen.stackconnect.core.resources.code_new_tag_name_invalid
import one.zerosixteen.stackconnect.core.resources.code_new_tag_no_commits
import one.zerosixteen.stackconnect.core.resources.code_new_tag_read_only_title
import one.zerosixteen.stackconnect.core.resources.code_new_tag_suggestion_footer
import one.zerosixteen.stackconnect.core.resources.code_new_tag_title
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type_annotated
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type_footer_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_tag_type_lightweight
import one.zerosixteen.stackconnect.core.resources.code_new_tag_update_token
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewCommits
import one.zerosixteen.stackconnect.feature.code.common.MissingPermission
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.explanation
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class NewTagActions(
    val onClose: () -> Unit,
    val onCreate: () -> Unit,
    val onSuggest: (CodeVersionSuggestion) -> Unit,
    val onSetSource: (TagSource) -> Unit,
    val onSetBranch: (RefRow) -> Unit,
    val onSetCommit: (CommitRow) -> Unit,
    val onSetAnnotated: (Boolean) -> Unit,
    val onReload: () -> Unit,
    val onUpdateToken: () -> Unit,
    /** `null` on a host without releases. */
    val onNewRelease: ((String) -> Unit)?,
)

/** A tag cannot be edited afterwards, so the form says what will be created. While the host works, nothing closes it. */
@Composable
internal fun NewTagScreen(
    state: NewTagState,
    name: TextFieldState,
    message: TextFieldState,
    hasChanges: Boolean,
    actions: NewTagActions,
) = StackFormDialog(
    title = stringResource(Res.string.code_new_tag_title),
    onClose = { if (state.phase != NewTagPhase.Creating) actions.onClose() },
    confirmText = stringResource(Res.string.code_new_tag_create).takeIf { state.phase !is NewTagPhase.Created && !state.isReadOnly },
    onConfirm = actions.onCreate,
    hasChanges = hasChanges && state.phase == NewTagPhase.Editing,
    isSaving = state.phase == NewTagPhase.Creating,
) { padding ->
    val phase = state.phase
    if (phase is NewTagPhase.Created) {
        Created(phase, actions, Modifier.padding(padding))
        return@StackFormDialog
    }
    val isEnabled = phase == NewTagPhase.Editing
    StackFormColumn(padding) {
        if (state.isReadOnly) ReadOnly(state.host, actions.onUpdateToken)
        state.loadProblem?.let { ProblemRow(it, onRetry = actions.onReload) }
        // An empty name is told once the user asks for the tag; a wrong one while it is typed.
        val issue = state.nameIssue.takeIf { state.showsProblems || it != CodeTagNameIssue.EMPTY }
        TagNameField(name, state.suggestions, issue, isEnabled, actions.onSuggest)
        if (state.isBlocked) TagBlocked(state.host)
        From(state, isEnabled, actions)
        Type(state, message, isEnabled, actions.onSetAnnotated)
    }
}

@Composable
private fun ReadOnly(host: CodeHostKind, onUpdateToken: () -> Unit) {
    val (text, permission) = MissingPermission(host, CodeHostWrite.TAGS_AND_RELEASES).explanation()
    StackMessageCard(
        stringResource(text) + "\n" + stringResource(Res.string.android_tag_reads_only_hint, permission),
        title = stringResource(Res.string.code_new_tag_read_only_title),
        tone = StatusTone.WARNING,
        actions = { StackButton(stringResource(Res.string.code_new_tag_update_token), onUpdateToken, emphasis = ButtonEmphasis.TEXT) },
    )
}

/** @param issue `null` while there is nothing to tell. */
@Composable
internal fun TagNameField(
    name: TextFieldState,
    suggestions: CodeVersionSuggestions,
    issue: CodeTagNameIssue?,
    isEnabled: Boolean,
    onSuggest: (CodeVersionSuggestion) -> Unit,
) = Column {
    StackTextField(
        name,
        stringResource(Res.string.code_new_tag_name_accessibility),
        placeholder = "v1.0.0",
        supportingText = suggestions.latest?.let { stringResource(Res.string.code_new_tag_suggestion_footer, it) },
        errorText = when (issue) {
            CodeTagNameIssue.EMPTY -> stringResource(Res.string.code_new_tag_name_empty)
            CodeTagNameIssue.INVALID -> stringResource(Res.string.code_new_tag_name_invalid)
            CodeTagNameIssue.EXISTS -> stringResource(Res.string.code_new_tag_name_exists, name.text.trim())
            null -> null
        },
        enabled = isEnabled,
        isMonospaced = true,
        maxLines = 1,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        suggestions.suggestions.forEach { suggestion ->
            StackButton(
                stringResource(suggestion.bump.title, suggestion.name),
                { onSuggest(suggestion) },
                emphasis = if (name.text.toString() == suggestion.name) ButtonEmphasis.TONAL else ButtonEmphasis.OUTLINED,
                size = ButtonSize.EXTRA_SMALL,
                enabled = isEnabled,
            )
        }
    }
}

private val CodeVersionBump.title: StringResource
    get() = when (this) {
        CodeVersionBump.PATCH -> Res.string.code_new_tag_bump_patch
        CodeVersionBump.MINOR -> Res.string.code_new_tag_bump_minor
        CodeVersionBump.MAJOR -> Res.string.code_new_tag_bump_major
    }

@Composable
internal fun TagBlocked(host: CodeHostKind) {
    val (title, text) = when (host) {
        CodeHostKind.GITLAB -> Res.string.code_new_tag_blocked_title_gitlab to Res.string.code_new_tag_blocked_gitlab
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_new_tag_blocked_title_azure to Res.string.code_new_tag_blocked_azure
        else -> Res.string.code_new_tag_blocked_title_github to Res.string.code_new_tag_blocked_github
    }
    StackMessageCard(stringResource(text), title = stringResource(title), tone = StatusTone.WARNING, icon = StackIcons.Lock)
}

@Composable
private fun From(state: NewTagState, isEnabled: Boolean, actions: NewTagActions) = Column(Modifier.selectableGroup()) {
    StackSectionHeader(stringResource(Res.string.code_new_tag_from))
    val branch = stringResource(Res.string.code_new_tag_from_branch)
    val commit = stringResource(Res.string.code_new_tag_from_commit)
    StackSegmentedChoice(
        TagSource.entries,
        state.source,
        { if (it == TagSource.BRANCH) branch else commit },
        actions.onSetSource,
        Modifier.padding(bottom = Spacing.s),
        enabled = isEnabled,
    )
    BranchField(state.branches, state.branch, actions.onSetBranch, enabled = isEnabled)
    if (state.source == TagSource.BRANCH) {
        StackSectionFooter(stringResource(Res.string.code_new_tag_from_branch_footer))
        return@Column
    }
    val commits = state.commits.value
    state.commits.problem?.let { ProblemRow(it) }
    if (state.commits.isLoading) StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
    if (commits?.isEmpty() == true) StackPlaceholderRow(stringResource(Res.string.code_new_tag_no_commits))
    commits.orEmpty().forEachIndexed { index, commit ->
        StackRadioRow(
            commit.title,
            commit.sha == state.commit?.sha,
            { actions.onSetCommit(commit) },
            subtitle = listOfNotNull(commit.sha.shortSha, commit.date?.ago()).joinToString(" · "),
            enabled = isEnabled,
            position = RowPosition(index, commits?.size ?: 0),
        )
    }
    if (state.showsProblems && state.commit == null) {
        StackInlineError(stringResource(Res.string.android_tag_pick_commit))
    }
    StackSectionFooter(stringResource(Res.string.code_new_tag_from_commit_footer, state.branch?.name.orEmpty()))
}

@Composable
private fun Type(state: NewTagState, message: TextFieldState, isEnabled: Boolean, onSetAnnotated: (Boolean) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.code_new_tag_type))
    val lightweight = stringResource(Res.string.code_new_tag_type_lightweight)
    val annotated = stringResource(Res.string.code_new_tag_type_annotated)
    StackSegmentedChoice(
        listOf(false, true),
        state.isAnnotated,
        { if (it) annotated else lightweight },
        onSetAnnotated,
        Modifier.padding(bottom = Spacing.m),
        enabled = isEnabled,
    )
    if (state.isAnnotated) {
        StackTextField(
            message,
            stringResource(Res.string.code_new_tag_message),
            errorText = stringResource(Res.string.android_tag_message_empty).takeIf { state.showsProblems && message.text.isBlank() },
            enabled = isEnabled,
            minLines = 4,
            maxLines = 8,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
    val (type, last) = when (state.host) {
        CodeHostKind.GITLAB -> Res.string.code_new_tag_type_footer_gitlab to Res.string.code_new_tag_footer_gitlab
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_new_tag_type_footer_azure to Res.string.code_new_tag_footer_azure
        else -> Res.string.code_new_tag_type_footer_github to Res.string.code_new_tag_footer_github
    }
    StackSectionFooter(stringResource(type))
    StackSectionFooter(stringResource(last))
}

@Composable
private fun Created(tag: NewTagPhase.Created, actions: NewTagActions, modifier: Modifier) {
    val place = "${tag.branch} (${tag.sha.shortSha})"
    StackDoneState(
        stringResource(Res.string.code_new_tag_created, tag.name),
        stringResource(
            if (tag.isAnnotated) Res.string.code_new_tag_created_annotated else Res.string.code_new_tag_created_lightweight,
            place,
        ),
        stringResource(if (actions.onNewRelease == null) Res.string.done else Res.string.code_new_tag_create_release),
        { if (actions.onNewRelease == null) actions.onClose() else actions.onNewRelease.invoke(tag.name) },
        modifier,
    )
}

private val previewState = NewTagState(
    CodeHostKind.GITHUB,
    branches = Part(previewBranches, isLoading = false),
    branch = previewBranches.first(),
    suggestions = CodeVersionSuggestions(
        "v2.6.0",
        listOf(
            CodeVersionSuggestion(CodeVersionBump.PATCH, "v2.6.1"),
            CodeVersionSuggestion(CodeVersionBump.MINOR, "v2.7.0"),
            CodeVersionSuggestion(CodeVersionBump.MAJOR, "v3.0.0"),
        ),
    ),
)
private val noActions = NewTagActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun NewTagPreview() = PreviewTheme {
    NewTagScreen(previewState, TextFieldState("v2.6.1"), TextFieldState("Release v2.6.1"), false, noActions)
}

@StackScreenPreview
@Composable
private fun NewTagFromCommitPreview() = PreviewTheme {
    val commits = Part(previewCommits, isLoading = false)
    val state = previewState.copy(
        source = TagSource.COMMIT,
        commits = commits,
        commit = previewCommits.first(),
        isBlocked = true,
        isAnnotated = false,
    )
    NewTagScreen(state, TextFieldState("protected/v1"), TextFieldState(), false, noActions)
}

@StackScreenPreview
@Composable
private fun TagCreatedPreview() = PreviewTheme {
    val phase = NewTagPhase.Created("v2.6.1", isAnnotated = true, "main", "8db10b9c2f")
    NewTagScreen(previewState.copy(phase = phase), TextFieldState(), TextFieldState(), false, noActions)
}
