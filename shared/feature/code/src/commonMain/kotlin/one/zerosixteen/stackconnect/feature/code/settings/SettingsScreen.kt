package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingFlagValue
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.CodeSettingsPermission
import one.zerosixteen.stackconnect.core.model.GitHubMergeMessage
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubMergeTitle
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitHubSquashMessage
import one.zerosixteen.stackconnect.core.model.GitHubSquashTitle
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.alerts_on_your_devices
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_archived_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_ask_for_access
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_general_footer
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_default_branch
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_description
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_archive_owner
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_name
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_no_branches
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_none
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_admin_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_admin_partial
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_admin_partial_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_admin_role
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_admin_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_open_on_web
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_permission_disable
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_permission_edit_policies
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_permission_rename
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_push_protection_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_read_only_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_saving
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_danger
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_section_general
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_topics
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_unarchive_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_update_token
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_website
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_action
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_action
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_confirm_message
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_confirm_title
import one.zerosixteen.stackconnect.core.resources.code_repository_settings_import_header
import one.zerosixteen.stackconnect.core.resources.code_repository_settings_import_imported_footer
import one.zerosixteen.stackconnect.core.resources.code_repository_settings_import_not_imported_footer
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.feature.code.common.MissingPermission
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.explanation
import one.zerosixteen.stackconnect.feature.code.common.label
import one.zerosixteen.stackconnect.feature.code.diff.change
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class SettingsActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onUpdateToken: () -> Unit = {},
    /** To the page of the repository, where the people with more access are. */
    val onAskForAccess: () -> Unit = {},
    /** `null`: this copy of the app has no push alerts. */
    val onOpenPush: (() -> Unit)? = {},
    val onOpenEditor: (SettingsEditor) -> Unit = {},
    val onChange: (CodeSettingChange) -> Unit = {},
    val onShowPolicies: (String) -> Unit = {},
    val onRetryPolicies: () -> Unit = {},
    val onChangePolicies: (key: String, (AzureBranchPolicies) -> AzureBranchPolicies) -> Unit = { _, _ -> },
    val onImport: () -> Unit = {},
    val onStopImporting: () -> Unit = {},
    val onOpenOnHost: () -> Unit = {},
    val onOpenRulesets: () -> Unit = {},
)

@Composable
internal fun SettingsScreen(state: SettingsState, actions: SettingsActions, snackbar: StackSnackbarState) = StackScaffold(
    topBar = {
        StackLargeTopAppBar(
            stringResource(Res.string.code_repo_settings_title),
            it,
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
        )
    },
    kind = ScreenKind.TOP_LEVEL,
    snackbar = snackbar,
) { padding ->
    StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
        PartContent(state.settings, actions.onRetry, actions.onUpdateToken, padding) { settings ->
            SettingsList(settings, state, actions, padding)
        }
    }
}

@Composable
private fun SettingsList(settings: CodeRepositorySettings, state: SettingsState, actions: SettingsActions, padding: PaddingValues) {
    var isArchiving by rememberSaveable { mutableStateOf(false) }
    var isLeaving by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "header") { Header(settings, state) }
        state.settings.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
        }
        item(key = "banner") { Banner(settings, state, actions) }
        actions.onOpenPush?.let { onOpen ->
            settingSection("push", title = null) {
                row {
                    StackListRow(
                        stringResource(Res.string.push),
                        subtitle = stringResource(Res.string.alerts_on_your_devices),
                        leading = { StackIcon(StackIcons.NotificationsFilled, contentDescription = null) },
                        onClick = onOpen,
                        position = it,
                    )
                }
            }
        }
        general(settings, state, actions)
        when (val own = settings.hostSettings) {
            is CodeHostSettings.GitHub -> gitHubSections(settings, own.settings, state, actions)
            is CodeHostSettings.GitLab -> gitLabSections(settings, own.settings, state, actions)
            is CodeHostSettings.AzureDevOps -> azureSections(settings, own.settings, state, actions)
        }
        dangerZone(settings, state, actions) { isArchiving = true }
        account(state, actions) { isLeaving = true }
        if (state.webUrl != null) {
            item(key = "host") {
                StackExternalLink(
                    stringResource(Res.string.code_repo_settings_open_on_web, state.host.displayName),
                    actions.onOpenOnHost,
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                )
            }
        }
    }
    if (isArchiving) {
        ArchiveDialog(state.host, settings.isArchived, onConfirm = {
            isArchiving = false
            actions.onChange(CodeSettingChange.Archived(!settings.isArchived))
        }, onDismiss = { isArchiving = false })
    }
    if (isLeaving) {
        StackConfirmDialog(
            stringResource(Res.string.code_repositories_stop_importing_confirm_title, settings.name),
            stringResource(Res.string.code_repositories_stop_importing_confirm_message),
            stringResource(Res.string.code_repositories_stop_importing_action),
            onConfirm = {
                isLeaving = false
                actions.onStopImporting()
            },
            onDismiss = { isLeaving = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun Header(settings: CodeRepositorySettings, state: SettingsState) = Row(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    StackProviderTile(state.host.providerType, size = TILE)
    Column(Modifier.weight(1f)) {
        Text(settings.name, style = MaterialTheme.typography.titleMedium)
        Text(
            listOf(state.host.displayName, state.owner).filter { it.isNotEmpty() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isLargeText) settings.roleName?.let { StackTag(it) }
    }
    if (!isLargeText) settings.roleName?.let { StackTag(it) }
}

/** At most one: what keeps the person from changing the settings. */
@Composable
private fun Banner(settings: CodeRepositorySettings, state: SettingsState, actions: SettingsActions) =
    Column(Modifier.padding(horizontal = screenMargin()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        when {
            state.access == CodeSettingsAccess.READ_ONLY_TOKEN -> {
                StackMessageCard(
                    stringResource(MissingPermission(state.host, CodeHostWrite.SETTINGS).explanation().first),
                    title = stringResource(Res.string.code_repo_settings_read_only_title),
                    tone = StatusTone.WARNING,
                    icon = StackIcons.Key,
                    actions = {
                        StackButton(
                            stringResource(Res.string.code_repo_settings_update_token),
                            actions.onUpdateToken,
                            emphasis = ButtonEmphasis.TEXT,
                        )
                    },
                )
            }

            state.access == CodeSettingsAccess.NOT_ADMIN -> {
                AccessCard(
                    Res.string.code_repo_settings_not_admin_title,
                    settings.roleName?.let { stringResource(Res.string.code_repo_settings_not_admin_role, it) }
                        ?: stringResource(Res.string.code_repo_settings_not_admin_message),
                    state,
                    actions,
                )
            }

            settings.deniedPermissions.isNotEmpty() -> {
                val denied = settings.deniedPermissions.map { stringResource(it.words) }.joinToString(", ")
                AccessCard(
                    Res.string.code_repo_settings_not_admin_partial_title,
                    stringResource(Res.string.code_repo_settings_not_admin_partial, denied),
                    state,
                    actions,
                )
            }
        }
        if (settings.isArchived) {
            StackMessageCard(stringResource(Res.string.code_repo_settings_archived_footer), icon = StackIcons.Archive)
        }
    }

@Composable
private fun AccessCard(title: StringResource, message: String, state: SettingsState, actions: SettingsActions) = StackMessageCard(
    message,
    title = stringResource(title),
    icon = StackIcons.Group,
    actions = {
        if (state.webUrl != null) {
            StackButton(
                stringResource(Res.string.code_repo_settings_ask_for_access),
                actions.onAskForAccess,
                emphasis = ButtonEmphasis.TEXT,
            )
        }
    },
)

private val CodeSettingsPermission.words: StringResource
    get() = when (this) {
        CodeSettingsPermission.RENAME -> Res.string.code_repo_settings_permission_rename
        CodeSettingsPermission.EDIT_POLICIES -> Res.string.code_repo_settings_permission_edit_policies
        CodeSettingsPermission.DISABLE -> Res.string.code_repo_settings_permission_disable
    }

private fun LazyListScope.general(settings: CodeRepositorySettings, state: SettingsState, actions: SettingsActions) = settingSection(
    "general",
    Res.string.code_repo_settings_section_general,
    footer = if (state.host == CodeHostKind.AZURE_DEV_OPS) {
        { stringResource(Res.string.code_repo_settings_azure_general_footer) }
    } else {
        null
    },
) {
    fun text(field: SettingText, title: StringResource, icon: DrawableResource, permission: CodeSettingsPermission? = null) = row {
        val value = field.of(settings)
        EditorSetting(
            stringResource(title),
            (
                if (field ==
                    SettingText.HOMEPAGE
                ) {
                    value.withoutScheme()
                } else {
                    value
                }
            ).ifEmpty { stringResource(Res.string.code_repo_settings_none) },
            field.change("").key,
            state,
            it,
            state.canEdit(permission),
            icon,
        ) { actions.onOpenEditor(SettingsEditor.Text(field, value)) }
    }
    text(SettingText.NAME, Res.string.code_repo_settings_name, StackIcons.Edit, CodeSettingsPermission.RENAME)
    if (state.host != CodeHostKind.AZURE_DEV_OPS) {
        text(SettingText.DESCRIPTION, Res.string.code_repo_settings_description, StackIcons.Description)
    }
    if (state.host == CodeHostKind.GITHUB) text(SettingText.HOMEPAGE, Res.string.code_repo_settings_website, StackIcons.Language)
    settings.topics?.let { topics ->
        row {
            val title = stringResource(Res.string.code_repo_settings_topics)
            EditorSetting(title, topics.topicsSummary(), "topics", state, it, icon = StackIcons.Sell) {
                actions.onOpenEditor(SettingsEditor.Topics(topics))
            }
        }
    }
    row {
        EditorSetting(
            stringResource(Res.string.code_repo_settings_default_branch),
            settings.defaultBranch ?: stringResource(Res.string.code_repo_settings_no_branches),
            "default_branch",
            state,
            it,
            state.canEdit(CodeSettingsPermission.EDIT_POLICIES),
            StackIcons.GitBranch,
        ) { actions.onOpenEditor(SettingsEditor.DefaultBranch(settings.defaultBranch)) }
    }
    flags(settings, state, actions, CodeSettingFlag.TEMPLATE)
}

/** The switches of these flags, for those the repository has. */
internal fun SettingSection.flags(
    settings: CodeRepositorySettings,
    state: SettingsState,
    actions: SettingsActions,
    vararg wanted: CodeSettingFlag,
) = wanted.forEach { flag ->
    val value = settings.flags.firstOrNull { it.flag == flag } ?: return@forEach
    row {
        val help = if (flag == CodeSettingFlag.PUSH_PROTECTION) stringResource(Res.string.code_repo_settings_push_protection_help) else null
        val permission = CodeSettingsPermission.EDIT_POLICIES.takeIf { flag == CodeSettingFlag.CASE_ENFORCEMENT }
        SwitchSetting(flag.title(), value.isOn, flag.key, state, it, state.canEdit(permission), help) { isOn ->
            actions.onChange(CodeSettingChange.Flag(flag, isOn))
        }
    }
}

private fun LazyListScope.dangerZone(
    settings: CodeRepositorySettings,
    state: SettingsState,
    actions: SettingsActions,
    onArchive: () -> Unit,
) {
    val words = state.host.archiveWords
    val needsOwner = state.host == CodeHostKind.GITLAB && !settings.canArchive && state.access == CodeSettingsAccess.CAN_EDIT
    settingSection("danger", Res.string.code_repo_settings_section_danger, footer = {
        listOfNotNull(
            settings.roleName?.takeIf { needsOwner }?.let { stringResource(Res.string.code_repo_settings_gitlab_archive_owner, it) },
            stringResource(words.footer),
        ).joinToString(" ")
    }) {
        settings.visibility?.let { visibility ->
            row {
                EditorSetting(
                    stringResource(Res.string.code_repo_settings_visibility),
                    stringResource(visibility.label),
                    "visibility",
                    state,
                    it,
                    icon = StackIcons.Visibility,
                    isDestructive = true,
                ) { actions.onOpenEditor(SettingsEditor.Visibility(visibility, visibilitiesOf(state.host, visibility))) }
            }
        }
        row { ArchiveRow(stringResource(if (settings.isArchived) words.restore else words.archive), state, it, onArchive) }
    }
}

@Composable
private fun ArchiveRow(title: String, state: SettingsState, position: RowPosition, onArchive: () -> Unit) {
    val canArchive = state.canArchive()
    val save = state.saveState("archived")
    StackRow(
        action = if (canArchive) RowAction.Click(null, onArchive) else RowAction.None,
        position = position,
        enabled = save !is SaveState.Saving,
        leading = { StackIcon(StackIcons.Archive, contentDescription = null) },
        trailing = when {
            save is SaveState.Saving -> ({ StackProgress(save.label) })
            canArchive -> null
            else -> ({ StackIcon(StackIcons.Lock, contentDescription = null, size = Sizes.iconSmall) })
        },
        supporting = (save as? SaveState.Failed)?.let { { Text(it.message, color = MaterialTheme.colorScheme.error) } },
    ) { Text(title, color = if (canArchive) MaterialTheme.colorScheme.error else Color.Unspecified) }
}

@Composable
private fun ArchiveDialog(host: CodeHostKind, isArchived: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val words = host.archiveWords
    val action = stringResource(if (isArchived) words.restore else words.archive)
    StackConfirmDialog(
        "$action?",
        stringResource(if (isArchived) Res.string.code_repo_settings_unarchive_message else words.message),
        action,
        onConfirm,
        onDismiss,
        isDestructive = !isArchived,
    )
}

private fun LazyListScope.account(state: SettingsState, actions: SettingsActions, onLeave: () -> Unit) {
    val isImported = state.isImported ?: return
    settingSection("account", Res.string.code_repository_settings_import_header, footer = {
        stringResource(
            if (isImported) {
                Res.string.code_repository_settings_import_imported_footer
            } else {
                Res.string.code_repository_settings_import_not_imported_footer
            },
        )
    }) {
        row {
            StackRow(
                action = RowAction.Click(null) { if (isImported) onLeave() else actions.onImport() },
                position = it,
                enabled = !state.isImporting,
                leading = { StackIcon(if (isImported) StackIcons.Remove else StackIcons.Add, contentDescription = null) },
                trailing = if (state.isImporting) {
                    { StackProgress(stringResource(Res.string.code_repo_settings_saving)) }
                } else {
                    null
                },
            ) {
                Text(
                    stringResource(
                        if (isImported) Res.string.code_repositories_stop_importing_action else Res.string.code_repositories_import_action,
                    ),
                    color = if (isImported) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private val TILE = 44.dp

internal val previewSettings = CodeRepositorySettings(
    name = "trailhead-ios",
    description = "Hiking maps that work offline.",
    homepage = "https://northwind.example",
    topics = listOf("maps", "offline", "hiking"),
    defaultBranch = "main",
    visibility = CodeRepositoryVisibility.PRIVATE,
    roleName = "Admin",
    access = CodeSettingsAccess.CAN_EDIT,
    canArchive = true,
    flags = CodeSettingFlag.entries.map { CodeSettingFlagValue(it, isOn = it.ordinal % 2 == 0) },
    hostSettings = CodeHostSettings.GitHub(
        GitHubSettings(
            GitHubMergeSettings(
                allowMergeCommit = true,
                allowSquashMerge = true,
                squashTitle = GitHubSquashTitle.PULL_REQUEST_TITLE,
                squashMessage = GitHubSquashMessage.COMMIT_MESSAGES,
                mergeTitle = GitHubMergeTitle.MERGE_MESSAGE,
                mergeMessage = GitHubMergeMessage.PULL_REQUEST_TITLE,
            ),
            isOrganizationOwned = true,
            activeRulesets = 1,
        ),
    ),
)

private val previewState = SettingsState(
    CodeHostKind.GITHUB,
    "northwind-labs",
    Part(previewSettings, isLoading = false),
    webUrl = "https://github.com/northwind-labs/trailhead-ios/settings",
    isImported = true,
)

@StackScreenPreview
@Composable
private fun SettingsPreview() = PreviewTheme {
    val state = previewState.copy(saving = setOf("wiki"), failed = setOf("discussions", "name"))
    SettingsScreen(state, SettingsActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun ReadOnlySettingsPreview() = PreviewTheme {
    SettingsScreen(previewState.copy(access = CodeSettingsAccess.READ_ONLY_TOKEN), SettingsActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun VisibilityPreview() = PreviewTheme {
    val options = visibilitiesOf(CodeHostKind.GITHUB, CodeRepositoryVisibility.PRIVATE)
    val editor = SettingsEditor.Visibility(CodeRepositoryVisibility.PRIVATE, options, CodeRepositoryVisibility.PUBLIC)
    SettingsEditorDialog(editor, previewState, EditorActions())
}

@StackScreenPreview
@Composable
private fun ProtectionPreview() = PreviewTheme {
    val rules = newRules(CodeHostKind.GITHUB, "main")
    SettingsEditorDialog(SettingsEditor.Protection("main", Part(rules, isLoading = false), rules), previewState, EditorActions())
}
