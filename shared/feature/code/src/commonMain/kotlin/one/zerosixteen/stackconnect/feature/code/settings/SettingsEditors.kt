package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFieldsDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTokenField
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AzureMergeType
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.GitHubMergeMessage
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubMergeTitle
import one.zerosixteen.stackconnect.core.model.GitHubSquashMessage
import one.zerosixteen.stackconnect.core.model.GitHubSquashTitle
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_name_does_not_match
import one.zerosixteen.stackconnect.core.resources.android_topics_remove_hint
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_add_topic
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_at_least_one_merge_type
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_at_least_one_method
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_limit_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_limit_merge_types
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_merge_strategy
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_change
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_default_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_default_branch_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_description
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_allow
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_blank
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_commit_messages
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_commit_or_pr_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_commit_or_pr_title_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_default_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_merge_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_merge_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_merge
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_merge_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_rebase
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_rebase_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_squash
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_method_squash_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_methods
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_pr_body
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_pr_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_squash_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_squash_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_name
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_name_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_name_footer_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_name_invalid
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_no_topics
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_pick_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_save
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_saving
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_topics
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_topics_footer_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_confirm
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_internal_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_internal_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_make_internal
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_make_private
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_make_public
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_private_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_public_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_warn_internal
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_warn_private
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_warn_private_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_warn_public
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_who
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_website
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_website_invalid
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_website_placeholder
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.label
import one.zerosixteen.stackconnect.feature.code.refs.BranchChoices
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class EditorActions(
    val onEdit: (SettingsEditor) -> Unit = {},
    /** With what is typed, for a text and for the name that confirms a visibility. */
    val onSave: (String) -> Unit = {},
    val onRemoveProtection: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onUpdateToken: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** The editor that is open. All of them save the same way: a tap checks, the host answers, and only then it closes. */
@Composable
internal fun SettingsEditorDialog(editor: SettingsEditor, state: SettingsState, actions: EditorActions) = when (editor) {
    is SettingsEditor.Text -> TextEditor(editor, state, actions)
    is SettingsEditor.Topics -> TopicsEditor(editor, state, actions)
    is SettingsEditor.DefaultBranch -> DefaultBranchEditor(editor, state, actions)
    is SettingsEditor.MergeMethods -> MergeMethodsEditor(editor, state, actions)
    is SettingsEditor.Protection -> ProtectionEditor(editor, state, actions)
    is SettingsEditor.MergeTypes -> MergeTypesEditor(editor, state, actions)
    is SettingsEditor.Visibility -> VisibilityEditor(editor, state, actions)
}

@Composable
internal fun EditorFrame(
    title: String,
    editor: SettingsEditor,
    state: SettingsState,
    actions: EditorActions,
    canSave: Boolean = true,
    text: () -> String = { "" },
    hasChanges: Boolean = editor.hasChanges,
    content: @Composable (PaddingValues) -> Unit,
) = StackFormDialog(
    title,
    onClose = { if (!state.isSavingEditor) actions.onClose() },
    confirmText = if (canSave) stringResource(Res.string.code_repo_settings_save) else null,
    onConfirm = { actions.onSave(text()) },
    hasChanges = hasChanges && !state.isSavingEditor,
    isSaving = state.isSavingEditor,
    content = content,
)

@Composable
private fun TextEditor(editor: SettingsEditor.Text, state: SettingsState, actions: EditorActions) {
    val text = rememberTextFieldState(editor.value)
    LaunchedEffect(editor.isInvalid) {
        // The error goes away with the next letter.
        if (editor.isInvalid) {
            snapshotFlow { text.text.toString() }.drop(1).first()
            actions.onEdit(editor.copy(isInvalid = false))
        }
    }
    val title = stringResource(
        when (editor.field) {
            SettingText.NAME -> Res.string.code_repo_settings_name
            SettingText.DESCRIPTION -> Res.string.code_repo_settings_description
            SettingText.HOMEPAGE -> Res.string.code_repo_settings_website
        },
    )
    val save = { actions.onSave(text.text.toString()) }
    if (editor.field == SettingText.DESCRIPTION) {
        val hasChanges = text.text.toString() != editor.value
        EditorFrame(title, editor, state, actions, text = { text.text.toString() }, hasChanges = hasChanges) { padding ->
            StackFormColumn(padding) {
                StackTextField(
                    text,
                    title,
                    enabled = !state.isSavingEditor,
                    minLines = 3,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                )
            }
        }
        return
    }
    StackFieldsDialog(
        title,
        stringResource(Res.string.code_repo_settings_save),
        onConfirm = { if (!state.isSavingEditor) save() },
        onDismiss = { if (!state.isSavingEditor) actions.onClose() },
    ) { LineField(editor, text, title, state, save) }
}

@Composable
private fun LineField(editor: SettingsEditor.Text, text: TextFieldState, title: String, state: SettingsState, onSave: () -> Unit) {
    val isName = editor.field == SettingText.NAME
    val footer = when {
        !isName -> null
        state.host == CodeHostKind.GITHUB -> stringResource(Res.string.code_repo_settings_name_footer_github)
        else -> stringResource(Res.string.code_repo_settings_name_footer)
    }
    val invalid = if (isName) Res.string.code_repo_settings_name_invalid else Res.string.code_repo_settings_website_invalid
    StackTextField(
        text,
        title,
        supportingText = footer,
        errorText = if (editor.isInvalid) stringResource(invalid) else null,
        placeholder = if (isName) null else stringResource(Res.string.code_repo_settings_website_placeholder),
        enabled = !state.isSavingEditor,
        maxLines = 1,
        trailing = if (state.isSavingEditor) {
            { StackProgress(stringResource(Res.string.code_repo_settings_saving)) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = if (isName) KeyboardType.Text else KeyboardType.Uri,
            imeAction = ImeAction.Done,
        ),
        onImeAction = onSave,
    )
}

@Composable
private fun TopicsEditor(editor: SettingsEditor.Topics, state: SettingsState, actions: EditorActions) =
    EditorFrame(stringResource(Res.string.code_repo_settings_topics), editor, state, actions) { padding ->
        StackFormColumn(padding) {
            val rule = stringResource(
                if (state.host ==
                    CodeHostKind.GITHUB
                ) {
                    Res.string.code_repo_settings_topics_footer_github
                } else {
                    Res.string.android_topics_remove_hint
                },
            )
            StackTokenField(
                stringResource(Res.string.code_repo_settings_add_topic),
                editor.topics,
                onChange = { wanted ->
                    val topics = Topics.accepted(wanted, state.host)
                    actions.onEdit(if (topics == null) editor.copy(isInvalid = true) else editor.copy(topics = topics, isInvalid = false))
                },
                supportingText = rule,
                errorText = rule.takeIf { editor.isInvalid },
            )
            if (editor.topics.isEmpty()) StackPlaceholderRow(stringResource(Res.string.code_repo_settings_no_topics))
        }
    }

@Composable
private fun DefaultBranchEditor(editor: SettingsEditor.DefaultBranch, state: SettingsState, actions: EditorActions) =
    EditorFrame(stringResource(Res.string.code_repo_settings_default_branch), editor, state, actions) { padding ->
        PartContent(state.branches, actions.onRetry, actions.onUpdateToken, padding) { branches ->
            Column(Modifier.padding(padding)) {
                StackSectionFooter(stringResource(Res.string.code_repo_settings_default_branch_footer))
                if (editor.isMissing) StackInlineError(stringResource(Res.string.code_repo_settings_pick_branch))
                BranchChoices(
                    branches,
                    branches.firstOrNull { it.name == editor.selected }?.reference,
                    onSelect = { actions.onEdit(editor.copy(selected = it.name, isMissing = false)) },
                    PaddingValues(),
                )
            }
        }
    }

@Composable
private fun MergeMethodsEditor(editor: SettingsEditor.MergeMethods, state: SettingsState, actions: EditorActions) =
    EditorFrame(stringResource(Res.string.code_repo_settings_merge_methods), editor, state, actions) { padding ->
        val draft = editor.draft
        val edit = { changed: GitHubMergeSettings -> actions.onEdit(editor.copy(draft = changed.normalized(), isLastOne = false)) }
        StackFormColumn(padding) {
            Rows(Res.string.code_repo_settings_merge_allow) {
                GitHubMethod.entries.forEach { method ->
                    row {
                        val (title, help) = method.words
                        StackToggleRow(stringResource(title), method in draft.methods, { isOn ->
                            draft.with(method, isOn)?.let(edit) ?: actions.onEdit(editor.copy(isLastOne = true))
                        }, subtitle = stringResource(help), position = it)
                    }
                }
            }
            if (editor.isLastOne) StackInlineError(stringResource(Res.string.code_repo_settings_at_least_one_method))
            if (draft.allowSquashMerge) SquashWording(draft, edit)
            if (draft.allowMergeCommit) MergeWording(draft, edit)
        }
    }

private val GitHubMethod.words: Pair<StringResource, StringResource>
    get() = when (this) {
        GitHubMethod.MERGE -> Res.string.code_repo_settings_merge_method_merge to Res.string.code_repo_settings_merge_method_merge_help
        GitHubMethod.SQUASH -> Res.string.code_repo_settings_merge_method_squash to Res.string.code_repo_settings_merge_method_squash_help
        GitHubMethod.REBASE -> Res.string.code_repo_settings_merge_method_rebase to Res.string.code_repo_settings_merge_method_rebase_help
    }

@Composable
private fun SquashWording(draft: GitHubMergeSettings, onEdit: (GitHubMergeSettings) -> Unit) {
    Options(
        Res.string.code_repo_settings_merge_squash_title,
        draft.squashTitle,
        listOf(
            Option(GitHubSquashTitle.PULL_REQUEST_TITLE, Res.string.code_repo_settings_merge_pr_title),
            Option(
                GitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE,
                Res.string.code_repo_settings_merge_commit_or_pr_title,
                Res.string.code_repo_settings_merge_commit_or_pr_title_help,
            ),
        ),
    ) { onEdit(draft.copy(squashTitle = it)) }
    if (draft.squashTitle != GitHubSquashTitle.PULL_REQUEST_TITLE) return
    Options(
        Res.string.code_repo_settings_merge_squash_message,
        draft.squashMessage,
        listOf(
            Option(GitHubSquashMessage.PULL_REQUEST_BODY, Res.string.code_repo_settings_merge_pr_body),
            Option(GitHubSquashMessage.COMMIT_MESSAGES, Res.string.code_repo_settings_merge_commit_messages),
            Option(GitHubSquashMessage.BLANK, Res.string.code_repo_settings_merge_blank),
        ),
    ) { onEdit(draft.copy(squashMessage = it)) }
}

@Composable
private fun MergeWording(draft: GitHubMergeSettings, onEdit: (GitHubMergeSettings) -> Unit) {
    Options(
        Res.string.code_repo_settings_merge_merge_title,
        draft.mergeTitle,
        listOf(
            Option(GitHubMergeTitle.PULL_REQUEST_TITLE, Res.string.code_repo_settings_merge_pr_title),
            Option(
                GitHubMergeTitle.MERGE_MESSAGE,
                Res.string.code_repo_settings_merge_default_message,
                plainHelp = "Merge pull request #123 from…",
            ),
        ),
    ) { onEdit(draft.copy(mergeTitle = it)) }
    if (draft.mergeTitle != GitHubMergeTitle.PULL_REQUEST_TITLE) return
    Options(
        Res.string.code_repo_settings_merge_merge_message,
        draft.mergeMessage,
        listOf(
            Option(GitHubMergeMessage.PULL_REQUEST_BODY, Res.string.code_repo_settings_merge_pr_body),
            Option(GitHubMergeMessage.BLANK, Res.string.code_repo_settings_merge_blank),
        ),
    ) { onEdit(draft.copy(mergeMessage = it)) }
}

/** @param plainHelp what the host writes itself, in English everywhere. */
internal class Option<T>(val value: T, val title: StringResource, val help: StringResource? = null, val plainHelp: String? = null)

@Composable
internal fun <T> Options(
    title: StringResource,
    selected: T?,
    options: List<Option<T>>,
    onSelect: (T) -> Unit,
) = Column(Modifier.selectableGroup()) {
    StackSectionHeader(stringResource(title))
    options.forEachIndexed { index, option ->
        StackRadioRow(
            stringResource(option.title),
            option.value == selected,
            { onSelect(option.value) },
            subtitle = option.plainHelp ?: option.help?.let { stringResource(it) },
            position = RowPosition(index, options.size),
        )
    }
}

/** A group of rows in a form. */
@Composable
internal fun Rows(title: StringResource?, footer: String? = null, build: SettingSection.() -> Unit) = Column {
    if (title != null) StackSectionHeader(stringResource(title))
    val rows = SettingSection().apply(build).rows
    rows.forEachIndexed { index, row -> row(RowPosition(index, rows.size)) }
    if (footer != null) StackSectionFooter(footer)
}

@Composable
private fun MergeTypesEditor(editor: SettingsEditor.MergeTypes, state: SettingsState, actions: EditorActions) =
    EditorFrame(stringResource(Res.string.code_repo_settings_azure_merge_strategy), editor, state, actions) { padding ->
        val draft = editor.draft
        StackFormColumn(padding) {
            Rows(null, stringResource(Res.string.code_repo_settings_azure_limit_footer, editor.branch)) {
                row {
                    StackToggleRow(stringResource(Res.string.code_repo_settings_azure_limit_merge_types), draft != null, { isOn ->
                        val types = editor.original ?: AzureMergeType.entries.toSet()
                        actions.onEdit(editor.copy(draft = types.takeIf { isOn }, isLastOne = false))
                    }, position = it)
                }
            }
            if (draft == null) return@StackFormColumn
            Rows(null) {
                AzureMergeType.entries.forEach { type ->
                    row {
                        val (title, help) = type.words
                        StackToggleRow(stringResource(title), type in draft, { isOn ->
                            val types = if (isOn) draft + type else draft - type
                            actions.onEdit(
                                if (types.isEmpty()) editor.copy(isLastOne = true) else editor.copy(draft = types, isLastOne = false),
                            )
                        }, subtitle = stringResource(help), position = it)
                    }
                }
            }
            if (editor.isLastOne) StackInlineError(stringResource(Res.string.code_repo_settings_at_least_one_merge_type))
        }
    }

@Composable
private fun VisibilityEditor(editor: SettingsEditor.Visibility, state: SettingsState, actions: EditorActions) {
    val name = rememberTextFieldState()
    val settings = state.settings.value ?: return
    StackFormDialog(
        stringResource(Res.string.code_repo_settings_visibility),
        onClose = { if (!state.isSavingEditor) actions.onClose() },
        // The button is beside the warning, not in the bar.
        confirmText = null,
        onConfirm = {},
        hasChanges = editor.hasChanges && !state.isSavingEditor,
    ) { padding ->
        StackFormColumn(padding) {
            Options(
                Res.string.code_repo_settings_visibility_who,
                editor.selected,
                editor.options.map { Option(it, it.label, it.help(state.host)) },
            ) { actions.onEdit(editor.copy(selected = it, isRefused = false)) }
            val selected = editor.selected
            if (selected != null && editor.hasChanges) {
                val (title, warning) = selected.warning(state.host)
                StackMessageCard(stringResource(warning), title = stringResource(title), tone = StatusTone.ERROR, icon = StackIcons.Warning)
                StackTextField(
                    name,
                    stringResource(Res.string.code_repo_settings_visibility_confirm, settings.name),
                    errorText = stringResource(Res.string.android_name_does_not_match)
                        .takeIf { editor.isRefused && name.text.toString() != settings.name },
                    enabled = !state.isSavingEditor,
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                )
                StackButton(
                    stringResource(Res.string.code_repo_settings_change),
                    { actions.onSave(name.text.toString()) },
                    isBusy = state.isSavingEditor,
                    isDestructive = true,
                )
            }
        }
    }
}

private fun CodeRepositoryVisibility.help(host: CodeHostKind): StringResource = when (this) {
    CodeRepositoryVisibility.PUBLIC -> Res.string.code_repo_settings_visibility_public_help

    CodeRepositoryVisibility.PRIVATE -> Res.string.code_repo_settings_visibility_private_help

    CodeRepositoryVisibility.INTERNAL -> if (host == CodeHostKind.GITLAB) {
        Res.string.code_repo_settings_visibility_internal_gitlab
    } else {
        Res.string.code_repo_settings_visibility_internal_help
    }
}

private fun CodeRepositoryVisibility.warning(host: CodeHostKind): Pair<StringResource, StringResource> = when (this) {
    CodeRepositoryVisibility.PUBLIC -> {
        Res.string.code_repo_settings_visibility_make_public to Res.string.code_repo_settings_visibility_warn_public
    }

    CodeRepositoryVisibility.INTERNAL -> {
        Res.string.code_repo_settings_visibility_make_internal to Res.string.code_repo_settings_visibility_warn_internal
    }

    CodeRepositoryVisibility.PRIVATE -> {
        Res.string.code_repo_settings_visibility_make_private to if (host == CodeHostKind.GITHUB) {
            Res.string.code_repo_settings_visibility_warn_private_github
        } else {
            Res.string.code_repo_settings_visibility_warn_private
        }
    }
}
