package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTokenField
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.GitHubBranchProtection
import one.zerosixteen.stackconnect.core.model.GitLabBranchAccess
import one.zerosixteen.stackconnect.core.model.GitLabProtectedBranch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_checks_remove_hint
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_protect_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_add_check
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_admins
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_allowed_merge
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_allowed_push
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_already
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_approvals
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_cant_save
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_checks
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_checks_section
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_code_owners
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_conversations
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_deletions
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_dismiss_stale
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_force_push
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_force_pushes
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_gitlab_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_linear
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_name_field
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_pr_section
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_remove
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_remove_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_remove_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_require_pr
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_require_pr_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_rules_section
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_unprotect
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_up_to_date
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_protect_wildcard_footer
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.diff.change
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The rules of a branch of GitHub or GitLab, read when it opens and sent whole. */
@Composable
internal fun ProtectionEditor(editor: SettingsEditor.Protection, state: SettingsState, actions: EditorActions) {
    var isRemoving by rememberSaveable { mutableStateOf(false) }
    val title = editor.branch?.let { stringResource(Res.string.code_repo_settings_protect_title, it) }
        ?: stringResource(Res.string.code_repo_settings_gitlab_protect_branch)
    val name = rememberTextFieldState()
    EditorFrame(title, editor, state, actions, canSave = editor.rules.value != null && !editor.needsPaidPlan) { padding ->
        if (editor.needsPaidPlan) {
            StackFormColumn(padding) { PlanCard() }
            return@EditorFrame
        }
        PartContent(editor.rules, actions.onRetry, actions.onUpdateToken, padding) { rules ->
            val edit = { changed: CodeBranchRules ->
                actions.onEdit(editor.copy(rules = editor.rules.copy(value = changed), nameIssue = null))
            }
            StackFormColumn(padding) {
                when (rules) {
                    is CodeBranchRules.GitHub -> {
                        GitHubRules(rules.protection) { edit(CodeBranchRules.GitHub(it)) }
                    }

                    is CodeBranchRules.GitLab -> {
                        if (editor.branch == null) {
                            NewBranchName(
                                name,
                                editor.nameIssue,
                                !state.isSavingEditor,
                            ) { edit(CodeBranchRules.GitLab(rules.branch.copy(name = it))) }
                        }
                        GitLabRules(rules.branch) { edit(CodeBranchRules.GitLab(it)) }
                    }

                    // Each policy of Azure DevOps is a row of the settings.
                    is CodeBranchRules.AzureDevOps -> {}
                }
                if (editor.original != null) {
                    StackButton(
                        stringResource(removeText(state.host)),
                        { isRemoving = true },
                        emphasis = ButtonEmphasis.OUTLINED,
                        enabled = !state.isSavingEditor,
                        isDestructive = true,
                    )
                }
            }
        }
    }
    if (isRemoving) {
        StackConfirmDialog(
            stringResource(Res.string.code_repo_settings_protect_remove_title, editor.branch.orEmpty()),
            stringResource(Res.string.code_repo_settings_protect_remove_message),
            stringResource(removeText(state.host)),
            onConfirm = {
                isRemoving = false
                actions.onRemoveProtection()
            },
            onDismiss = { isRemoving = false },
            isDestructive = true,
        )
    }
}

private fun removeText(host: CodeHostKind): StringResource =
    if (host == CodeHostKind.GITLAB) Res.string.code_repo_settings_protect_unprotect else Res.string.code_repo_settings_protect_remove

@Composable
private fun GitHubRules(rules: GitHubBranchProtection, onEdit: (GitHubBranchProtection) -> Unit) {
    fun SettingSection.switch(
        title: StringResource,
        isOn: Boolean,
        help: String? = null,
        change: (Boolean) -> GitHubBranchProtection,
    ) = row {
        StackToggleRow(stringResource(title), isOn, { onEdit(change(it)) }, subtitle = help, position = it)
    }
    val requireHelp = stringResource(Res.string.code_repo_settings_protect_require_pr_help, rules.branch)
    Rows(Res.string.code_repo_settings_protect_pr_section) {
        switch(
            Res.string.code_repo_settings_protect_require_pr,
            rules.requirePullRequest,
            requireHelp,
        ) { rules.copy(requirePullRequest = it) }
        if (rules.requirePullRequest) {
            row {
                CounterRow(
                    stringResource(Res.string.code_repo_settings_protect_approvals),
                    rules.requiredApprovals,
                    APPROVALS,
                    it,
                ) { count ->
                    onEdit(rules.copy(requiredApprovals = count))
                }
            }
            switch(Res.string.code_repo_settings_protect_dismiss_stale, rules.dismissStaleReviews) { rules.copy(dismissStaleReviews = it) }
            switch(
                Res.string.code_repo_settings_protect_code_owners,
                rules.requireCodeOwnerReviews,
            ) { rules.copy(requireCodeOwnerReviews = it) }
        }
    }
    Rows(Res.string.code_repo_settings_protect_checks_section) {
        switch(Res.string.code_repo_settings_protect_checks, rules.requireStatusChecks) { rules.copy(requireStatusChecks = it) }
        if (rules.requireStatusChecks) {
            switch(Res.string.code_repo_settings_protect_up_to_date, rules.requireUpToDate) { rules.copy(requireUpToDate = it) }
        }
    }
    if (rules.requireStatusChecks) {
        StackTokenField(
            stringResource(Res.string.code_repo_settings_protect_add_check),
            rules.statusChecks,
            onChange = { onEdit(rules.copy(statusChecks = it)) },
            supportingText = stringResource(Res.string.android_checks_remove_hint),
        )
    }
    Rows(Res.string.code_repo_settings_protect_rules_section, stringResource(Res.string.code_repo_settings_protect_footer)) {
        switch(Res.string.code_repo_settings_protect_conversations, rules.requireConversationResolution) {
            rules.copy(requireConversationResolution = it)
        }
        switch(Res.string.code_repo_settings_protect_linear, rules.requireLinearHistory) { rules.copy(requireLinearHistory = it) }
        switch(Res.string.code_repo_settings_protect_force_pushes, rules.allowForcePushes) { rules.copy(allowForcePushes = it) }
        switch(Res.string.code_repo_settings_protect_deletions, rules.allowDeletions) { rules.copy(allowDeletions = it) }
        switch(Res.string.code_repo_settings_protect_admins, rules.enforceAdmins) { rules.copy(enforceAdmins = it) }
    }
}

@Composable
private fun NewBranchName(
    name: TextFieldState,
    issue: SettingsEditor.Protection.NameIssue?,
    isEnabled: Boolean,
    onChange: (String) -> Unit,
) {
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(name) { snapshotFlow { name.text.toString() }.drop(1).collect { change(it) } }
    StackTextField(
        name,
        stringResource(Res.string.code_repo_settings_protect_name_field),
        supportingText = stringResource(Res.string.code_repo_settings_protect_wildcard_footer),
        errorText = when (issue) {
            SettingsEditor.Protection.NameIssue.INVALID -> stringResource(Res.string.code_repo_settings_protect_cant_save)
            SettingsEditor.Protection.NameIssue.TAKEN -> stringResource(Res.string.code_repo_settings_protect_already)
            null -> null
        },
        enabled = isEnabled,
        isMonospaced = true,
        maxLines = 1,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
}

@Composable
private fun GitLabRules(branch: GitLabProtectedBranch, onEdit: (GitLabProtectedBranch) -> Unit) {
    AccessField(Res.string.code_repo_settings_protect_allowed_merge, branch.mergeAccess) { onEdit(branch.copy(mergeAccess = it)) }
    AccessField(Res.string.code_repo_settings_protect_allowed_push, branch.pushAccess) { onEdit(branch.copy(pushAccess = it)) }
    Rows(null, stringResource(Res.string.code_repo_settings_protect_gitlab_footer)) {
        row {
            StackToggleRow(
                stringResource(Res.string.code_repo_settings_protect_force_push),
                branch.allowForcePush,
                { onEdit(branch.copy(allowForcePush = it)) },
                position = it,
            )
        }
    }
}

@Composable
private fun AccessField(label: StringResource, selected: GitLabBranchAccess, onSelect: (GitLabBranchAccess) -> Unit) {
    // Administrators only is shown when it is so, never offered.
    val options = GitLabBranchAccess.entries.filter { it != GitLabBranchAccess.ADMINS || selected == GitLabBranchAccess.ADMINS }
    val titles = options.associateWith { it.title() }
    StackDropdownField(stringResource(label), options, selected, { titles[it].orEmpty() }, onSelect)
}

private val APPROVALS = 0..6
