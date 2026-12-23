package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditStorageStats
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.always
import one.zerosixteen.stackconnect.core.resources.android_audit_encrypted
import one.zerosixteen.stackconnect.core.resources.android_audit_telemetry_recorded
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.days
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_entire_log
import one.zerosixteen.stackconnect.core.resources.delete_entire_log_now
import one.zerosixteen.stackconnect.core.resources.events_8d14
import one.zerosixteen.stackconnect.core.resources.events_are_deleted_permanently_new_ones
import one.zerosixteen.stackconnect.core.resources.events_older_than_the_chosen_period_are
import one.zerosixteen.stackconnect.core.resources.excluded_from_icloud_backups_and_never
import one.zerosixteen.stackconnect.core.resources.full_bodies
import one.zerosixteen.stackconnect.core.resources.imported_files
import one.zerosixteen.stackconnect.core.resources.keep_records_for
import one.zerosixteen.stackconnect.core.resources.network_requests
import one.zerosixteen.stackconnect.core.resources.oldest
import one.zerosixteen.stackconnect.core.resources.only_on_this_device_never_sent_to
import one.zerosixteen.stackconnect.core.resources.recording_cant_be_paused_the_audit_only
import one.zerosixteen.stackconnect.core.resources.records_the_content_sent_and_received
import one.zerosixteen.stackconnect.core.resources.reduce_and_delete
import one.zerosixteen.stackconnect.core.resources.reducing_to_days_deletes_events_recorded
import one.zerosixteen.stackconnect.core.resources.retention
import one.zerosixteen.stackconnect.core.resources.space_used
import one.zerosixteen.stackconnect.core.resources.storage
import one.zerosixteen.stackconnect.core.resources.telemetry_and_crashes
import one.zerosixteen.stackconnect.core.resources.what_is_recorded
import one.zerosixteen.stackconnect.core.resources.where_it_is_stored
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asDate
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class RetentionActions(
    val onBack: () -> Unit = {},
    val onChoose: (AuditRetention) -> Unit = {},
    val onReduce: () -> Unit = {},
    val onBodies: (Boolean) -> Unit = {},
    val onAskToDelete: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

@Composable
internal fun RetentionScreen(
    state: RetentionState,
    actions: RetentionActions,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
) {
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.retention), onBack = actions.onBack, scrollBehavior = it) },
        snackbar = snackbar,
    ) { padding ->
        StackFormColumn(padding) {
            Period(state, actions)
            Recorded(state.recordsBodies, actions.onBodies)
            Storage(state)
            Where()
            Column {
                StackButton(
                    stringResource(Res.string.delete_entire_log_now),
                    actions.onAskToDelete,
                    Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.OUTLINED,
                    isDestructive = true,
                    enabled = state.stats.eventCount > 0,
                )
                StackSectionFooter(stringResource(Res.string.events_are_deleted_permanently_new_ones))
            }
        }
    }
    if (state.asksToDelete) {
        StackConfirmDialog(
            stringResource(Res.string.delete_entire_log),
            stringResource(Res.string.events_are_deleted_permanently_new_ones),
            stringResource(Res.string.delete),
            actions.onDelete,
            actions.onCancel,
            isDestructive = true,
        )
    }
}

@Composable
private fun Period(state: RetentionState, actions: RetentionActions) = Column {
    StackSectionHeader(stringResource(Res.string.keep_records_for))
    Column(Modifier.selectableGroup()) {
        AuditRetention.entries.forEachIndexed { index, retention ->
            StackRadioRow(
                stringResource(Res.string.days, retention.days),
                retention == (state.reduction?.to ?: state.retention),
                { actions.onChoose(retention) },
                position = RowPosition(index, AuditRetention.entries.size),
            )
        }
    }
    state.reduction?.let { reduction ->
        StackMessageCard(
            stringResource(
                Res.string.reducing_to_days_deletes_events_recorded,
                reduction.to.days,
                reduction.eventCount,
                reduction.before.asDate(),
            ),
            Modifier.padding(top = Spacing.m),
            tone = StatusTone.WARNING,
        ) {
            StackButton(stringResource(Res.string.cancel), actions.onCancel, emphasis = ButtonEmphasis.TEXT)
            StackButton(
                stringResource(Res.string.reduce_and_delete),
                actions.onReduce,
                emphasis = ButtonEmphasis.TEXT,
                isDestructive = true,
            )
        }
    }
    StackSectionFooter(stringResource(Res.string.events_older_than_the_chosen_period_are))
}

@Composable
private fun Recorded(recordsBodies: Boolean, onChange: (Boolean) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.what_is_recorded))
    StackToggleRow(
        stringResource(Res.string.full_bodies),
        recordsBodies,
        onChange,
        subtitle = stringResource(Res.string.records_the_content_sent_and_received),
        position = RowPosition(0, 4),
    )
    val always = stringResource(Res.string.always)
    StackListRow(stringResource(Res.string.network_requests), subtitle = always, position = RowPosition(1, 4))
    StackListRow(
        stringResource(Res.string.telemetry_and_crashes),
        // Not what Google's libraries put on the network: the app cannot see that.
        subtitle = stringResource(Res.string.android_audit_telemetry_recorded),
        position = RowPosition(2, 4),
    )
    StackListRow(stringResource(Res.string.imported_files), subtitle = always, position = RowPosition(3, 4))
    StackSectionFooter(stringResource(Res.string.recording_cant_be_paused_the_audit_only))
}

@Composable
private fun Storage(state: RetentionState) = Column {
    StackSectionHeader(stringResource(Res.string.storage))
    val rows = listOf(
        Res.string.events_8d14 to state.stats.eventCount.toString(),
        Res.string.space_used to state.stats.byteCount.asByteCount(),
        Res.string.oldest to (state.stats.oldestDate?.asDate() ?: "—"),
    )
    rows.forEachIndexed { index, (name, value) ->
        StackListRow(stringResource(name), value = value, position = RowPosition(index, rows.size))
    }
}

@Composable
private fun Where() = Column {
    StackSectionHeader(stringResource(Res.string.where_it_is_stored))
    StackNoticeRow(stringResource(Res.string.only_on_this_device_never_sent_to), icon = StackIcons.Smartphone)
    StackNoticeRow(stringResource(Res.string.excluded_from_icloud_backups_and_never), icon = StackIcons.ShieldLock)
    StackNoticeRow(stringResource(Res.string.android_audit_encrypted), icon = StackIcons.Lock)
}

@StackScreenPreview
@Composable
private fun RetentionPreview() = PreviewTheme {
    val date = Instant.fromEpochSeconds(1_780_000_000)
    val state = RetentionState(
        stats = AuditStorageStats(284, 1_240_000, date),
        reduction = RetentionState.Reduction(AuditRetention.SEVEN_DAYS, 120, date),
    )
    RetentionScreen(state, RetentionActions())
}
