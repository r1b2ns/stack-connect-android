package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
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
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.networkaudit.AuditExportFormat
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_json_file_with_every_field_of_each
import one.zerosixteen.stackconnect.core.resources.android_audit_always_masked
import one.zerosixteen.stackconnect.core.resources.android_audit_events
import one.zerosixteen.stackconnect.core.resources.android_audit_har_hint
import one.zerosixteen.stackconnect.core.resources.android_audit_own_values
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.api_keys_in_url_parameters_key
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.authorization_and_bearer_tokens_apple
import one.zerosixteen.stackconnect.core.resources.client_secret_and_private_key_of_service
import one.zerosixteen.stackconnect.core.resources.content_of_imported_p8_keys
import one.zerosixteen.stackconnect.core.resources.content_sent_and_received_already_masked
import one.zerosixteen.stackconnect.core.resources.cookies_and_set_cookie_of_the_apple_id
import one.zerosixteen.stackconnect.core.resources.current_filter
import one.zerosixteen.stackconnect.core.resources.days
import one.zerosixteen.stackconnect.core.resources.entire_log
import one.zerosixteen.stackconnect.core.resources.export_records
import one.zerosixteen.stackconnect.core.resources.format
import one.zerosixteen.stackconnect.core.resources.google_access_token_refresh_token_and_id
import one.zerosixteen.stackconnect.core.resources.include_bodies
import one.zerosixteen.stackconnect.core.resources.one_line_per_event_for_spreadsheets
import one.zerosixteen.stackconnect.core.resources.period
import one.zerosixteen.stackconnect.core.resources.preview
import one.zerosixteen.stackconnect.core.resources.secrets_always_leave_masked
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.the_file_only_leaves_the_app_when_you
import one.zerosixteen.stackconnect.core.resources.today
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class RecordsExportActions(
    val onClose: () -> Unit = {},
    val onScope: (ExportScope) -> Unit = {},
    val onFormat: (AuditExportFormat) -> Unit = {},
    val onBodies: (Boolean) -> Unit = {},
    val onCopyPreview: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** `null` where files are not shared with other apps. */
    val onShare: (() -> Unit)? = null,
)

/** Many events in one file. No secret goes with them, whatever the user revealed. */
@Composable
internal fun RecordsExportScreen(
    state: RecordsExportState,
    actions: RecordsExportActions,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
) = StackScaffold(
    topBar = {
        StackTopAppBar(stringResource(Res.string.export_records), onBack = actions.onClose, scrollBehavior = it, isClose = true)
    },
    snackbar = snackbar,
    bottomBar = {
        StackFlowActions(
            stringResource(Res.string.android_save_to_device),
            actions.onSave,
            isPrimaryBusy = state.isWorking,
            isPrimaryEnabled = state.eventCount > 0,
            secondaryText = stringResource(Res.string.share).takeIf { actions.onShare != null },
            onSecondary = actions.onShare?.takeIf { state.eventCount > 0 && !state.isWorking },
        )
    },
) { padding ->
    StackFormColumn(padding) {
        Period(state, actions.onScope)
        FormatChoice(
            listOf(
                Triple(AuditExportFormat.JSON, "JSON", Res.string.a_json_file_with_every_field_of_each),
                Triple(AuditExportFormat.HAR, "HAR", Res.string.android_audit_har_hint),
                Triple(AuditExportFormat.CSV, "CSV", Res.string.one_line_per_event_for_spreadsheets),
            ),
            state.format,
            actions.onFormat,
        )
        StackToggleRow(
            stringResource(Res.string.include_bodies),
            state.includesBodies && state.canIncludeBodies,
            actions.onBodies,
            subtitle = stringResource(Res.string.content_sent_and_received_already_masked),
            enabled = state.canIncludeBodies,
            position = RowPosition(0, 1),
        )
        AlwaysMasked()
        if (state.preview.isNotEmpty() && state.eventCount > 0) Preview(state.preview, actions.onCopyPreview)
        StackSectionFooter(stringResource(Res.string.the_file_only_leaves_the_app_when_you))
    }
}

@Composable
private fun Period(state: RecordsExportState, onChoose: (ExportScope) -> Unit) = Column(Modifier.selectableGroup()) {
    StackSectionHeader(stringResource(Res.string.period))
    ExportScope.entries.forEachIndexed { index, scope ->
        val count = state.counts[scope] ?: 0
        val events = pluralStringResource(Res.plurals.android_audit_events, count, count)
        val (title, before) = when (scope) {
            ExportScope.FILTER -> Res.string.current_filter to state.source.name
            ExportScope.TODAY -> Res.string.today to null
            ExportScope.ENTIRE_LOG -> Res.string.entire_log to stringResource(Res.string.days, state.retentionDays)
        }
        StackRadioRow(
            stringResource(title),
            scope == state.scope,
            { onChoose(scope) },
            subtitle = listOfNotNull(before, events).joinToString(" · "),
            position = RowPosition(index, ExportScope.entries.size),
        )
    }
}

private val ExportSource.name: String
    @Composable
    get() = listOf(filter.label.asString(), query.trim()).filter { it.isNotEmpty() }.joinToString(" · ")

@Composable
internal fun FormatChoice(
    formats: List<Triple<AuditExportFormat, String, StringResource>>,
    selected: AuditExportFormat,
    onChoose: (AuditExportFormat) -> Unit,
) = Column(Modifier.selectableGroup()) {
    StackSectionHeader(stringResource(Res.string.format))
    formats.forEachIndexed { index, (format, name, hint) ->
        StackRadioRow(
            name,
            format == selected,
            { onChoose(format) },
            subtitle = stringResource(hint),
            position = RowPosition(index, formats.size),
        )
    }
}

@Composable
private fun AlwaysMasked() = StackCard(
    title = stringResource(Res.string.secrets_always_leave_masked),
    subtitle = stringResource(Res.string.android_audit_always_masked),
    icon = StackIcons.LockFilled,
) {
    listOf(
        Res.string.authorization_and_bearer_tokens_apple,
        Res.string.cookies_and_set_cookie_of_the_apple_id,
        Res.string.google_access_token_refresh_token_and_id,
        Res.string.client_secret_and_private_key_of_service,
        Res.string.content_of_imported_p8_keys,
        Res.string.api_keys_in_url_parameters_key,
        Res.string.android_audit_own_values,
    ).forEach { StackBulletRow(stringResource(it)) }
}

@Composable
internal fun Preview(text: String, onCopy: (() -> Unit)?) = Column {
    StackSectionHeader(stringResource(Res.string.preview))
    StackCodeBlock(text, onCopy = onCopy)
}

@StackScreenPreview
@Composable
private fun RecordsExportPreview() = PreviewTheme {
    val state = RecordsExportState(
        ExportSource(AuditFilter.APPLE, "apps"),
        counts = mapOf(ExportScope.FILTER to 12, ExportScope.TODAY to 48, ExportScope.ENTIRE_LOG to 284),
        preview = "[\n  {\n    \"host\": \"api.appstoreconnect.apple.com\"\n  }\n]",
    )
    RecordsExportScreen(state, RecordsExportActions(onShare = {}))
}
