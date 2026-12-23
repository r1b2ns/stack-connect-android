package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRowButtons
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.AzureDevOpsSettings
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingsPermission
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitLabAccessLevel
import one.zerosixteen.stackconnect.core.model.GitLabMergeMethod
import one.zerosixteen.stackconnect.core.model.GitLabSettings
import one.zerosixteen.stackconnect.core.model.GitLabSquashOption
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_decrease
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_active_count
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_build
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_comments
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_creator_vote
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_file_size
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_merge_strategy
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_min_reviewers
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_no_limit
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_policies_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_policy_count
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_reset_on_push
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_reviewers
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_work_items
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_forking_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_approval_rules
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_approvals_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_branch_summary
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_features_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_merge_method
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_protect_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_rules_count
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_merge_methods
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_off
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_plan_button
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_plan_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_plan_share_intro
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_plan_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_rulesets_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_access
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_approvals
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_branch_policies
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_branch_protection
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_features
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_merge_requests
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_protected_branches
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_pull_requests
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_repository
import one.zerosixteen.stackconnect.core.resources.increase
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.share_link
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.rememberTextSharer
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.refs.BranchPickerDialog
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// What only one host has.

internal fun LazyListScope.gitHubSections(
    settings: CodeRepositorySettings,
    own: GitHubSettings,
    state: SettingsState,
    actions: SettingsActions,
) {
    // It says nothing for a public repository or for one of a person.
    val canFork = own.isOrganizationOwned && settings.visibility != CodeRepositoryVisibility.PUBLIC
    val features = listOfNotNull(
        CodeSettingFlag.ISSUES,
        CodeSettingFlag.PROJECTS,
        CodeSettingFlag.WIKI,
        CodeSettingFlag.DISCUSSIONS,
        CodeSettingFlag.FORKING.takeIf { canFork },
        CodeSettingFlag.WEB_COMMIT_SIGNOFF,
    )
    settingSection(
        "features",
        Res.string.code_repo_settings_section_features,
        footer = if (canFork) ({ stringResource(Res.string.code_repo_settings_forking_footer) }) else null,
    ) { flags(settings, state, actions, *features.toTypedArray()) }
    settingSection("pull requests", Res.string.code_repo_settings_section_pull_requests) {
        row {
            EditorSetting(
                stringResource(Res.string.code_repo_settings_merge_methods),
                own.merge.methods.joinToString(", ") { method -> method.shortName },
                "merge_methods",
                state,
                it,
                icon = StackIcons.Merge,
            ) { actions.onOpenEditor(SettingsEditor.MergeMethods(own.merge)) }
        }
        flags(
            settings,
            state,
            actions,
            CodeSettingFlag.AUTO_MERGE,
            CodeSettingFlag.DELETE_BRANCH_ON_MERGE,
            CodeSettingFlag.SUGGEST_UPDATE_BRANCH,
        )
    }
    if (own.protectionNeedsPaidPlan) {
        item(key = "plan") {
            Column {
                StackSectionHeader(stringResource(Res.string.code_repo_settings_section_branch_protection))
                PlanCard(Modifier.padding(horizontal = screenMargin()))
            }
        }
    } else {
        branchProtection(settings, own, state, actions)
    }
    settingSection("access", Res.string.code_repo_settings_section_access) {
        flags(
            settings,
            state,
            actions,
            CodeSettingFlag.DEPENDABOT_ALERTS,
            CodeSettingFlag.SECRET_SCANNING,
            CodeSettingFlag.PUSH_PROTECTION,
        )
    }
}

/** A limit of the plan. The people who can change it are often others: the page can be shared. */
@Composable
internal fun PlanCard(modifier: Modifier = Modifier) {
    val browser = LocalUriHandler.current
    val tracker = LocalAnalyticsTracker.current
    val share = rememberTextSharer()
    val request = stringResource(Res.string.code_repo_settings_plan_share_intro) + "\n" + GITHUB_PLANS

    fun tap(button: AnalyticsButton) = tracker?.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.CODE_REPOSITORY_SETTINGS))
    StackMessageCard(
        stringResource(Res.string.code_repo_settings_plan_message),
        modifier,
        title = stringResource(Res.string.code_repo_settings_plan_title),
        icon = StackIcons.Lock,
        actions = {
            StackButton(stringResource(Res.string.code_repo_settings_plan_button), {
                tap(AnalyticsButton.OPEN_REPOSITORY_SETTINGS_ON_WEB)
                browser.openUri(GITHUB_PLANS)
            }, emphasis = ButtonEmphasis.TEXT)
            StackButton(stringResource(Res.string.share_link), {
                tap(AnalyticsButton.SHARE_LINK)
                share(request, "")
            }, emphasis = ButtonEmphasis.TEXT)
        },
    )
}

private const val GITHUB_PLANS = "https://github.com/pricing"

private fun LazyListScope.branchProtection(
    settings: CodeRepositorySettings,
    own: GitHubSettings,
    state: SettingsState,
    actions: SettingsActions,
) = settingSection(
    "protection",
    Res.string.code_repo_settings_section_branch_protection,
    footer = { stringResource(Res.string.code_repo_settings_rulesets_footer) },
) {
    settings.defaultBranch?.let { branch ->
        row {
            val value = own.defaultBranchProtection.summary()
            EditorSetting(branch, value, SettingsViewModel.PROTECTION, state, it, icon = StackIcons.GitBranch) {
                actions.onOpenEditor(SettingsEditor.Protection(branch))
            }
        }
    }
    own.activeRulesets?.let { count ->
        row {
            LinkSetting(
                RULESETS,
                pluralStringResource(Res.plurals.code_repo_settings_active_count, count, count),
                it,
                actions.onOpenRulesets,
            )
        }
    }
}

/** Something that is changed on the website only. */
@Composable
private fun LinkSetting(title: String, value: String, position: RowPosition, onOpen: () -> Unit) = StackListRow(
    title,
    subtitle = value,
    trailing = { StackIcon(StackIcons.OpenInNew, contentDescription = null) },
    onClick = onOpen,
    position = position,
)

internal fun LazyListScope.gitLabSections(
    settings: CodeRepositorySettings,
    own: GitLabSettings,
    state: SettingsState,
    actions: SettingsActions,
) {
    settingSection(
        "features",
        Res.string.code_repo_settings_section_features,
        footer = { stringResource(Res.string.code_repo_settings_gitlab_features_footer) },
    ) {
        own.features.forEach { (feature, level) ->
            row {
                val levels = GitLabAccessLevel.entries.map { option -> option to option.title() }
                ChoiceSetting(feature.title(), levels, level, feature.key, state, it) { chosen ->
                    actions.onChange(CodeSettingChange.GitLabAccess(feature, chosen))
                }
            }
        }
    }
    settingSection("merge requests", Res.string.code_repo_settings_section_merge_requests) {
        row {
            val methods = GitLabMergeMethod.entries.map { option -> option to option.title() }
            val title = stringResource(Res.string.code_repo_settings_gitlab_merge_method)
            ChoiceSetting(title, methods, own.mergeMethod, "merge_method", state, it) { chosen ->
                actions.onChange(CodeSettingChange.GitLabMerge(chosen))
            }
        }
        row {
            val options = GitLabSquashOption.entries.map { option -> option to option.title() }
            ChoiceSetting(SQUASH, options, own.squashOption, "squash_option", state, it) { chosen ->
                actions.onChange(CodeSettingChange.GitLabSquash(chosen))
            }
        }
        flags(
            settings,
            state,
            actions,
            CodeSettingFlag.PIPELINE_MUST_SUCCEED,
            CodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS,
            CodeSettingFlag.ALL_THREADS_RESOLVED,
            CodeSettingFlag.REMOVE_SOURCE_BRANCH,
            CodeSettingFlag.AUTOCLOSE_ISSUES,
        )
    }
    protectedBranches(own, state, actions)
    approvals(own, actions)
}

private fun LazyListScope.protectedBranches(own: GitLabSettings, state: SettingsState, actions: SettingsActions) =
    settingSection("protected", Res.string.code_repo_settings_section_protected_branches) {
        own.protectedBranches?.forEach { branch ->
            row {
                val summary =
                    stringResource(
                        Res.string.code_repo_settings_gitlab_branch_summary,
                        branch.pushAccess.title(),
                        branch.mergeAccess.title(),
                    )
                EditorSetting(branch.name, summary, "protected ${branch.name}", state, it, icon = StackIcons.GitBranch) {
                    actions.onOpenEditor(SettingsEditor.Protection(branch.name))
                }
            }
        }
        if (own.protectedBranches != null && state.canEdit()) {
            row {
                StackListRow(
                    stringResource(Res.string.code_repo_settings_gitlab_protect_branch),
                    leading = { StackIcon(StackIcons.Add, contentDescription = null) },
                    onClick = { actions.onOpenEditor(SettingsEditor.Protection(branch = null)) },
                    position = it,
                )
            }
        }
    }

private fun LazyListScope.approvals(own: GitLabSettings, actions: SettingsActions) = settingSection(
    "approvals",
    Res.string.code_repo_settings_section_approvals,
    footer = if (own.approvalsNeedPaidPlan) ({ stringResource(Res.string.code_repo_settings_gitlab_approvals_footer) }) else null,
) {
    val count = own.approvalRules
    if (own.approvalsNeedPaidPlan) {
        row {
            StackListRow(
                stringResource(Res.string.code_repo_settings_gitlab_approval_rules),
                trailing = { StackTag("Premium", icon = StackIcons.Lock) },
                position = it,
            )
        }
    } else if (count != null) {
        row {
            LinkSetting(
                stringResource(Res.string.code_repo_settings_gitlab_approval_rules),
                pluralStringResource(Res.plurals.code_repo_settings_gitlab_rules_count, count, count),
                it,
                actions.onOpenOnHost,
            )
        }
    }
}

internal fun LazyListScope.azureSections(
    settings: CodeRepositorySettings,
    own: AzureDevOpsSettings,
    state: SettingsState,
    actions: SettingsActions,
) {
    settingSection(
        "policies",
        Res.string.code_repo_settings_section_branch_policies,
        footer = { stringResource(Res.string.code_repo_settings_azure_policies_footer) },
    ) {
        row { PolicyBranch(own, state, actions, it) }
        state.policies.value?.let { policies(it, state, actions) }
    }
    if (state.policies.value == null) {
        item(key = "policies state") {
            val problem = state.policies.problem
            if (problem == null) {
                StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
            } else {
                ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetryPolicies)
            }
        }
    }
    settingSection("repository", Res.string.code_repo_settings_section_repository) {
        flags(settings, state, actions, CodeSettingFlag.CASE_ENFORCEMENT)
        row {
            LockedSetting(
                stringResource(Res.string.code_repo_settings_azure_file_size),
                own.maximumFileSize?.let(::fileLimit) ?: stringResource(Res.string.code_repo_settings_azure_no_limit),
                it,
            )
        }
    }
}

/** The branch the policies below are for: the default one first, then those that have policies, then the others. */
@Composable
private fun PolicyBranch(own: AzureDevOpsSettings, state: SettingsState, actions: SettingsActions, position: RowPosition) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    StackListRow(
        stringResource(Res.string.code_repo_settings_branch),
        subtitle = state.policyBranch ?: stringResource(Res.string.loading),
        leading = { StackIcon(StackIcons.GitBranch, contentDescription = null) },
        trailing = { StackIcon(StackIcons.ExpandMore, contentDescription = null) },
        onClick = { isOpen = true },
        enabled = state.branches.value != null,
        position = position,
    )
    if (isOpen) {
        val branches = state.branches.value.orEmpty().sortedBy {
            when {
                it.isDefault -> 0
                (own.branchPolicyCounts?.get(it.name) ?: 0) > 0 -> 1
                else -> 2
            }
        }
        val rows = branches.map { branch ->
            val count = own.branchPolicyCounts?.get(branch.name) ?: 0
            branch.copy(
                about = if (count > 0) pluralStringResource(Res.plurals.code_repo_settings_azure_policy_count, count, count) else null,
                date = null,
            )
        }
        BranchPickerDialog(
            rows,
            rows.firstOrNull { it.name == state.policyBranch }?.reference,
            onSelect = {
                isOpen = false
                actions.onShowPolicies(it.name)
            },
            onDismiss = { isOpen = false },
            isNested = false,
        )
    }
}

private fun SettingSection.policies(policies: AzureBranchPolicies, state: SettingsState, actions: SettingsActions) {
    fun switch(
        key: PolicyKey,
        title: StringResource,
        isOn: Boolean,
        change: (AzureBranchPolicies, Boolean) -> AzureBranchPolicies,
    ) = row {
        SwitchSetting(stringResource(title), isOn, key.key, state, it, state.canEdit(CodeSettingsPermission.EDIT_POLICIES)) { value ->
            actions.onChangePolicies(key.key) { known -> change(known, value) }
        }
    }
    switch(PolicyKey.REVIEWERS, Res.string.code_repo_settings_azure_min_reviewers, policies.requireMinimumReviewers) { known, isOn ->
        known.copy(requireMinimumReviewers = isOn)
    }
    if (policies.requireMinimumReviewers) {
        row { Reviewers(policies.minimumReviewers, state, actions, it) }
        switch(PolicyKey.CREATOR_VOTE, Res.string.code_repo_settings_azure_creator_vote, policies.creatorVoteCounts) { known, isOn ->
            known.copy(creatorVoteCounts = isOn)
        }
        switch(PolicyKey.RESET_ON_PUSH, Res.string.code_repo_settings_azure_reset_on_push, policies.resetOnSourcePush) { known, isOn ->
            known.copy(resetOnSourcePush = isOn)
        }
    }
    switch(PolicyKey.WORK_ITEMS, Res.string.code_repo_settings_azure_work_items, policies.requireLinkedWorkItems) { known, isOn ->
        known.copy(requireLinkedWorkItems = isOn)
    }
    switch(PolicyKey.COMMENTS, Res.string.code_repo_settings_azure_comments, policies.requireCommentResolution) { known, isOn ->
        known.copy(requireCommentResolution = isOn)
    }
    row {
        EditorSetting(
            stringResource(Res.string.code_repo_settings_azure_merge_strategy),
            policies.mergeTypes
                ?.sorted()
                ?.map { type -> type.shortName() }
                ?.joinToString(", ")
                ?: stringResource(Res.string.code_repo_settings_off),
            PolicyKey.MERGE_TYPES.key,
            state,
            it,
            state.canEdit(CodeSettingsPermission.EDIT_POLICIES),
        ) { actions.onOpenEditor(SettingsEditor.MergeTypes(policies.branch, policies.mergeTypes)) }
    }
    policies.builds.forEach { build ->
        row {
            SwitchSetting(
                build.name ?: stringResource(Res.string.code_repo_settings_azure_build),
                build.isEnabled,
                build.key,
                state,
                it,
                state.canEdit(CodeSettingsPermission.EDIT_POLICIES),
                build.summary(),
            ) { isOn ->
                actions.onChangePolicies(build.key) { known ->
                    known.copy(builds = known.builds.map { one -> if (one.id == build.id) one.copy(isEnabled = isOn) else one })
                }
            }
        }
    }
}

/** Each tap is a save, so the buttons wait for the one before. */
@Composable
private fun Reviewers(count: Int, state: SettingsState, actions: SettingsActions, position: RowPosition) {
    val title = stringResource(Res.string.code_repo_settings_azure_reviewers)
    if (!state.canEdit(CodeSettingsPermission.EDIT_POLICIES)) return LockedSetting(title, count.toString(), position)
    val key = PolicyKey.REVIEWER_COUNT.key
    val save = state.saveState(key)
    CounterRow(title, count, REVIEWERS, position, (save as? SaveState.Failed)?.message, isEnabled = save !is SaveState.Saving) { value ->
        actions.onChangePolicies(key) { it.copy(minimumReviewers = value) }
    }
}

/** A small number with a button for less and one for more. */
@Composable
internal fun CounterRow(
    title: String,
    count: Int,
    range: IntRange,
    position: RowPosition,
    problem: String? = null,
    isEnabled: Boolean = true,
    onChange: (Int) -> Unit,
) = StackRow(
    position = position,
    trailing = {
        StackRowButtons {
            StackIconButton(
                StackIcons.Remove,
                stringResource(Res.string.android_decrease),
                { onChange(count - 1) },
                enabled = isEnabled && count > range.first,
            )
            Text(
                count.toString(),
                Modifier.widthIn(min = COUNT_WIDTH).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            StackIconButton(
                StackIcons.Add,
                stringResource(Res.string.increase),
                { onChange(count + 1) },
                enabled = isEnabled && count < range.last,
            )
        }
    },
    supporting = problem?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
    name = title,
) { Text(title) }

private val REVIEWERS = 1..10
private val COUNT_WIDTH = 24.dp
