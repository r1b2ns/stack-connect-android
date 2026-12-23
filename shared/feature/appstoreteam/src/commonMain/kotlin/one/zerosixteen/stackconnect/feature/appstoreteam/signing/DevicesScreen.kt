package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.deviceClassName
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.component.GuideBlock
import one.zerosixteen.stackconnect.core.designsystem.component.GuideStep
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackDisclosure
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackGuide
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_devices
import one.zerosixteen.stackconnect.core.resources.after_the_profile_installs_the_page
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.android_disable_device
import one.zerosixteen.stackconnect.core.resources.android_disable_device_text
import one.zerosixteen.stackconnect.core.resources.android_disabled_devices_none
import one.zerosixteen.stackconnect.core.resources.android_edit_name
import one.zerosixteen.stackconnect.core.resources.android_udid_shape
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.click_the_line_under_the_device_name
import one.zerosixteen.stackconnect.core.resources.connect_the_device_and_open_xcode
import one.zerosixteen.stackconnect.core.resources.connect_the_iphone_or_ipad_to_a_mac_with
import one.zerosixteen.stackconnect.core.resources.device_class
import one.zerosixteen.stackconnect.core.resources.device_name
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.devices_cannot_be_deleted_via_the_api
import one.zerosixteen.stackconnect.core.resources.disable
import one.zerosixteen.stackconnect.core.resources.disabled
import one.zerosixteen.stackconnect.core.resources.enabled
import one.zerosixteen.stackconnect.core.resources.from_a_mac_finder
import one.zerosixteen.stackconnect.core.resources.from_the_device_itself
import one.zerosixteen.stackconnect.core.resources.from_xcode
import one.zerosixteen.stackconnect.core.resources.how_to_find_the_udid
import one.zerosixteen.stackconnect.core.resources.id
import one.zerosixteen.stackconnect.core.resources.import_from_file
import one.zerosixteen.stackconnect.core.resources.install_the_configuration_profile_when
import one.zerosixteen.stackconnect.core.resources.menu_window_devices_and_simulators
import one.zerosixteen.stackconnect.core.resources.model
import one.zerosixteen.stackconnect.core.resources.no_devices
import one.zerosixteen.stackconnect.core.resources.no_devices_registered_for_this_account
import one.zerosixteen.stackconnect.core.resources.on_the_iphone_or_ipad_open_safari_and_go
import one.zerosixteen.stackconnect.core.resources.open_finder_and_select_the_device_in_the
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.register
import one.zerosixteen.stackconnect.core.resources.register_device
import one.zerosixteen.stackconnect.core.resources.registered
import one.zerosixteen.stackconnect.core.resources.right_click_the_udid_and_choose_copy
import one.zerosixteen.stackconnect.core.resources.search_devices
import one.zerosixteen.stackconnect.core.resources.select_the_device_on_the_left_and_copy
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.the_udid_is_a_25_character_modern
import one.zerosixteen.stackconnect.core.resources.udid
import one.zerosixteen.stackconnect.feature.appstoreteam.DeviceRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.ImportDevicesRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun DevicesPanes(accountId: String, navigator: Navigator) = Panes(
    navigator,
    route = { DeviceRoute(accountId, it) },
    list = { selectedId, onOpen -> Devices(accountId, navigator, onOpen, selectedId) },
    detail = { id, onBack -> DeviceDetail(accountId, id, onBack) },
)

@Composable
private fun Devices(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String?) {
    val viewModel = koinViewModel<DevicesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    var isRegistering by rememberSaveable { mutableStateOf(false) }
    FeatureScreen(viewModel, snackbar) {
        DevicesScreen(
            state,
            SigningListActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onOpen = {
                    viewModel.tap(AnalyticsButton.DEVICE)
                    onOpen(it.id)
                },
                onShareLink = { share(it, "") },
            ),
            onRegister = {
                viewModel.tap(AnalyticsButton.REGISTER_DEVICE)
                isRegistering = true
            },
            onImport = {
                viewModel.tap(AnalyticsButton.IMPORT_DEVICES)
                navigator.open(ImportDevicesRoute(accountId))
            },
            snackbar,
            selectedId = selectedId,
        )
        if (isRegistering) ScreenScope { NewDevice(accountId) { isRegistering = false } }
    }
}

/** Apple never forgets a device, so the ones that are turned off can be found too. */
internal enum class DeviceFilter(val text: StringResource) {
    ENABLED(Res.string.enabled),
    DISABLED(Res.string.disabled),
    ALL(Res.string.all),
    ;

    fun accepts(device: DeviceModel): Boolean = this == ALL || device.isEnabled == (this == ENABLED)
}

@Composable
internal fun DevicesScreen(
    state: SigningListState<DeviceModel>,
    actions: SigningListActions<DeviceModel>,
    onRegister: () -> Unit,
    onImport: () -> Unit,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    var filter by rememberSaveable { mutableStateOf(DeviceFilter.ENABLED) }
    val shown = state.items.filter(filter::accepts)
    val labels = DeviceFilter.entries.associateWith { stringResource(it.text) }
    SigningListScreen(
        SigningListTexts(
            Res.string.devices,
            Res.string.search_devices,
            Res.string.no_devices,
            Res.string.no_devices_registered_for_this_account,
            StackIcons.Smartphone,
        ),
        state,
        actions,
        snackbar,
        id = { it.id },
        groups = listOf(null to shown),
        fields = { listOf(it.name, it.udid, it.model) },
        addAction = { AddDevices(onRegister, onImport) },
        row = { device ->
            StackRow(
                action = action,
                position = position,
                leading = { StackIcon(deviceIcon(device.deviceClass), contentDescription = null) },
                trailing = { StatusLabelView(device.label) },
                supporting = { Text(deviceClassName(device.deviceClass)) },
            ) { Text(device.name) }
        },
        modifier,
        selectedId,
        filter = {
            StackFilterChips(
                DeviceFilter.entries,
                filter,
                { option -> labels.getValue(option) },
                { filter = it },
                Modifier.padding(bottom = Spacing.s),
            )
            if (shown.isEmpty()) {
                StackPlaceholderRow(
                    stringResource(
                        if (filter == DeviceFilter.DISABLED) Res.string.android_disabled_devices_none else Res.string.no_devices,
                    ),
                )
            }
        },
    )
}

@Composable
private fun AddDevices(onRegister: () -> Unit, onImport: () -> Unit) = Box {
    var isOpen by remember { mutableStateOf(false) }
    StackFab(stringResource(Res.string.add_devices), StackIcons.Add, { isOpen = true })
    StackMenu(
        isOpen,
        { isOpen = false },
        listOf(
            listOf(
                StackAction(stringResource(Res.string.register_device), StackIcons.Add) {
                    isOpen = false
                    onRegister()
                },
                StackAction(stringResource(Res.string.import_from_file), StackIcons.UploadFile) {
                    isOpen = false
                    onImport()
                },
            ),
        ),
    )
}

internal fun deviceIcon(deviceClass: String?): DrawableResource = when (deviceClass) {
    "IPAD" -> StackIcons.Tablet
    "APPLE_TV" -> StackIcons.Tv
    "APPLE_WATCH" -> StackIcons.Watch
    "APPLE_VISION_PRO" -> StackIcons.HeadMountedDevice
    "MAC" -> StackIcons.LaptopMac
    else -> StackIcons.Smartphone
}

@Composable
internal fun DeviceDetail(accountId: String, id: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<DeviceViewModel> { parametersOf(accountId, id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberCopy()
    SigningDetail(viewModel, state, onBack, snackbar) {
        DeviceScreen(
            state,
            isWriting,
            snackbar,
            onBack,
            viewModel::refresh,
            viewModel::askToRename,
            viewModel::toggle,
            onCopy = {
                viewModel.tap(AnalyticsButton.COPY)
                copy(it)
            },
        )
        when (state.prompt) {
            SigningPrompt.Rename -> StackNameDialog(
                stringResource(Res.string.android_edit_name),
                stringResource(Res.string.device_name),
                state.item?.name.orEmpty(),
                viewModel::rename,
                viewModel::closePrompt,
            )

            SigningPrompt.DisableDevice -> ConfirmDialog(
                stringResource(Res.string.android_disable_device),
                stringResource(Res.string.android_disable_device_text),
                Res.string.disable,
                viewModel::confirm,
                viewModel::closePrompt,
            )

            else -> Unit
        }
    }
}

@Composable
internal fun DeviceScreen(
    state: SigningDetailState<DeviceModel>,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onRename: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val device = state.item
    StackScaffold(
        topBar = {
            StackTopAppBar(device?.name.orEmpty(), onBack = onBack, menu = refreshMenu(onRefresh), scrollBehavior = it)
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
    ) { padding ->
        LoadedList(state.load, padding, onRefresh) {
            if (device == null) return@LoadedList
            item(key = "name") { NameRow(device.name, state.canEdit, isWriting, onRename) }
            item(key = "status") {
                StackSectionHeader(stringResource(Res.string.status))
                if (state.canEdit) {
                    StackToggleRow(
                        stringResource(Res.string.enabled),
                        device.isEnabled,
                        onToggle,
                        enabled = !isWriting,
                        position = RowPosition(0, 1),
                    )
                } else {
                    StackListRow(stringResource(Res.string.status), value = device.label.text.asString(), position = RowPosition(0, 1))
                }
                StackSectionFooter(stringResource(Res.string.devices_cannot_be_deleted_via_the_api))
            }
            signingFacts(deviceFacts(device), onCopy)
        }
    }
}

private fun deviceFacts(device: DeviceModel): List<SigningFact> = listOfNotNull(
    signingFact(Res.string.udid, device.udid, isMonospaced = true, copies = true),
    device.platform?.let { SigningFact(Res.string.platform, Platforms.identifierName(it)) },
    signingFact(Res.string.device_class, deviceClassName(device.deviceClass)),
    signingFact(Res.string.model, device.model),
    signingFact(Res.string.registered, device.addedDate?.asDate()),
    signingFact(Res.string.id, device.id, isMonospaced = true, copies = true),
)

@Composable
private fun NewDevice(accountId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<NewDeviceViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    FeatureScreen(viewModel, rememberStackSnackbarState()) {
        NewDeviceDialog(
            state,
            viewModel.name,
            viewModel.udid,
            viewModel.looksWrong,
            isSaving,
            viewModel::pick,
            viewModel::register,
        ) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
internal fun NewDeviceDialog(
    state: SigningFormState,
    name: DraftField,
    udid: DraftField,
    looksWrong: Boolean,
    isSaving: Boolean,
    onPick: (String) -> Unit,
    onRegister: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.register_device),
    onClose,
    stringResource(Res.string.register),
    onRegister,
    hasChanges = name.isChanged || udid.isChanged,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        StackTextField(
            name.state,
            stringResource(Res.string.device_name),
            Modifier.fillMaxWidth(),
            errorText = name.error?.asString(),
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        StackTextField(
            udid.state,
            stringResource(Res.string.udid),
            Modifier.fillMaxWidth(),
            supportingText = stringResource(Res.string.android_udid_shape).takeIf { looksWrong },
            errorText = udid.error?.asString(),
            enabled = !isSaving,
            isMonospaced = true,
            maxLines = 2,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
        )
        PlatformChoice(devicePlatforms, state.platform, isSaving, onPick)
        UdidGuide()
    }
}

internal val devicePlatforms = listOf("IOS", "MAC_OS")

@Composable
private fun UdidGuide() {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    StackDisclosure(stringResource(Res.string.how_to_find_the_udid), isExpanded, { isExpanded = !isExpanded })
    if (!isExpanded) return
    StackGuide(
        listOf(
            guide(
                Res.string.from_a_mac_finder,
                StackIcons.LaptopMac,
                Res.string.connect_the_iphone_or_ipad_to_a_mac_with,
                Res.string.open_finder_and_select_the_device_in_the,
                Res.string.click_the_line_under_the_device_name,
                Res.string.right_click_the_udid_and_choose_copy,
            ),
            guide(
                Res.string.from_xcode,
                StackIcons.BuildFilled,
                Res.string.connect_the_device_and_open_xcode,
                Res.string.menu_window_devices_and_simulators,
                Res.string.select_the_device_on_the_left_and_copy,
            ),
            guide(
                Res.string.from_the_device_itself,
                StackIcons.Smartphone,
                Res.string.on_the_iphone_or_ipad_open_safari_and_go,
                Res.string.install_the_configuration_profile_when,
                Res.string.after_the_profile_installs_the_page,
            ),
        ),
    )
    Text(
        stringResource(Res.string.the_udid_is_a_25_character_modern),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun guide(title: StringResource, icon: DrawableResource, vararg steps: StringResource) =
    GuideBlock(stringResource(title), icon, steps.map { GuideStep(stringResource(it)) })

// Previews

internal val previewDevices = listOf(
    DeviceModel("D1", "Ana's phone", "00008120-001A2B3C4D5E6F70", "IOS", "IPHONE", "iPhone 15 Pro", "ENABLED"),
    DeviceModel("D2", "Test tablet", "00008103-000B1C2D3E4F5061", "IOS", "IPAD", "iPad Air", "ENABLED"),
    DeviceModel("D3", "Old Mac", "00006000-0001112223334455", "MAC_OS", "MAC", null, "DISABLED"),
)

@StackScreenPreview
@Composable
private fun DevicesPreview() = PreviewTheme {
    DevicesScreen(
        SigningListState(LoadState(hasContent = true), previewDevices, canAdd = true),
        SigningListActions(),
        {},
        {},
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun DevicePreview() = PreviewTheme {
    DeviceScreen(
        SigningDetailState(LoadState(hasContent = true), previewDevices.first()),
        isWriting = false,
        rememberStackSnackbarState(),
        {},
        {},
        {},
        {},
        {},
    )
}

@StackScreenPreview
@Composable
private fun NewDevicePreview() = PreviewTheme {
    NewDeviceDialog(SigningFormState(), DraftField("Ana's phone"), DraftField("1234"), looksWrong = true, isSaving = false, {}, {}, {})
}
