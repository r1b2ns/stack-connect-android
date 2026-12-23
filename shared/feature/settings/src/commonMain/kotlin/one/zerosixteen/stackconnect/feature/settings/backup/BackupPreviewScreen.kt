package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import one.zerosixteen.stackconnect.core.backup.BackupAccount
import one.zerosixteen.stackconnect.core.backup.BackupAccountEntry
import one.zerosixteen.stackconnect.core.backup.BackupCounts
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.BackupImportSelection
import one.zerosixteen.stackconnect.core.backup.BackupPayload
import one.zerosixteen.stackconnect.core.backup.BackupPreferences
import one.zerosixteen.stackconnect.core.backup.BackupPreview
import one.zerosixteen.stackconnect.core.backup.BackupSections
import one.zerosixteen.stackconnect.core.backup.ConflictChoice
import one.zerosixteen.stackconnect.core.backup.PreviewAccount
import one.zerosixteen.stackconnect.core.designsystem.component.LocalRowContainer
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.backup_export_accounts_header
import one.zerosixteen.stackconnect.core.resources.backup_export_data_header
import one.zerosixteen.stackconnect.core.resources.backup_import_account_apps
import one.zerosixteen.stackconnect.core.resources.backup_import_button
import one.zerosixteen.stackconnect.core.resources.backup_import_choice_keep_both
import one.zerosixteen.stackconnect.core.resources.backup_import_choice_replace
import one.zerosixteen.stackconnect.core.resources.backup_import_choice_skip
import one.zerosixteen.stackconnect.core.resources.backup_import_data_authenticator_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_data_favorites_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_data_home_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_data_preferences_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_data_projects_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_data_projects_summary_no_photos
import one.zerosixteen.stackconnect.core.resources.backup_import_data_push_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_accounts
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_accounts_footer
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_app_version
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_conflict
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_created
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_data_footer
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_hidden
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_profile_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_protected
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_protection
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_sign_in
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_title
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_unprotected
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_unusable
import one.zerosixteen.stackconnect.feature.settings.common.accountFacts
import one.zerosixteen.stackconnect.feature.settings.common.asDateAndTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class BackupPreviewActions(
    val onBack: () -> Unit = {},
    val onToggleAccount: (String) -> Unit = {},
    val onSelectAll: (Boolean) -> Unit = {},
    val onChoose: (String, ConflictChoice) -> Unit = { _, _ -> },
    val onToggleData: (BackupDataItem) -> Unit = {},
    val onImport: () -> Unit = {},
)

/** What the file has, to choose from. */
@Composable
internal fun BackupPreviewScreen(
    preview: BackupPreview,
    selection: BackupImportSelection,
    itemCount: Int,
    actions: BackupPreviewActions,
) = StackScaffold(
    topBar = {
        StackTopAppBar(stringResource(Res.string.backup_import_preview_title), onBack = actions.onBack, scrollBehavior = it)
    },
    bottomBar = {
        StackFlowActions(
            pluralStringResource(Res.plurals.backup_import_button, itemCount, itemCount),
            actions.onImport,
            isPrimaryEnabled = itemCount > 0,
        )
    },
) { padding ->
    StackFormColumn(padding) {
        Facts(preview)
        if (preview.accounts.isNotEmpty() || preview.hiddenAccountCount > 0) Accounts(preview, selection, actions)
        if (preview.dataItems.isNotEmpty() || preview.payload.knownProfile != null) Data(preview, selection, actions.onToggleData)
    }
}

@Composable
private fun Facts(preview: BackupPreview) = Column {
    val payload = preview.payload
    val protection =
        if (payload.passwordProtected) Res.string.backup_import_preview_protected else Res.string.backup_import_preview_unprotected
    val rows = listOf(
        Res.string.backup_import_preview_created to payload.createdAt.asDateAndTime(),
        Res.string.backup_import_preview_app_version to payload.appVersion,
        Res.string.backup_import_preview_protection to stringResource(protection),
        Res.string.backup_import_preview_accounts to (preview.accounts.size + preview.hiddenAccountCount).toString(),
    )
    rows.forEachIndexed { index, (label, value) ->
        StackListRow(stringResource(label), value = value, position = RowPosition(index, rows.size))
    }
}

@Composable
private fun Accounts(preview: BackupPreview, selection: BackupImportSelection, actions: BackupPreviewActions) = Column {
    val usable = preview.accounts.count { !it.isUnusable }
    val title = stringResource(Res.string.backup_export_accounts_header, selection.accountIds.size, preview.accounts.size)
    if (usable > 0) {
        SelectionHeader(title, selection.accountIds.size == usable, actions.onSelectAll)
    } else {
        StackSectionHeader(title)
    }
    // A chosen account that is already here has a second row, for what to do with it.
    val rows = preview.accounts.flatMap { account ->
        val hasChoice = account.isAlreadyHere && account.fileId in selection.accountIds
        listOfNotNull(account to false, (account to true).takeIf { hasChoice })
    }
    rows.forEachIndexed { index, (account, isChoice) ->
        val position = RowPosition(index, rows.size)
        if (isChoice) {
            ConflictRow(selection.choice(account.fileId), { actions.onChoose(account.fileId, it) }, position)
        } else {
            AccountRow(account, account.fileId in selection.accountIds, { actions.onToggleAccount(account.fileId) }, position)
        }
    }
    if (preview.accounts.any { it.isAlreadyHere || it.entry.needsSignIn }) {
        StackSectionFooter(stringResource(Res.string.backup_import_preview_accounts_footer))
    }
    if (preview.hiddenAccountCount > 0) {
        StackSectionFooter(stringResource(Res.string.backup_import_preview_hidden, preview.hiddenAccountCount))
    }
}

@Composable
private fun AccountRow(account: PreviewAccount, isSelected: Boolean, onToggle: () -> Unit, position: RowPosition) {
    val model = account.entry.account
    val facts = listOfNotNull(
        accountFacts(model.providerType, model.authMethod, model.role),
        model.appsBundles
            ?.takeIf { it.isNotEmpty() }
            ?.size
            ?.let { stringResource(Res.string.backup_import_account_apps, it) },
    ).joinToString(" · ")
    val notes = listOfNotNull(
        Res.string.backup_import_preview_conflict.takeIf { account.isAlreadyHere },
        Res.string.backup_import_preview_sign_in.takeIf { account.entry.needsSignIn },
    ).map { stringResource(it) }
        .joinToString(" · ")
    StackCheckRow(
        model.name,
        isSelected,
        { onToggle() },
        subtitle = listOf(facts, notes).filter { it.isNotEmpty() }.joinToString("\n"),
        note = if (account.isUnusable) stringResource(Res.string.backup_import_preview_unusable) else null,
        leading = { StackProviderTile(model.providerType) },
        enabled = !account.isUnusable,
        position = position,
    )
}

/** What to do with the account that is already here. */
@Composable
private fun ConflictRow(choice: ConflictChoice, onChoose: (ConflictChoice) -> Unit, position: RowPosition) {
    val labels = ConflictChoice.entries.associateWith { stringResource(it.label) }
    StackRow(position = position) {
        // With large text the choice is a list of rows, in the color of this one.
        CompositionLocalProvider(LocalRowContainer provides Color.Transparent) {
            StackSegmentedChoice(ConflictChoice.entries, choice, { labels.getValue(it) }, onChoose)
        }
    }
}

private val ConflictChoice.label: StringResource
    get() = when (this) {
        ConflictChoice.REPLACE -> Res.string.backup_import_choice_replace
        ConflictChoice.KEEP_BOTH -> Res.string.backup_import_choice_keep_both
        ConflictChoice.SKIP -> Res.string.backup_import_choice_skip
    }

@Composable
private fun Data(preview: BackupPreview, selection: BackupImportSelection, onToggle: (BackupDataItem) -> Unit) = Column {
    val profile = preview.payload.knownProfile
    val count = preview.dataItems.size + if (profile == null) 0 else 1
    StackSectionHeader(stringResource(Res.string.backup_export_data_header))
    preview.dataItems.forEachIndexed { index, item ->
        val style = item.style
        StackCheckRow(
            stringResource(style.title),
            item in selection.dataItems,
            { onToggle(item) },
            subtitle = preview.counts.summary(item),
            leading = { StackIconTile(style.icon, style.color) },
            position = RowPosition(index, count),
        )
    }
    profile?.let { ProfileRow(it, Res.string.backup_import_preview_profile_summary, RowPosition(count - 1, count)) }
    StackSectionFooter(stringResource(Res.string.backup_import_preview_data_footer))
}

@Composable
private fun BackupCounts.summary(item: BackupDataItem): String = when (item) {
    BackupDataItem.PROJECTS -> if (projectPhotos > 0) {
        stringResource(Res.string.backup_import_data_projects_summary, projects, projectGroups, projectPhotos)
    } else {
        stringResource(Res.string.backup_import_data_projects_summary_no_photos, projects, projectGroups)
    }

    BackupDataItem.HOME -> stringResource(Res.string.backup_import_data_home_summary, nowWidgets, homeWidgets)

    BackupDataItem.FAVORITES -> stringResource(Res.string.backup_import_data_favorites_summary, favorites)

    BackupDataItem.PUSH -> stringResource(Res.string.backup_import_data_push_summary, watchedRepositories, alertCategories)

    BackupDataItem.AUTHENTICATOR -> stringResource(Res.string.backup_import_data_authenticator_summary, authenticatorCodes)

    BackupDataItem.PREFERENCES -> stringResource(Res.string.backup_import_data_preferences_summary, replyTemplates)
}

internal val previewPayload = BackupPayload(
    createdAt = Instant.fromEpochSeconds(1_780_000_000),
    appVersion = "3.0.0",
    passwordProtected = true,
    sections = BackupSections(authenticator = emptyList(), preferences = BackupPreferences(), codeRepositories = emptyList()),
    profile = "developer",
)

internal val previewContents = BackupPreview(
    previewPayload,
    previewBackupAccounts.mapIndexed { index, account ->
        PreviewAccount(
            BackupAccountEntry(BackupAccount(account), needsSignIn = index == 1),
            existing = account.takeIf { index == 0 },
            isUnusable = index == 2,
        )
    },
    hiddenAccountCount = 1,
)

@StackScreenPreview
@Composable
private fun ContentsPreview() = PreviewTheme {
    val selection = BackupImportSelection(setOf("a", "p"), dataItems = setOf(BackupDataItem.AUTHENTICATOR))
    BackupPreviewScreen(previewContents, selection, 3, BackupPreviewActions())
}
