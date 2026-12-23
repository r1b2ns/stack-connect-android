package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.backup.BackupImportStep
import one.zerosixteen.stackconnect.core.backup.ConflictChoice
import one.zerosixteen.stackconnect.core.backup.ImportOutcome
import one.zerosixteen.stackconnect.core.backup.PreviewAccount
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackChoiceDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNumberedStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.BackupFollowUp
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.android_backup_too_large_message
import one.zerosixteen.stackconnect.core.resources.android_backup_too_large_title
import one.zerosixteen.stackconnect.core.resources.android_open_google_play
import one.zerosixteen.stackconnect.core.resources.backup_import_another_file
import one.zerosixteen.stackconnect.core.resources.backup_import_choose_another
import one.zerosixteen.stackconnect.core.resources.backup_import_choose_file
import one.zerosixteen.stackconnect.core.resources.backup_import_connect_manually
import one.zerosixteen.stackconnect.core.resources.backup_import_forgot_message
import one.zerosixteen.stackconnect.core.resources.backup_import_forgot_password
import one.zerosixteen.stackconnect.core.resources.backup_import_forgot_title
import one.zerosixteen.stackconnect.core.resources.backup_import_import_account
import one.zerosixteen.stackconnect.core.resources.backup_import_newer_message
import one.zerosixteen.stackconnect.core.resources.backup_import_newer_title
import one.zerosixteen.stackconnect.core.resources.backup_import_not_abackup_message
import one.zerosixteen.stackconnect.core.resources.backup_import_not_abackup_title
import one.zerosixteen.stackconnect.core.resources.backup_import_open
import one.zerosixteen.stackconnect.core.resources.backup_import_opening
import one.zerosixteen.stackconnect.core.resources.backup_import_password_footer
import one.zerosixteen.stackconnect.core.resources.backup_import_password_title
import one.zerosixteen.stackconnect.core.resources.backup_import_pick_footer
import one.zerosixteen.stackconnect.core.resources.backup_import_pick_step1
import one.zerosixteen.stackconnect.core.resources.backup_import_pick_step2
import one.zerosixteen.stackconnect.core.resources.backup_import_pick_step3
import one.zerosixteen.stackconnect.core.resources.backup_import_pick_title
import one.zerosixteen.stackconnect.core.resources.backup_import_preview_accounts
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts_invalid
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts_not_saved
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts_running
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_accounts_some_failed
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_authenticator
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_favorites
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_finishing
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_finishing_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_from
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_home
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_home_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_preferences
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_preparing
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_preparing_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_projects
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_projects_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_push
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_push_detail
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_imported
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_importing
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_invalid
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_not_saved
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_replaced
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_sign_in
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_status_skipped
import one.zerosixteen.stackconnect.core.resources.backup_import_progress_title
import one.zerosixteen.stackconnect.core.resources.backup_import_result_storage_failed
import one.zerosixteen.stackconnect.core.resources.backup_import_title
import one.zerosixteen.stackconnect.core.resources.backup_import_unreadable_message
import one.zerosixteen.stackconnect.core.resources.backup_import_unreadable_title
import one.zerosixteen.stackconnect.core.resources.backup_import_wrong_password
import one.zerosixteen.stackconnect.core.resources.backup_progress_account_count
import one.zerosixteen.stackconnect.core.resources.backup_progress_authenticator_detail
import one.zerosixteen.stackconnect.core.resources.backup_progress_favorites_detail
import one.zerosixteen.stackconnect.core.resources.backup_progress_item_count
import one.zerosixteen.stackconnect.core.resources.backup_progress_preferences_detail
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.waiting
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.settings.audit.title
import one.zerosixteen.stackconnect.feature.settings.common.asDateAndTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class BackupImportActions(
    val onClose: () -> Unit = {},
    val onChooseFile: () -> Unit = {},
    val onOpen: () -> Unit = {},
    val onBackToPick: () -> Unit = {},
    val onForgotPassword: () -> Unit = {},
    val onToggleReveal: () -> Unit = {},
    val preview: BackupPreviewActions = BackupPreviewActions(),
    val result: BackupResultActions = BackupResultActions(),
    val dialogs: BackupImportDialogActions = BackupImportDialogActions(),
)

internal class BackupImportDialogActions(
    val onImportAccount: () -> Unit = {},
    val onConnectManually: () -> Unit = {},
    val onOpenStore: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** The whole flow: each phase takes the place of the one before. */
@Composable
internal fun BackupImportScreen(
    state: BackupImportState,
    password: TextFieldState,
    actions: BackupImportActions,
    followUps: List<BackupFollowUp> = emptyList(),
) {
    when (state.phase) {
        BackupImportPhase.PICK -> TrackedScreen(AnalyticsScreen.BACKUP_IMPORT) { ChooseFile(actions) }

        BackupImportPhase.OPENING -> ImportFrame(actions.onClose, isClosing = true) {
            StackLoading(Modifier.padding(it), stringResource(Res.string.backup_import_opening))
        }

        BackupImportPhase.PASSWORD -> Password(state, password, actions)

        BackupImportPhase.PREVIEW -> state.preview?.let { preview ->
            StackBackHandler(onBack = actions.onBackToPick)
            TrackedScreen(AnalyticsScreen.BACKUP_IMPORT_PREVIEW) {
                BackupPreviewScreen(preview, state.selection, state.itemCount, actions.preview)
            }
        }

        // What was chosen stays behind the cover of the import.
        BackupImportPhase.RUNNING -> state.run?.let { run ->
            StackBackHandler {}
            TrackedScreen(AnalyticsScreen.BACKUP_IMPORT_PROGRESS) { BackupImportRunning(state, run) }
        }

        BackupImportPhase.STOPPED -> TrackedScreen(AnalyticsScreen.BACKUP_IMPORT_RESULT) {
            StackBackHandler(onBack = actions.result.onBackToSelection)
            ImportStopped(actions.result)
        }

        BackupImportPhase.DONE -> state.report?.let { report ->
            StackBackHandler(onBack = actions.result.onDone)
            TrackedScreen(AnalyticsScreen.BACKUP_IMPORT_RESULT) {
                BackupResultScreen(report, state.attention, state.isCheckingAccounts, actions.result, followUps)
            }
        }
    }
    ImportDialogs(state.dialog, actions)
}

@Composable
private fun ImportFrame(
    onClose: () -> Unit,
    isClosing: Boolean,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.backup_import_title),
            onBack = onClose,
            scrollBehavior = it,
            isClose = isClosing,
        )
    },
    bottomBar = bottomBar,
    content = content,
)

@Composable
private fun ChooseFile(actions: BackupImportActions) {
    StackBackHandler(onBack = actions.onClose)
    ImportFrame(
        actions.onClose,
        isClosing = true,
        bottomBar = { StackFlowActions(stringResource(Res.string.backup_import_choose_file), actions.onChooseFile) },
    ) { padding ->
        StackFormColumn(padding) {
            StackIconTile(StackIcons.Download, TileColors.green, size = Sizes.iconHero)
            StackStepHeader(stringResource(Res.string.backup_import_pick_title))
            Column {
                listOf(
                    Res.string.backup_import_pick_step1,
                    Res.string.backup_import_pick_step2,
                    Res.string.backup_import_pick_step3,
                ).forEachIndexed { index, step -> StackNumberedStepRow(index + 1, stringResource(step)) }
                StackSectionFooter(stringResource(Res.string.backup_import_pick_footer))
            }
        }
    }
}

@Composable
private fun Password(state: BackupImportState, password: TextFieldState, actions: BackupImportActions) {
    ProtectedWindow()
    StackBackHandler(onBack = actions.onBackToPick)
    TrackedScreen(AnalyticsScreen.BACKUP_IMPORT) {
        ImportFrame(
            actions.onBackToPick,
            isClosing = false,
            bottomBar = {
                StackFlowActions(
                    stringResource(Res.string.backup_import_open),
                    actions.onOpen,
                    isPrimaryEnabled = password.text.isNotEmpty(),
                )
            },
        ) { padding ->
            StackFormColumn(padding) {
                StackIconTile(StackIcons.LockFilled, TileColors.green, size = Sizes.iconHero)
                StackStepHeader(stringResource(Res.string.backup_import_password_title))
                Text(
                    state.fileName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                StackSecretField(
                    password,
                    stringResource(Res.string.password),
                    Modifier.semantics { contentType = ContentType.Password },
                    supportingText = stringResource(Res.string.backup_import_password_footer),
                    errorText = stringResource(Res.string.backup_import_wrong_password).takeIf { state.isPasswordWrong },
                    imeAction = ImeAction.Go,
                    onToggleReveal = actions.onToggleReveal,
                    onImeAction = actions.onOpen,
                )
                if (state.isPasswordWrong) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        StackButton(
                            stringResource(Res.string.backup_import_another_file),
                            actions.onChooseFile,
                            emphasis = ButtonEmphasis.TONAL,
                        )
                        StackButton(
                            stringResource(Res.string.backup_import_forgot_password),
                            actions.onForgotPassword,
                            emphasis = ButtonEmphasis.TEXT,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportDialogs(dialog: BackupImportDialog?, actions: BackupImportActions) = when (dialog) {
    null -> {
        Unit
    }

    BackupImportDialog.ACCOUNT_EXPORT -> {
        StackChoiceDialog(
            stringResource(Res.string.backup_import_not_abackup_title),
            stringResource(Res.string.backup_import_not_abackup_message),
            listOf(
                stringResource(Res.string.backup_import_import_account) to actions.dialogs.onImportAccount,
                stringResource(Res.string.backup_import_choose_another) to actions.onChooseFile,
            ),
            actions.dialogs.onClose,
        )
    }

    BackupImportDialog.UNREADABLE -> {
        StackConfirmDialog(
            stringResource(Res.string.backup_import_unreadable_title),
            stringResource(Res.string.backup_import_unreadable_message),
            stringResource(Res.string.backup_import_choose_another),
            actions.onChooseFile,
            actions.dialogs.onClose,
        )
    }

    BackupImportDialog.TOO_LARGE -> {
        StackConfirmDialog(
            stringResource(Res.string.android_backup_too_large_title),
            stringResource(Res.string.android_backup_too_large_message, MAX_BACKUP_MEGABYTES),
            stringResource(Res.string.backup_import_choose_another),
            actions.onChooseFile,
            actions.dialogs.onClose,
        )
    }

    BackupImportDialog.NEWER_VERSION -> {
        StackConfirmDialog(
            stringResource(Res.string.backup_import_newer_title),
            stringResource(Res.string.backup_import_newer_message),
            stringResource(Res.string.android_open_google_play),
            actions.dialogs.onOpenStore,
            actions.dialogs.onClose,
        )
    }

    BackupImportDialog.FORGOT_PASSWORD -> {
        StackBottomSheet(actions.dialogs.onClose, title = stringResource(Res.string.backup_import_forgot_title)) {
            Column(Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.l)) {
                Text(
                    stringResource(Res.string.backup_import_forgot_message),
                    Modifier.padding(bottom = Spacing.l),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StackListRow(
                    stringResource(Res.string.backup_import_another_file),
                    leading = { StackIcon(StackIcons.Folder, contentDescription = null) },
                    onClick = actions.onChooseFile,
                    position = RowPosition(0, 2),
                )
                StackListRow(
                    stringResource(Res.string.backup_import_connect_manually),
                    leading = { StackIcon(StackIcons.PersonFilled, contentDescription = null) },
                    onClick = actions.dialogs.onConnectManually,
                    position = RowPosition(1, 2),
                )
            }
        }
    }
}

/** Covers the app while the import writes. */
@Composable
private fun BackupImportRunning(state: BackupImportState, run: BackupImportRun) {
    val date = state.preview
        ?.payload
        ?.createdAt
        ?.asDateAndTime()
        .orEmpty()
    val subtitle = listOf(
        stringResource(Res.string.backup_import_progress_from, date),
        pluralStringResource(Res.plurals.backup_progress_item_count, state.itemCount, state.itemCount),
    ).joinToString(" · ")
    val accounts = state.preview
        ?.accounts
        .orEmpty()
        .filter { it.fileId in state.selection.accountIds }
    BackupRunning(
        Res.string.backup_import_progress_title,
        subtitle,
        StackIcons.Download,
        TileColors.green,
        run.progress,
        text = { it.text(run) },
        extra = if (accounts.size > 1) {
            { RunningAccounts(accounts, run) }
        } else {
            null
        },
    )
}

@Composable
private fun RunningAccounts(accounts: List<PreviewAccount>, run: BackupImportRun) = Column {
    StackSectionHeader(stringResource(Res.string.backup_import_preview_accounts))
    accounts.forEachIndexed { index, account ->
        val isRunning = account.fileId in run.accounts && run.accounts[account.fileId] == null
        StackListRow(
            account.entry.account.name,
            subtitle = stringResource(statusText(account.fileId, run)),
            leading = { StackProviderTile(account.entry.account.providerType) },
            trailing = if (isRunning) {
                { StackProgress(stringResource(Res.string.backup_import_progress_status_importing)) }
            } else {
                null
            },
            position = RowPosition(index, accounts.size),
        )
    }
}

private fun statusText(fileId: String, run: BackupImportRun): StringResource {
    if (fileId !in run.accounts) return Res.string.waiting
    val result = run.accounts[fileId] ?: return Res.string.backup_import_progress_status_importing
    return when (result.outcome) {
        ImportOutcome.SKIPPED -> Res.string.backup_import_progress_status_skipped

        ImportOutcome.INVALID_CREDENTIALS -> Res.string.backup_import_progress_status_invalid

        ImportOutcome.STORAGE_FAILED -> Res.string.backup_import_progress_status_not_saved

        ImportOutcome.IMPORTED -> when {
            result.needsSignIn -> Res.string.backup_import_progress_status_sign_in
            result.choice == ConflictChoice.REPLACE -> Res.string.backup_import_progress_status_replaced
            else -> Res.string.backup_import_progress_status_imported
        }
    }
}

@Composable
private fun BackupImportStep.text(run: BackupImportRun): StepText {
    val state = run.progress.state(this)
    val texts = when (this) {
        BackupImportStep.PREPARING -> stepText(
            Res.string.backup_import_progress_preparing,
            Res.string.backup_import_progress_preparing_detail,
        )

        BackupImportStep.ACCOUNTS -> StepText(stringResource(Res.string.backup_import_progress_accounts), accountsDetail(state, run))

        BackupImportStep.FAVORITES -> stepText(
            Res.string.backup_import_progress_favorites,
            Res.string.backup_progress_favorites_detail,
        )

        BackupImportStep.PROJECTS -> stepText(
            Res.string.backup_import_progress_projects,
            Res.string.backup_import_progress_projects_detail,
        )

        BackupImportStep.HOME -> stepText(Res.string.backup_import_progress_home, Res.string.backup_import_progress_home_detail)

        BackupImportStep.PUSH -> stepText(Res.string.backup_import_progress_push, Res.string.backup_import_progress_push_detail)

        BackupImportStep.AUTHENTICATOR -> stepText(
            Res.string.backup_import_progress_authenticator,
            Res.string.backup_progress_authenticator_detail,
        )

        BackupImportStep.PREFERENCES -> stepText(
            Res.string.backup_import_progress_preferences,
            Res.string.backup_progress_preferences_detail,
        )

        BackupImportStep.FINISHING -> stepText(
            Res.string.backup_import_progress_finishing,
            Res.string.backup_import_progress_finishing_detail,
        )
    }
    val hasOwnWarning = this == BackupImportStep.ACCOUNTS
    if (state != StepState.WARNING || hasOwnWarning) return texts
    return StepText(texts.title, stringResource(Res.string.backup_import_result_storage_failed))
}

@Composable
private fun accountsDetail(state: StepState, run: BackupImportRun): String {
    val failed = run.finishedAccounts.filter { it.outcome.isFailure }
    return when (state) {
        StepState.PENDING -> stringResource(Res.string.backup_import_progress_accounts_detail)

        StepState.ACTIVE -> stringResource(Res.string.backup_import_progress_accounts_running, run.accountNumber, run.accountCount)

        else -> when {
            failed.isEmpty() -> {
                pluralStringResource(Res.plurals.backup_progress_account_count, run.accountCount, run.accountCount)
            }

            failed.size > 1 -> {
                stringResource(Res.string.backup_import_progress_accounts_some_failed)
            }

            failed.single().outcome == ImportOutcome.INVALID_CREDENTIALS -> {
                stringResource(Res.string.backup_import_progress_accounts_invalid, failed.single().name)
            }

            else -> {
                stringResource(Res.string.backup_import_progress_accounts_not_saved, failed.single().name)
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun ChooseFilePreview() = PreviewTheme { BackupImportScreen(BackupImportState(), TextFieldState(), BackupImportActions()) }

@StackScreenPreview
@Composable
private fun WrongPasswordPreview() = PreviewTheme {
    val state = BackupImportState(BackupImportPhase.PASSWORD, fileName = "StackConnect-2026-12-20.scbackup", isPasswordWrong = true)
    BackupImportScreen(state, TextFieldState("wrong"), BackupImportActions())
}
