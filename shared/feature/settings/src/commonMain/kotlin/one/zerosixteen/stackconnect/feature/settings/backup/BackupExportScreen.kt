package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.BackupExportStep
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackChoiceDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPasswordStrength
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.files.FileType
import one.zerosixteen.stackconnect.core.files.OutgoingFile
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.android_backup_leave_message
import one.zerosixteen.stackconnect.core.resources.android_backup_saved
import one.zerosixteen.stackconnect.core.resources.android_backup_shared
import one.zerosixteen.stackconnect.core.resources.android_backup_where
import one.zerosixteen.stackconnect.core.resources.android_leave_without_saving
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.backup_export_accounts_empty
import one.zerosixteen.stackconnect.core.resources.backup_export_accounts_footer
import one.zerosixteen.stackconnect.core.resources.backup_export_accounts_header
import one.zerosixteen.stackconnect.core.resources.backup_export_button
import one.zerosixteen.stackconnect.core.resources.backup_export_data_footer
import one.zerosixteen.stackconnect.core.resources.backup_export_data_header
import one.zerosixteen.stackconnect.core.resources.backup_export_done_accounts
import one.zerosixteen.stackconnect.core.resources.backup_export_done_data
import one.zerosixteen.stackconnect.core.resources.backup_export_done_file
import one.zerosixteen.stackconnect.core.resources.backup_export_done_message
import one.zerosixteen.stackconnect.core.resources.backup_export_done_no_data
import one.zerosixteen.stackconnect.core.resources.backup_export_done_no_password
import one.zerosixteen.stackconnect.core.resources.backup_export_done_password
import one.zerosixteen.stackconnect.core.resources.backup_export_done_protection
import one.zerosixteen.stackconnect.core.resources.backup_export_done_size
import one.zerosixteen.stackconnect.core.resources.backup_export_done_title
import one.zerosixteen.stackconnect.core.resources.backup_export_failed_message
import one.zerosixteen.stackconnect.core.resources.backup_export_failed_title
import one.zerosixteen.stackconnect.core.resources.backup_export_intro
import one.zerosixteen.stackconnect.core.resources.backup_export_missing_export_without
import one.zerosixteen.stackconnect.core.resources.backup_export_missing_message
import one.zerosixteen.stackconnect.core.resources.backup_export_missing_reconnect
import one.zerosixteen.stackconnect.core.resources.backup_export_missing_title
import one.zerosixteen.stackconnect.core.resources.backup_export_no_password_message
import one.zerosixteen.stackconnect.core.resources.backup_export_no_password_title
import one.zerosixteen.stackconnect.core.resources.backup_export_not_saved_title
import one.zerosixteen.stackconnect.core.resources.backup_export_passwords_mismatch
import one.zerosixteen.stackconnect.core.resources.backup_export_profile_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_accounts
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_accounts_detail
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_authenticator
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_encrypting
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_encrypting_detail
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_encrypting_password
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_favorites
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_home
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_home_detail
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_no_password
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_preferences
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_projects
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_projects_detail
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_protected
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_push
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_push_detail
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_saving
import one.zerosixteen.stackconnect.core.resources.backup_export_progress_title
import one.zerosixteen.stackconnect.core.resources.backup_export_protect
import one.zerosixteen.stackconnect.core.resources.backup_export_protection_footer
import one.zerosixteen.stackconnect.core.resources.backup_export_protection_header
import one.zerosixteen.stackconnect.core.resources.backup_export_title
import one.zerosixteen.stackconnect.core.resources.backup_progress_account_count
import one.zerosixteen.stackconnect.core.resources.backup_progress_authenticator_detail
import one.zerosixteen.stackconnect.core.resources.backup_progress_favorites_detail
import one.zerosixteen.stackconnect.core.resources.backup_progress_item_count
import one.zerosixteen.stackconnect.core.resources.backup_progress_preferences_detail
import one.zerosixteen.stackconnect.core.resources.confirm_password
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.generate_strong_password
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.settings.common.accountFacts
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class BackupExportActions(
    val onBack: () -> Unit = {},
    val onToggleAccount: (String) -> Unit = {},
    val onSelectAll: (Boolean) -> Unit = {},
    val onToggleData: (BackupDataItem) -> Unit = {},
    val onProtect: (Boolean) -> Unit = {},
    val onToggleReveal: () -> Unit = {},
    val onGenerate: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onExport: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** `null` where files are not shared with other apps. */
    val onShare: (() -> Unit)? = null,
    val onDone: () -> Unit = {},
    val dialogs: BackupExportDialogActions = BackupExportDialogActions(),
)

internal class BackupExportDialogActions(
    val onExportWithoutMissing: () -> Unit = {},
    val onReconnect: (accountId: String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onLeave: () -> Unit = {},
    val onStay: () -> Unit = {},
)

@Composable
internal fun BackupExportScreen(
    state: BackupExportState,
    fields: BackupPasswordFields,
    canExport: Boolean,
    actions: BackupExportActions,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
) {
    val done = state.done
    // Another screen, which starts at its top.
    key(done != null) {
        StackScaffold(
            topBar = { StackTopAppBar(stringResource(Res.string.backup_export_title), onBack = actions.onBack, scrollBehavior = it) },
            snackbar = snackbar,
            bottomBar = {
                when {
                    done != null -> DoneButtons(done, actions)

                    state.isLoading -> Unit

                    else -> StackFlowActions(
                        pluralStringResource(Res.plurals.backup_export_button, state.itemCount, state.itemCount),
                        actions.onExport,
                        isPrimaryEnabled = canExport,
                    )
                }
            },
        ) { padding ->
            when {
                done != null -> FileCreated(done, padding)
                state.isLoading -> StackLoading(Modifier.padding(padding))
                else -> ExportForm(state, fields, actions, padding)
            }
        }
    }
    ExportDialogs(state.dialog, actions.dialogs)
}

@Composable
private fun ExportForm(state: BackupExportState, fields: BackupPasswordFields, actions: BackupExportActions, padding: PaddingValues) =
    StackFormColumn(padding) {
        Text(stringResource(Res.string.backup_export_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Accounts(state, actions)
        Data(state, actions.onToggleData)
        Protection(state, fields, actions)
    }

@Composable
private fun Accounts(state: BackupExportState, actions: BackupExportActions) = Column {
    val title = stringResource(Res.string.backup_export_accounts_header, state.selectedAccounts.size, state.accounts.size)
    if (state.accounts.isEmpty()) {
        StackSectionHeader(title)
        StackPlaceholderRow(stringResource(Res.string.backup_export_accounts_empty))
        return@Column
    }
    SelectionHeader(title, state.areAllAccountsSelected, actions.onSelectAll)
    state.accounts.forEachIndexed { index, account ->
        StackCheckRow(
            account.name,
            account.id in state.selectedAccounts,
            { actions.onToggleAccount(account.id) },
            subtitle = accountFacts(account.providerType, account.authMethod, account.role),
            leading = { StackProviderTile(account.providerType) },
            position = RowPosition(index, state.accounts.size),
        )
    }
    StackSectionFooter(stringResource(Res.string.backup_export_accounts_footer))
}

@Composable
private fun Data(state: BackupExportState, onToggle: (BackupDataItem) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.backup_export_data_header))
    val items = BackupDataItem.entries
    val count = items.size + if (state.profile == null) 0 else 1
    items.forEachIndexed { index, item ->
        val style = item.style
        StackCheckRow(
            stringResource(style.title),
            item in state.dataItems,
            { onToggle(item) },
            subtitle = stringResource(style.summary),
            leading = { StackIconTile(style.icon, style.color) },
            position = RowPosition(index, count),
        )
    }
    state.profile?.let { ProfileRow(it, Res.string.backup_export_profile_summary, RowPosition(count - 1, count)) }
    StackSectionFooter(stringResource(Res.string.backup_export_data_footer))
}

@Composable
private fun Protection(state: BackupExportState, fields: BackupPasswordFields, actions: BackupExportActions) = Column {
    StackSectionHeader(stringResource(Res.string.backup_export_protection_header))
    StackToggleRow(
        stringResource(Res.string.backup_export_protect),
        state.isProtected,
        actions.onProtect,
        leading = { StackIconTile(StackIcons.LockFilled, TileColors.green) },
        position = RowPosition(0, 1),
    )
    if (!state.isProtected) {
        StackMessageCard(
            stringResource(Res.string.backup_export_no_password_message),
            Modifier.padding(top = Spacing.m),
            title = stringResource(Res.string.backup_export_no_password_title),
            tone = StatusTone.WARNING,
        )
        return@Column
    }
    val differs = fields.confirmation.text.isNotEmpty() && fields.password.text.isNotEmpty() && !fields.doMatch
    StackSecretField(
        fields.password,
        stringResource(Res.string.password),
        Modifier.padding(top = Spacing.l).semantics { contentType = ContentType.NewPassword },
        supportingText = stringResource(Res.string.backup_export_protection_footer),
        imeAction = ImeAction.Next,
        onToggleReveal = actions.onToggleReveal,
    )
    StackPasswordStrength(passwordStrength(fields.password.text), Modifier.padding(vertical = Spacing.s))
    StackSecretField(
        fields.confirmation,
        stringResource(Res.string.confirm_password),
        Modifier.padding(top = Spacing.s).semantics { contentType = ContentType.NewPassword },
        errorText = stringResource(Res.string.backup_export_passwords_mismatch).takeIf { differs },
        imeAction = ImeAction.Done,
        onToggleReveal = actions.onToggleReveal,
    )
    StackButton(
        stringResource(Res.string.generate_strong_password),
        actions.onGenerate,
        Modifier.padding(vertical = Spacing.s),
        emphasis = ButtonEmphasis.TONAL,
        icon = StackIcons.Key,
    )
    // Not the one that was generated any more once the user changed it.
    state.generatedPassword?.takeIf { fields.password.text.contentEquals(it) }?.let {
        StackCopyableRow(stringResource(Res.string.password), it, actions.onCopy, isMonospaced = true, position = RowPosition(0, 1))
    }
}

@Composable
private fun FileCreated(done: BackupExportDone, padding: PaddingValues) = StackFormColumn(padding) {
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        StackIcon(
            StackIcons.CheckCircleFilled,
            contentDescription = null,
            size = Sizes.iconHero,
            tint = StatusTone.SUCCESS.colors.color,
        )
        StackStepHeader(
            stringResource(Res.string.backup_export_done_title),
            message = stringResource(Res.string.backup_export_done_message),
        )
    }
    val names = done.dataItems.sorted().map { stringResource(it.style.title) }
    val rows = listOf(
        Res.string.backup_export_done_file to done.file.name,
        Res.string.backup_export_done_accounts to done.accountCount.toString(),
        Res.string.backup_export_done_data to names.joinToString().ifEmpty { stringResource(Res.string.backup_export_done_no_data) },
        Res.string.backup_export_done_protection to stringResource(
            if (done.isProtected) Res.string.backup_export_done_password else Res.string.backup_export_done_no_password,
        ),
        Res.string.backup_export_done_size to done.file.bytes.size
            .toLong()
            .asByteCount(),
    )
    Column {
        rows.forEachIndexed { index, (label, value) ->
            StackListRow(value, overline = stringResource(label), position = RowPosition(index, rows.size))
        }
    }
    when {
        done.isSaved -> StackMessageCard(stringResource(Res.string.android_backup_saved), tone = StatusTone.SUCCESS)
        done.isSafe -> StackMessageCard(stringResource(Res.string.android_backup_shared), tone = StatusTone.INFO)
        else -> StackMessageCard(stringResource(Res.string.android_backup_where), tone = StatusTone.WARNING)
    }
}

/** Once the file is safe, closing is the main thing left to do. */
@Composable
private fun DoneButtons(done: BackupExportDone, actions: BackupExportActions) = StackFlowActions(
    primaryText = stringResource(if (done.isSafe) Res.string.done else Res.string.android_save_to_device),
    onPrimary = if (done.isSafe) actions.onDone else actions.onSave,
    secondaryText = if (done.isSafe) {
        stringResource(Res.string.android_save_to_device).takeIf { !done.isSaved }
    } else {
        stringResource(Res.string.share).takeIf { actions.onShare != null }
    },
    onSecondary = if (done.isSafe) actions.onSave else actions.onShare,
)

@Composable
private fun ExportDialogs(dialog: BackupExportDialog?, actions: BackupExportDialogActions) = when (dialog) {
    null -> {
        Unit
    }

    is BackupExportDialog.MissingCredentials -> {
        StackChoiceDialog(
            stringResource(Res.string.backup_export_missing_title),
            stringResource(Res.string.backup_export_missing_message, dialog.accounts.joinToString { it.name }),
            listOf(
                stringResource(Res.string.backup_export_missing_export_without) to actions.onExportWithoutMissing,
                stringResource(Res.string.backup_export_missing_reconnect) to { actions.onReconnect(dialog.accounts.first().id) },
            ),
            actions.onCancel,
        )
    }

    BackupExportDialog.Failed -> {
        StackConfirmDialog(
            stringResource(Res.string.backup_export_failed_title),
            stringResource(Res.string.backup_export_failed_message),
            stringResource(Res.string.try_again),
            actions.onRetry,
            actions.onCancel,
        )
    }

    BackupExportDialog.NotSaved -> {
        StackConfirmDialog(
            stringResource(Res.string.backup_export_not_saved_title),
            stringResource(Res.string.android_backup_leave_message),
            stringResource(Res.string.android_leave_without_saving),
            actions.onLeave,
            actions.onStay,
            isDestructive = true,
        )
    }
}

/** Covers the app while the file is made. */
@Composable
internal fun BackupExportRunning(state: BackupExportState, run: RunProgress<BackupExportStep>) {
    val accounts = state.selectedAccounts.size
    val items = state.dataItems.size
    val subtitle = listOfNotNull(
        if (accounts > 0) pluralStringResource(Res.plurals.backup_progress_account_count, accounts, accounts) else null,
        if (items > 0) pluralStringResource(Res.plurals.backup_progress_item_count, items, items) else null,
        stringResource(
            if (state.isProtected) Res.string.backup_export_progress_protected else Res.string.backup_export_progress_no_password,
        ),
    ).joinToString(" · ")
    TrackedScreen(AnalyticsScreen.BACKUP_EXPORT_PROGRESS) {
        BackupRunning(
            Res.string.backup_export_progress_title,
            subtitle,
            StackIcons.UploadFile,
            TileColors.blue,
            run,
            text = { it.text(accounts, state.isProtected) },
        )
    }
}

@Composable
private fun BackupExportStep.text(accountCount: Int, isProtected: Boolean): StepText = when (this) {
    BackupExportStep.ACCOUNTS -> StepText(
        stringResource(Res.string.backup_export_progress_accounts),
        pluralStringResource(Res.plurals.backup_export_progress_accounts_detail, accountCount, accountCount),
    )

    BackupExportStep.PROJECTS -> stepText(Res.string.backup_export_progress_projects, Res.string.backup_export_progress_projects_detail)

    BackupExportStep.HOME -> stepText(Res.string.backup_export_progress_home, Res.string.backup_export_progress_home_detail)

    BackupExportStep.FAVORITES -> stepText(Res.string.backup_export_progress_favorites, Res.string.backup_progress_favorites_detail)

    BackupExportStep.PUSH -> stepText(Res.string.backup_export_progress_push, Res.string.backup_export_progress_push_detail)

    BackupExportStep.AUTHENTICATOR -> stepText(
        Res.string.backup_export_progress_authenticator,
        Res.string.backup_progress_authenticator_detail,
    )

    BackupExportStep.PREFERENCES -> stepText(Res.string.backup_export_progress_preferences, Res.string.backup_progress_preferences_detail)

    BackupExportStep.ENCRYPTING -> stepText(
        if (isProtected) Res.string.backup_export_progress_encrypting_password else Res.string.backup_export_progress_encrypting,
        Res.string.backup_export_progress_encrypting_detail,
    )

    BackupExportStep.SAVING -> StepText(stringResource(Res.string.backup_export_progress_saving), detail = null)
}

@Composable
internal fun stepText(title: StringResource, detail: StringResource?) = StepText(stringResource(title), detail?.let { stringResource(it) })

internal val previewBackupAccounts = listOf(
    AccountModel("a", "Northwind Studio", ProviderType.APPLE, Instant.fromEpochSeconds(0), role = AccountRole.DEVELOPER),
    AccountModel("p", "Trailhead Play", ProviderType.GOOGLE_PLAY, Instant.fromEpochSeconds(0)),
    AccountModel("g", "Fabrikam", ProviderType.GITHUB, Instant.fromEpochSeconds(0), authMethod = AccountAuthMethod.ACCESS_TOKEN),
)

internal val previewExport = BackupExportState(
    isLoading = false,
    accounts = previewBackupAccounts,
    selectedAccounts = setOf("a", "p"),
    profile = "developer",
)

@StackScreenPreview
@Composable
private fun ExportPreview() = PreviewTheme {
    BackupExportScreen(previewExport, BackupPasswordFields(), canExport = false, BackupExportActions())
}

@StackScreenPreview
@Composable
private fun UnprotectedPreview() = PreviewTheme {
    val state = previewExport.copy(accounts = emptyList(), selectedAccounts = emptySet(), isProtected = false)
    BackupExportScreen(state, BackupPasswordFields(), canExport = true, BackupExportActions())
}

@StackScreenPreview
@Composable
private fun DonePreview() = PreviewTheme {
    val file = OutgoingFile("StackConnect-2026-12-20.scbackup", ByteArray(24_000), FileType.BACKUP)
    val done = BackupExportDone(file, 2, setOf(BackupDataItem.PROJECTS, BackupDataItem.HOME), isProtected = true)
    BackupExportScreen(previewExport.copy(done = done), BackupPasswordFields(), canExport = true, BackupExportActions(onShare = {}))
}
