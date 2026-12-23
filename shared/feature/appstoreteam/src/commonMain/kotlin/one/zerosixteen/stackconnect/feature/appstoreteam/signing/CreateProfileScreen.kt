package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.catalog.ProfileKind
import one.zerosixteen.stackconnect.core.catalog.deviceClassName
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_short_descriptive_name_e_g_myapp
import one.zerosixteen.stackconnect.core.resources.android_devices_enabled_only
import one.zerosixteen.stackconnect.core.resources.android_expired_not_shown
import one.zerosixteen.stackconnect.core.resources.android_platform_catalyst
import one.zerosixteen.stackconnect.core.resources.android_platform_ios_family
import one.zerosixteen.stackconnect.core.resources.android_platform_tvos
import one.zerosixteen.stackconnect.core.resources.android_search_to_filter
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.certificates
import one.zerosixteen.stackconnect.core.resources.choose_a_bundle_id
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.create_profile
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.expires_3f79
import one.zerosixteen.stackconnect.core.resources.macos
import one.zerosixteen.stackconnect.core.resources.new_profile
import one.zerosixteen.stackconnect.core.resources.no_bundle_ids_available_for_this_profile
import one.zerosixteen.stackconnect.core.resources.no_devices_registered_for_this_platform
import one.zerosixteen.stackconnect.core.resources.no_matching_certificates_toggle_show_all
import one.zerosixteen.stackconnect.core.resources.pick_devices
import one.zerosixteen.stackconnect.core.resources.pick_one_or_more_certificates
import one.zerosixteen.stackconnect.core.resources.profile_created
import one.zerosixteen.stackconnect.core.resources.profile_name
import one.zerosixteen.stackconnect.core.resources.show_all_bundle_ids
import one.zerosixteen.stackconnect.core.resources.show_all_certificates
import one.zerosixteen.stackconnect.core.resources.show_all_devices
import one.zerosixteen.stackconnect.core.resources.summary
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.SelectAllRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.WizardScaffold
import one.zerosixteen.stackconnect.feature.appstoreteam.common.WizardStep
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CreateProfile(accountId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<CreateProfileViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isCreating by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    ExportFiles(viewModel.exports, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) {
        CreateProfileScreen(
            state,
            viewModel.name,
            isCreating,
            snackbar,
            CreateProfileActions(
                onKind = viewModel::pick,
                onIdentifier = viewModel::pick,
                onCertificate = viewModel::select,
                onDevice = viewModel::select,
                onAllDevices = viewModel::selectAllDevices,
                onShowAll = viewModel::showAll,
                onRetry = viewModel::load,
                onNext = viewModel::next,
                onBack = viewModel::back,
                onCreate = viewModel::create,
                onFile = viewModel::download,
                onClose = {
                    if (state.created != null) viewModel.tap(AnalyticsButton.DONE)
                    onClose()
                },
            ),
        )
    }
}

internal class CreateProfileActions(
    val onKind: (ProfileKind) -> Unit = {},
    val onIdentifier: (BundleIdentifierModel) -> Unit = {},
    val onCertificate: (CertificateModel, Boolean) -> Unit = { _, _ -> },
    val onDevice: (DeviceModel, Boolean) -> Unit = { _, _ -> },
    val onAllDevices: (Boolean) -> Unit = {},
    val onShowAll: (Boolean) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onFile: (Boolean) -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun CreateProfileScreen(
    state: CreateProfileState,
    name: DraftField,
    isCreating: Boolean,
    snackbar: StackSnackbarState,
    actions: CreateProfileActions,
) {
    var asksToDiscard by remember { mutableStateOf(false) }
    val copy = rememberCopy()
    // The first step is only left with something chosen after going back to it.
    val onClose = { if (state.created == null && state.kind != null) asksToDiscard = true else actions.onClose() }
    WizardScaffold(
        stringResource(Res.string.new_profile),
        snackbar,
        step = if (state.created == null) {
            WizardStep(state.steps.indexOf(state.step) + 1, state.steps.size, stringResource(state.step.title))
        } else {
            null
        },
        onBack = actions.onBack,
        onClose = onClose,
        bottomBar = { CreateProfileBar(state, isCreating, actions) },
    ) { padding ->
        if (state.created != null) {
            CreatedStep(
                Res.string.profile_created,
                state.created.name,
                profileFacts(state.created),
                state.isDownloading,
                actions.onFile,
                copy,
                padding,
            )
        } else {
            // Each step starts at its top, with its own search.
            key(state.step) { ProfileStepContent(state, name, isCreating, actions, padding) }
        }
    }
    if (asksToDiscard) DiscardDialog(actions.onClose) { asksToDiscard = false }
}

@Composable
private fun CreateProfileBar(state: CreateProfileState, isCreating: Boolean, actions: CreateProfileActions) {
    if (state.created != null) {
        StackFlowActions(stringResource(Res.string.done), actions.onClose)
        return
    }
    val back = stringResource(Res.string.back)
    when (state.step) {
        ProfileStep.TYPE -> Unit

        // A tap on a row goes on.
        ProfileStep.IDENTIFIER -> StackActionBar { StackButton(back, actions.onBack, emphasis = ButtonEmphasis.TEXT) }

        ProfileStep.CERTIFICATES, ProfileStep.DEVICES -> StackFlowActions(
            stringResource(Res.string.continue_text),
            actions.onNext,
            isPrimaryEnabled = if (state.step == ProfileStep.DEVICES) state.deviceIds.isNotEmpty() else state.certificateIds.isNotEmpty(),
            secondaryText = back,
            onSecondary = actions.onBack,
        )

        ProfileStep.NAME -> StackFlowActions(
            stringResource(Res.string.create_profile),
            actions.onCreate,
            isPrimaryBusy = isCreating,
            secondaryText = back,
            onSecondary = actions.onBack,
        )
    }
}

@Composable
private fun ProfileStepContent(
    state: CreateProfileState,
    name: DraftField,
    isCreating: Boolean,
    actions: CreateProfileActions,
    padding: PaddingValues,
) {
    val needsParts = state.step != ProfileStep.TYPE && state.step != ProfileStep.NAME
    when {
        needsParts && state.isLoading -> StackLoading(Modifier.padding(padding))
        needsParts && state.loadError != null -> StackErrorState(state.loadError.asString(), Modifier.padding(padding), actions.onRetry)
        state.step == ProfileStep.TYPE -> KindStep(state.kind, actions.onKind, padding)
        state.step == ProfileStep.IDENTIFIER -> IdentifierStep(state, actions, padding)
        state.step == ProfileStep.CERTIFICATES -> CertificatesStep(state, actions, padding)
        state.step == ProfileStep.DEVICES -> DevicesStep(state, actions, padding)
        else -> NameStep(state, name, isCreating, padding)
    }
}

@Composable
private fun KindStep(selected: ProfileKind?, onPick: (ProfileKind) -> Unit, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        ProfileKind.entries.groupBy { it.section }.forEach { (section, kinds) ->
            item(key = section) { StackSectionHeader(stringResource(section.title)) }
            stackGroup(kinds, key = { it.raw }) { kind, position ->
                StackListRow(
                    kind.label.asString(),
                    onClick = { onPick(kind) },
                    isSelected = (kind == selected).takeIf { selected != null },
                    position = position,
                )
            }
        }
    }

private val ProfileKind.Section.title: StringResource
    get() = when (this) {
        ProfileKind.Section.IOS -> Res.string.android_platform_ios_family
        ProfileKind.Section.MAC_OS -> Res.string.macos
        ProfileKind.Section.TV_OS -> Res.string.android_platform_tvos
        ProfileKind.Section.MAC_CATALYST -> Res.string.android_platform_catalyst
    }

/** What the three pickers share: the type, "Show all", the search and what to say without rows. */
@Composable
private fun <T> PickStep(
    state: CreateProfileState,
    texts: PickTexts,
    items: List<T>,
    fields: (T) -> List<String?>,
    onShowAll: (Boolean) -> Unit,
    padding: PaddingValues,
    key: (T) -> String,
    header: (@Composable () -> Unit)? = null,
    row: @Composable (T, RowPosition) -> Unit,
) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val found = StackSearch.filter(items, text, fields)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "top") {
            StackListRow(
                state.kind
                    ?.label
                    ?.asString()
                    .orEmpty(),
                overline = stringResource(Res.string.type),
                leading = { StackIcon(StackIcons.VerifiedUser, contentDescription = null) },
                position = RowPosition(0, 2),
            )
            StackToggleRow(stringResource(texts.showAll), state.step in state.showsAll, onShowAll, position = RowPosition(1, 2))
            FilterField(
                query,
                stringResource(Res.string.android_search_to_filter),
                Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.m),
            )
            StackSectionHeader(stringResource(texts.title))
            when {
                items.isEmpty() -> StackPlaceholderRow(stringResource(texts.none))
                found.isEmpty() -> StackNoResults(text)
                text.isEmpty() -> header?.invoke()
            }
        }
        stackGroup(found, key, row)
        texts.note?.let { item(key = "note") { StackSectionFooter(stringResource(it)) } }
    }
}

private class PickTexts(val showAll: StringResource, val title: StringResource, val none: StringResource, val note: StringResource? = null)

@Composable
private fun IdentifierStep(state: CreateProfileState, actions: CreateProfileActions, padding: PaddingValues) = PickStep(
    state,
    PickTexts(Res.string.show_all_bundle_ids, Res.string.choose_a_bundle_id, Res.string.no_bundle_ids_available_for_this_profile),
    state.identifiers,
    { listOf(it.name, it.identifier) },
    actions.onShowAll,
    padding,
    { it.id },
) { identifier, position ->
    StackListRow(
        identifier.name,
        subtitle = identifier.identifier,
        onClick = { actions.onIdentifier(identifier) },
        isSelected = (identifier.id == state.identifierId).takeIf { state.identifierId != null },
        position = position,
    )
}

@Composable
private fun CertificatesStep(state: CreateProfileState, actions: CreateProfileActions, padding: PaddingValues) = PickStep(
    state,
    PickTexts(
        Res.string.show_all_certificates,
        Res.string.pick_one_or_more_certificates,
        Res.string.no_matching_certificates_toggle_show_all,
        Res.string.android_expired_not_shown,
    ),
    state.certificates,
    { listOf(it.displayName, it.name, it.serialNumber) },
    actions.onShowAll,
    padding,
    { it.id },
) { certificate, position ->
    val expires = certificate.expirationDate?.let { stringResource(Res.string.expires_3f79, it.asDate()) }
    StackCheckRow(
        certificate.displayName,
        certificate.id in state.certificateIds,
        { actions.onCertificate(certificate, it) },
        subtitle = listOfNotNull(CertificateTypes.name(certificate.certificateType).asString(), expires).joinToString(" · "),
        position = position,
    )
}

@Composable
private fun DevicesStep(state: CreateProfileState, actions: CreateProfileActions, padding: PaddingValues) = PickStep(
    state,
    PickTexts(
        Res.string.show_all_devices,
        Res.string.pick_devices,
        Res.string.no_devices_registered_for_this_platform,
        Res.string.android_devices_enabled_only,
    ),
    state.devices,
    { listOf(it.name, it.udid, it.model) },
    actions.onShowAll,
    padding,
    { it.id },
    header = {
        SelectAllRow(state.deviceIds.size, state.devices.size, actions.onAllDevices, Modifier.padding(bottom = Spacing.s))
    },
) { device, position ->
    StackCheckRow(
        device.name,
        device.id in state.deviceIds,
        { actions.onDevice(device, it) },
        subtitle = listOfNotNull(deviceClassName(device.deviceClass), device.udid).joinToString(" · "),
        position = position,
    )
}

@Composable
private fun NameStep(state: CreateProfileState, name: DraftField, isCreating: Boolean, padding: PaddingValues) = StackFormColumn(padding) {
    state.error?.let { StackInlineError(it.asString()) }
    StackTextField(
        name.state,
        stringResource(Res.string.profile_name),
        Modifier.fillMaxWidth(),
        supportingText = stringResource(Res.string.a_short_descriptive_name_e_g_myapp),
        errorText = name.error?.asString(),
        enabled = !isCreating,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
    val summary = buildList {
        add(
            stringResource(Res.string.type) to state.kind
                ?.label
                ?.asString()
                .orEmpty(),
        )
        add(stringResource(Res.string.bundle_id) to state.identifier?.identifier.orEmpty())
        add(stringResource(Res.string.certificates) to state.certificateIds.size.toString())
        if (state.kind?.needsDevices == true) add(stringResource(Res.string.devices) to state.deviceIds.size.toString())
    }
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        Column {
            StackSectionHeader(stringResource(Res.string.summary))
            summary.forEachIndexed { index, (title, value) ->
                StackListRow(title, value = value, position = RowPosition(index, summary.size))
            }
        }
    }
}

// Previews

internal val previewProfileState = CreateProfileState(
    step = ProfileStep.DEVICES,
    kind = ProfileKind.IOS_DEVELOPMENT,
    identifierId = "B1",
    certificateIds = setOf("C1"),
    deviceIds = setOf("D1"),
    parts = ProfileParts(previewIdentifiers, previewCertificates, previewDevices.filter { it.isEnabled }),
    isLoading = false,
)

@Composable
private fun Preview(state: CreateProfileState) = PreviewTheme {
    CreateProfileScreen(
        state,
        DraftField("Trailhead Development"),
        isCreating = false,
        rememberStackSnackbarState(),
        CreateProfileActions(),
    )
}

@StackScreenPreview
@Composable
private fun KindPreview() = Preview(CreateProfileState())

@StackScreenPreview
@Composable
private fun DevicesStepPreview() = Preview(previewProfileState)

@StackScreenPreview
@Composable
private fun NameStepPreview() = Preview(previewProfileState.copy(step = ProfileStep.NAME))

@StackScreenPreview
@Composable
private fun ProfileCreatedPreview() = Preview(previewProfileState.copy(created = previewProfiles.first()))
