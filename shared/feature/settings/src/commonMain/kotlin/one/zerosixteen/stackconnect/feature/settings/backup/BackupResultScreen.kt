package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.BackupImportReport
import one.zerosixteen.stackconnect.core.backup.ImportOutcome
import one.zerosixteen.stackconnect.core.backup.ImportedAccount
import one.zerosixteen.stackconnect.core.backup.ImportedData
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.navigation.BackupFollowUp
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.android_backup_push_kept
import one.zerosixteen.stackconnect.core.resources.backup_import_back_to_selection
import one.zerosixteen.stackconnect.core.resources.backup_import_result_app_lock
import one.zerosixteen.stackconnect.core.resources.backup_import_result_attention
import one.zerosixteen.stackconnect.core.resources.backup_import_result_checking
import one.zerosixteen.stackconnect.core.resources.backup_import_result_dropped_repositories
import one.zerosixteen.stackconnect.core.resources.backup_import_result_dropped_widgets
import one.zerosixteen.stackconnect.core.resources.backup_import_result_finish
import one.zerosixteen.stackconnect.core.resources.backup_import_result_finish_footer
import one.zerosixteen.stackconnect.core.resources.backup_import_result_imported
import one.zerosixteen.stackconnect.core.resources.backup_import_result_invalid_credentials
import one.zerosixteen.stackconnect.core.resources.backup_import_result_not_imported
import one.zerosixteen.stackconnect.core.resources.backup_import_result_reason_later
import one.zerosixteen.stackconnect.core.resources.backup_import_result_reason_reconnect
import one.zerosixteen.stackconnect.core.resources.backup_import_result_reason_sign_in
import one.zerosixteen.stackconnect.core.resources.backup_import_result_reconnect
import one.zerosixteen.stackconnect.core.resources.backup_import_result_sign_in
import one.zerosixteen.stackconnect.core.resources.backup_import_result_skipped
import one.zerosixteen.stackconnect.core.resources.backup_import_result_storage_failed
import one.zerosixteen.stackconnect.core.resources.backup_import_result_summary
import one.zerosixteen.stackconnect.core.resources.backup_import_result_summary_total
import one.zerosixteen.stackconnect.core.resources.backup_import_result_title
import one.zerosixteen.stackconnect.core.resources.backup_import_result_unavailable_items
import one.zerosixteen.stackconnect.core.resources.backup_import_stopped_message
import one.zerosixteen.stackconnect.core.resources.backup_import_stopped_title
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.settings.audit.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class BackupResultActions(
    val onFix: (AccountToFix) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onBackToSelection: () -> Unit = {},
    val onDone: () -> Unit = {},
)

/** What came over, what needs the user and what is left to do. */
@Composable
internal fun BackupResultScreen(
    report: BackupImportReport,
    attention: List<AccountToFix>,
    isChecking: Boolean,
    actions: BackupResultActions,
    followUps: List<BackupFollowUp> = emptyList(),
) = ResultFrame(
    bottomBar = { StackFlowActions(stringResource(Res.string.done), actions.onDone) },
) {
    val summary = stringResource(
        Res.string.backup_import_result_summary,
        report.importedCount,
        pluralStringResource(Res.plurals.backup_import_result_summary_total, report.totalCount, report.totalCount),
    )
    val tone = if (report.failedCount == 0) StatusTone.SUCCESS else StatusTone.WARNING
    Column(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        StackIcon(
            if (report.failedCount == 0) StackIcons.CheckCircleFilled else StackIcons.WarningFilled,
            contentDescription = null,
            size = Sizes.iconHero,
            tint = tone.colors.color,
        )
        StackStepHeader(summary)
    }
    if (attention.isNotEmpty() || isChecking) NeedsAttention(attention, isChecking, actions.onFix)
    Imported(report)
    NotImported(report)
    Notes(report)
    // Without push there is nothing to finish: the settings of the alerts wait in silence.
    val hasPush = LocalHasPush.current
    if (hasPush && followUps.isNotEmpty()) {
        Column {
            StackSectionHeader(stringResource(Res.string.backup_import_result_finish))
            followUps.forEach { it.Content(report.hasPendingPush) }
            StackSectionFooter(stringResource(Res.string.backup_import_result_finish_footer))
        }
    } else if (hasPush && report.hasPendingPush) {
        StackMessageCard(stringResource(Res.string.android_backup_push_kept), tone = StatusTone.INFO)
    }
}

@Composable
private fun ResultFrame(bottomBar: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) = StackScaffold(
    // No way back: what was imported is here now.
    topBar = { StackTopAppBar(stringResource(Res.string.backup_import_result_title), onBack = null, scrollBehavior = it) },
    bottomBar = bottomBar,
) { StackFormColumn(it, content = content) }

@Composable
private fun NeedsAttention(rows: List<AccountToFix>, isChecking: Boolean, onFix: (AccountToFix) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.backup_import_result_attention))
    val count = rows.size + if (isChecking) 1 else 0
    rows.forEachIndexed { index, row ->
        StackListRow(
            row.account.name,
            subtitle = stringResource(row.reason.text),
            leading = { StackProviderTile(row.account.providerType) },
            badge = row.reason.button?.let { button ->
                { StackButton(stringResource(button), { onFix(row) }, emphasis = ButtonEmphasis.TEXT) }
            },
            position = RowPosition(index, count),
        )
    }
    if (isChecking) {
        val label = stringResource(Res.string.backup_import_result_checking)
        StackListRow(label, leading = { StackProgress(label) }, position = RowPosition(count - 1, count))
    }
}

private val AccountToFix.Reason.text: StringResource
    get() = when (this) {
        AccountToFix.Reason.SIGN_IN -> Res.string.backup_import_result_reason_sign_in
        AccountToFix.Reason.RECONNECT -> Res.string.backup_import_result_reason_reconnect
        AccountToFix.Reason.LATER -> Res.string.backup_import_result_reason_later
    }

private val AccountToFix.Reason.button: StringResource?
    get() = when (this) {
        AccountToFix.Reason.SIGN_IN -> Res.string.backup_import_result_sign_in
        AccountToFix.Reason.RECONNECT -> Res.string.backup_import_result_reconnect
        AccountToFix.Reason.LATER -> null
    }

@Composable
private fun Imported(report: BackupImportReport) {
    val accounts = report.accounts.filter { it.outcome == ImportOutcome.IMPORTED }
    val data = report.data.filter { it.outcome == ImportOutcome.IMPORTED }
    val count = accounts.size + data.size
    if (count == 0) return
    Column {
        StackSectionHeader(stringResource(Res.string.backup_import_result_imported))
        accounts.forEachIndexed { index, result ->
            StackListRow(
                result.account?.name ?: result.name,
                subtitle = result.provider.style.name,
                leading = { StackProviderTile(result.provider) },
                position = RowPosition(index, count),
            )
        }
        data.forEachIndexed { index, result -> DataRow(result.item, null, RowPosition(accounts.size + index, count)) }
    }
}

@Composable
private fun NotImported(report: BackupImportReport) {
    val accounts = report.accounts.filter { it.outcome != ImportOutcome.IMPORTED }
    val data = report.data.filter { it.outcome != ImportOutcome.IMPORTED }
    val count = accounts.size + data.size
    if (count == 0) return
    Column {
        StackSectionHeader(stringResource(Res.string.backup_import_result_not_imported))
        accounts.forEachIndexed { index, result ->
            StackListRow(
                result.name,
                subtitle = stringResource(result.outcome.reason),
                leading = { StackProviderTile(result.provider) },
                position = RowPosition(index, count),
            )
        }
        data.forEachIndexed { index, result ->
            DataRow(result.item, stringResource(result.outcome.reason), RowPosition(accounts.size + index, count))
        }
    }
}

@Composable
private fun DataRow(item: BackupDataItem, note: String?, position: RowPosition) {
    val style = item.style
    StackListRow(
        stringResource(style.title),
        subtitle = note,
        leading = { StackIconTile(style.icon, style.color) },
        position = position,
    )
}

private val ImportOutcome.reason: StringResource
    get() = when (this) {
        ImportOutcome.SKIPPED -> Res.string.backup_import_result_skipped
        ImportOutcome.INVALID_CREDENTIALS -> Res.string.backup_import_result_invalid_credentials
        ImportOutcome.STORAGE_FAILED, ImportOutcome.IMPORTED -> Res.string.backup_import_result_storage_failed
    }

@Composable
private fun Notes(report: BackupImportReport) {
    val notes = listOfNotNull(
        report.unavailableProjectItems.note(Res.string.backup_import_result_unavailable_items),
        report.droppedWidgets.note(Res.string.backup_import_result_dropped_widgets),
        report.droppedWatchedRepositories.note(Res.string.backup_import_result_dropped_repositories),
        if (report.appLockNotApplied) stringResource(Res.string.backup_import_result_app_lock) else null,
    )
    if (notes.isNotEmpty()) Column { notes.forEach { StackNoticeRow(it) } }
}

@Composable
private fun Int.note(text: StringResource): String? = if (this > 0) stringResource(text, this) else null

/** This device refused to write: everything is as it was. */
@Composable
internal fun ImportStopped(actions: BackupResultActions) = ResultFrame(
    bottomBar = {
        StackFlowActions(
            stringResource(Res.string.try_again),
            actions.onRetry,
            secondaryText = stringResource(Res.string.backup_import_back_to_selection),
            onSecondary = actions.onBackToSelection,
        )
    },
) {
    StackMessageCard(
        stringResource(Res.string.backup_import_stopped_message),
        title = stringResource(Res.string.backup_import_stopped_title),
        tone = StatusTone.ERROR,
    )
}

private val previewReport = BackupImportReport(
    accounts = previewBackupAccounts.mapIndexed { index, account ->
        ImportedAccount(
            account.id,
            account.name,
            account.providerType,
            if (index == 2) ImportOutcome.INVALID_CREDENTIALS else ImportOutcome.IMPORTED,
            account.takeIf { index != 2 },
            needsSignIn = index == 1,
            choice = null,
        )
    },
    data = listOf(ImportedData(BackupDataItem.PROJECTS, ImportOutcome.IMPORTED)),
    unavailableProjectItems = 2,
    hasPendingPush = true,
)

@StackScreenPreview
@Composable
private fun ResultPreview() = PreviewTheme {
    val toFix = listOf(AccountToFix(previewBackupAccounts[1], AccountToFix.Reason.SIGN_IN))
    BackupResultScreen(previewReport, toFix, isChecking = true, BackupResultActions())
}

@StackScreenPreview
@Composable
private fun StoppedPreview() = PreviewTheme { ImportStopped(BackupResultActions()) }
