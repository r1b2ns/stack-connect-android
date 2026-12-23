package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.files.KeepScreenOn
import one.zerosixteen.stackconnect.core.files.rememberFilePicker
import one.zerosixteen.stackconnect.core.providers.appstore.ImportedDevice
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_devices_stop_text
import one.zerosixteen.stackconnect.core.resources.android_register_devices
import one.zerosixteen.stackconnect.core.resources.android_slow_down
import one.zerosixteen.stackconnect.core.resources.android_stop
import one.zerosixteen.stackconnect.core.resources.android_stop_import
import one.zerosixteen.stackconnect.core.resources.android_udid_registered
import one.zerosixteen.stackconnect.core.resources.android_udid_repeated
import one.zerosixteen.stackconnect.core.resources.android_udid_wrong
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bulk_import
import one.zerosixteen.stackconnect.core.resources.choose_a_deviceids_file_apple_bulk
import one.zerosixteen.stackconnect.core.resources.choose_another_file
import one.zerosixteen.stackconnect.core.resources.choose_file
import one.zerosixteen.stackconnect.core.resources.default_platform
import one.zerosixteen.stackconnect.core.resources.deviceids_xml_plist_with_key_device
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.failures
import one.zerosixteen.stackconnect.core.resources.import_another_file
import one.zerosixteen.stackconnect.core.resources.import_devices
import one.zerosixteen.stackconnect.core.resources.import_finished
import one.zerosixteen.stackconnect.core.resources.no_name
import one.zerosixteen.stackconnect.core.resources.parsed
import one.zerosixteen.stackconnect.core.resources.registering_of
import one.zerosixteen.stackconnect.core.resources.selected_57fd
import one.zerosixteen.stackconnect.core.resources.succeeded_failed
import one.zerosixteen.stackconnect.core.resources.supported_formats
import one.zerosixteen.stackconnect.core.resources.used_when_the_file_does_not_specify_a
import one.zerosixteen.stackconnect.core.resources.valid
import one.zerosixteen.stackconnect.feature.appstoreteam.common.SelectAllRow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ImportDevices(accountId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<ImportDevicesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val pick = rememberFilePicker(onChosen = viewModel::open)
    FeatureScreen(viewModel, snackbar) {
        ImportDevicesScreen(
            state,
            snackbar,
            ImportDevicesActions(
                onChoose = {
                    viewModel.tap(AnalyticsButton.IMPORT_FILE)
                    pick()
                },
                onPickPlatform = viewModel::pickPlatform,
                onSelect = viewModel::select,
                onSelectAll = viewModel::selectAll,
                onStart = viewModel::start,
                onStop = viewModel::stop,
                onPickAnother = viewModel::pickAnother,
                onClose = {
                    if (state is ImportDevicesState.Finished) viewModel.tap(AnalyticsButton.DONE)
                    onClose()
                },
            ),
        )
    }
}

internal class ImportDevicesActions(
    val onChoose: () -> Unit = {},
    val onPickPlatform: (String) -> Unit = {},
    val onSelect: (DeviceRow, Boolean) -> Unit = { _, _ -> },
    val onSelectAll: (Boolean) -> Unit = {},
    val onStart: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onPickAnother: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun ImportDevicesScreen(
    state: ImportDevicesState,
    snackbar: StackSnackbarState,
    actions: ImportDevicesActions,
    modifier: Modifier = Modifier,
) {
    var asksToStop by remember { mutableStateOf(false) }
    val isRunning = state is ImportDevicesState.Running
    val onBack = { if (isRunning) asksToStop = true else actions.onClose() }
    if (isRunning) KeepScreenOn()
    StackBackHandler(isEnabled = isRunning, onBack)
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.import_devices), onBack = onBack, isClose = true, scrollBehavior = it) },
        modifier = modifier,
        snackbar = snackbar,
        bottomBar = { ImportDevicesBar(state, actions, onStop = { asksToStop = true }) },
    ) { padding ->
        when (state) {
            is ImportDevicesState.Pick -> PickFile(state, padding)
            is ImportDevicesState.Preview -> PreviewRows(state, actions, padding)
            is ImportDevicesState.Running -> Registering(state, padding)
            is ImportDevicesState.Finished -> ImportResult(state, padding)
        }
    }
    if (asksToStop && isRunning) {
        StackConfirmDialog(
            stringResource(Res.string.android_stop_import),
            stringResource(Res.string.android_devices_stop_text),
            stringResource(Res.string.android_stop),
            {
                asksToStop = false
                actions.onStop()
            },
            { asksToStop = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun ImportDevicesBar(state: ImportDevicesState, actions: ImportDevicesActions, onStop: () -> Unit) = when (state) {
    is ImportDevicesState.Pick -> StackFlowActions(
        stringResource(Res.string.choose_file),
        actions.onChoose,
        isPrimaryBusy = state.isReading,
    )

    is ImportDevicesState.Preview -> StackFlowActions(
        pluralStringResource(Res.plurals.android_register_devices, state.selected.size, state.selected.size),
        actions.onStart,
        isPrimaryEnabled = state.selected.isNotEmpty(),
        secondaryText = stringResource(Res.string.choose_another_file),
        onSecondary = actions.onPickAnother,
    )

    is ImportDevicesState.Running -> StackActionBar {
        StackButton(stringResource(Res.string.android_stop), onStop, emphasis = ButtonEmphasis.OUTLINED)
    }

    is ImportDevicesState.Finished -> StackFlowActions(
        stringResource(Res.string.done),
        actions.onClose,
        secondaryText = stringResource(Res.string.import_another_file),
        onSecondary = actions.onPickAnother,
    )
}

@Composable
private fun PickFile(state: ImportDevicesState.Pick, padding: PaddingValues) = StackFormColumn(padding) {
    StackStepHeader(
        stringResource(Res.string.bulk_import),
        message = stringResource(Res.string.choose_a_deviceids_file_apple_bulk),
    )
    state.error?.let { StackInlineError(it.asString()) }
    StackMessageCard(
        stringResource(Res.string.deviceids_xml_plist_with_key_device),
        title = stringResource(Res.string.supported_formats),
    )
}

@Composable
private fun PreviewRows(state: ImportDevicesState.Preview, actions: ImportDevicesActions, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "file") {
            state.error?.let { StackInlineError(it.asString(), Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s)) }
            StackListRow(
                state.fileName,
                leading = { StackIcon(StackIcons.Description, contentDescription = null) },
                position = RowPosition(0, 1),
            )
            FlowRow(
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Count(Res.string.parsed, state.rows.size)
                Count(Res.string.valid, state.valid.size)
                Count(Res.string.selected_57fd, state.selected.size)
            }
        }
        item(key = "platform") {
            StackSectionHeader(stringResource(Res.string.default_platform))
            Column(Modifier.selectableGroup()) {
                devicePlatforms.forEachIndexed { index, platform ->
                    StackRadioRow(
                        Platforms.identifierName(platform).asString(),
                        platform == state.platform,
                        { actions.onPickPlatform(platform) },
                        position = RowPosition(index, devicePlatforms.size),
                    )
                }
            }
            StackSectionFooter(stringResource(Res.string.used_when_the_file_does_not_specify_a))
        }
        item(key = "all") {
            StackSectionHeader(stringResource(Res.string.devices))
            SelectAllRow(state.selected.size, state.valid.size, actions.onSelectAll, Modifier.padding(bottom = Spacing.s))
        }
        stackGroup(state.rows, key = { it.id }) { row, position ->
            StackCheckRow(
                row.device.name.ifBlank { stringResource(Res.string.no_name) },
                row.id in state.selected,
                { actions.onSelect(row, it) },
                subtitle = listOfNotNull(
                    row.device.udid,
                    row.device.platform?.let { Platforms.signingName(it).asString() },
                ).joinToString(" · "),
                note = row.issue?.let { stringResource(it.text) },
                position = position,
            )
        }
    }

private val RowIssue.text: StringResource
    get() = when (this) {
        RowIssue.WRONG_UDID -> Res.string.android_udid_wrong
        RowIssue.REGISTERED -> Res.string.android_udid_registered
        RowIssue.REPEATED -> Res.string.android_udid_repeated
    }

@Composable
private fun Count(name: StringResource, value: Int) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(value.toString(), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(name), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Registering(state: ImportDevicesState.Running, padding: PaddingValues) = StackFormColumn(padding) {
    Text(
        stringResource(Res.string.registering_of, state.done, state.total),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
    )
    StackProgressBar(state.done.toFloat() / state.total)
    if (state.isWaiting) StackMessageCard(stringResource(Res.string.android_slow_down))
}

@Composable
private fun ImportResult(state: ImportDevicesState.Finished, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "result") {
            StackMessageCard(
                stringResource(Res.string.succeeded_failed, state.succeeded, state.failures.size),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                stringResource(Res.string.import_finished),
                if (state.failures.isEmpty()) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            if (state.failures.isNotEmpty()) StackSectionHeader(stringResource(Res.string.failures))
        }
        stackGroup(state.failures) { failure, position ->
            StackListRow(
                failure.device.name.ifBlank { stringResource(Res.string.no_name) },
                subtitle = failure.reason.asString(),
                overline = failure.device.udid,
                position = position,
            )
        }
    }

// Previews

internal val previewImport = ImportDevicesState.Preview(
    "northwind.deviceids",
    listOf(
        DeviceRow(0, ImportedDevice("00008120-001A2B3C4D5E6F71", "Ana's phone", "IOS"), null),
        DeviceRow(1, ImportedDevice("00008120-001A2B3C4D5E6F72", ""), null),
        DeviceRow(2, ImportedDevice("1234", "Broken"), RowIssue.WRONG_UDID),
        DeviceRow(3, ImportedDevice("00008120-001A2B3C4D5E6F70", "Test phone"), RowIssue.REGISTERED),
    ),
    selected = setOf(0),
    platform = "IOS",
)

@StackScreenPreview
@Composable
private fun PickPreview() = PreviewTheme {
    ImportDevicesScreen(ImportDevicesState.Pick(), rememberStackSnackbarState(), ImportDevicesActions())
}

@StackScreenPreview
@Composable
private fun ImportPreview() = PreviewTheme {
    ImportDevicesScreen(previewImport, rememberStackSnackbarState(), ImportDevicesActions())
}

@StackScreenPreview
@Composable
private fun RunningPreview() = PreviewTheme {
    ImportDevicesScreen(ImportDevicesState.Running(2, 5, isWaiting = true), rememberStackSnackbarState(), ImportDevicesActions())
}

@StackScreenPreview
@Composable
private fun FinishedPreview() = PreviewTheme {
    ImportDevicesScreen(
        ImportDevicesState.Finished(3, listOf(FailedDevice(previewImport.rows[2].device, UiText.Plain("A device has this UDID.")))),
        rememberStackSnackbarState(),
        ImportDevicesActions(),
    )
}
