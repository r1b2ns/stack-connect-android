package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.Capabilities
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.BundleCapabilityModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.AccountFeature
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_disable_capability
import one.zerosixteen.stackconnect.core.resources.android_disable_capability_text
import one.zerosixteen.stackconnect.core.resources.android_edit_name
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.capabilities
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_identifier
import one.zerosixteen.stackconnect.core.resources.delete_this_identifier
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.disable
import one.zerosixteen.stackconnect.core.resources.id
import one.zerosixteen.stackconnect.core.resources.identifiers
import one.zerosixteen.stackconnect.core.resources.loading_capabilities
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.new_identifier
import one.zerosixteen.stackconnect.core.resources.no_bundle_identifiers_found_for_this
import one.zerosixteen.stackconnect.core.resources.no_capabilities_enabled
import one.zerosixteen.stackconnect.core.resources.no_identifiers
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.reverse_dns_format_e_g_com_company_app
import one.zerosixteen.stackconnect.core.resources.search_identifiers
import one.zerosixteen.stackconnect.core.resources.seed_id
import one.zerosixteen.stackconnect.core.resources.some_capabilities_require_additional
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.this_action_cannot_be_undone
import one.zerosixteen.stackconnect.feature.appstoreteam.IdentifierRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun IdentifiersPanes(accountId: String, navigator: Navigator) = Panes(
    navigator,
    route = { IdentifierRoute(accountId, it) },
    list = { selectedId, onOpen -> Identifiers(accountId, navigator, onOpen, selectedId) },
    detail = { id, onBack -> IdentifierDetail(accountId, id, onBack) },
)

@Composable
private fun Identifiers(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String?) {
    val viewModel = koinViewModel<IdentifiersViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    var isCreating by rememberSaveable { mutableStateOf(false) }
    FeatureScreen(viewModel, snackbar) {
        IdentifiersScreen(
            state,
            SigningListActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onOpen = {
                    viewModel.tap(AnalyticsButton.IDENTIFIER)
                    onOpen(it.id)
                },
                onShareLink = { share(it, "") },
            ),
            onAdd = {
                viewModel.tap(AnalyticsButton.ADD)
                isCreating = true
            },
            snackbar,
            selectedId = selectedId,
        )
        if (isCreating) ScreenScope { NewIdentifier(accountId) { isCreating = false } }
    }
}

@Composable
internal fun IdentifiersScreen(
    state: SigningListState<BundleIdentifierModel>,
    actions: SigningListActions<BundleIdentifierModel>,
    onAdd: () -> Unit,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = SigningListScreen(
    SigningListTexts(
        Res.string.identifiers,
        Res.string.search_identifiers,
        Res.string.no_identifiers,
        Res.string.no_bundle_identifiers_found_for_this,
        StackIcons.AppsFilled,
    ),
    state,
    actions,
    snackbar,
    id = { it.id },
    groups = listOf(null to state.items.sortedByName { it.name }),
    fields = { listOf(it.name, it.identifier) },
    addAction = { StackFab(stringResource(Res.string.new_identifier), StackIcons.Add, onAdd) },
    row = { identifier ->
        StackRow(
            action = action,
            position = position,
            leading = { StackIcon(StackIcons.AppsFilled, contentDescription = null) },
            supporting = { Text(identifier.identifier) },
        ) { Text(identifier.name) }
    },
    modifier,
    selectedId,
)

@Composable
internal fun IdentifierDetail(accountId: String, id: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<IdentifierViewModel> { parametersOf(accountId, id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    SigningDetail(viewModel, state, onBack, snackbar) {
        IdentifierScreen(
            state,
            capabilities,
            isWriting,
            snackbar,
            onBack,
            IdentifierActions(
                onRefresh = viewModel::refresh,
                onRename = viewModel::askToRename,
                onDelete = { viewModel.askToDelete() },
                onToggle = viewModel::toggle,
                onRetry = viewModel::loadCapabilities,
                onCopy = { viewModel.tap(AnalyticsButton.COPY) },
            ),
        )
        when (val prompt = state.prompt) {
            null, SigningPrompt.DisableDevice -> Unit

            SigningPrompt.Rename -> StackNameDialog(
                stringResource(Res.string.android_edit_name),
                stringResource(Res.string.name),
                state.item?.name.orEmpty(),
                viewModel::rename,
                viewModel::closePrompt,
            )

            SigningPrompt.Delete -> ConfirmDialog(
                stringResource(Res.string.delete_this_identifier),
                stringResource(Res.string.this_action_cannot_be_undone),
                Res.string.delete,
                viewModel::confirm,
                viewModel::closePrompt,
            )

            is SigningPrompt.DisableCapability -> ConfirmDialog(
                stringResource(Res.string.android_disable_capability, Capabilities.name(prompt.capability.capabilityType)),
                stringResource(Res.string.android_disable_capability_text),
                Res.string.disable,
                viewModel::confirm,
                viewModel::closePrompt,
            )
        }
    }
}

internal class IdentifierActions(
    val onRefresh: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onToggle: (CapabilityRow) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onCopy: () -> Unit = {},
)

@Composable
internal fun IdentifierScreen(
    state: SigningDetailState<BundleIdentifierModel>,
    capabilities: CapabilitiesState,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    actions: IdentifierActions,
    modifier: Modifier = Modifier,
) {
    val identifier = state.item
    // An Apple ID can change what an identifier does, but not the identifier.
    val denial = state.account?.let(AccountFeature.IDENTIFIER_CHANGES::denial)
    val copy = rememberCopy()
    StackScaffold(
        topBar = {
            StackTopAppBar(
                identifier?.identifier.orEmpty(),
                onBack = onBack,
                menu = detailMenu(
                    actions.onRefresh,
                    Res.string.delete_identifier,
                    identifier != null && state.canDelete && denial == null && !isWriting,
                    actions.onDelete,
                ),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
    ) { padding ->
        LoadedList(state.load, padding, actions.onRefresh) {
            if (identifier == null) return@LoadedList
            item(key = "name") { NameRow(identifier.name, state.canEdit && denial == null, isWriting, actions.onRename) }
            if (denial != null) item(key = "denial") { StackNoticeRow(denial.asString()) }
            signingFacts(identifierFacts(identifier)) {
                actions.onCopy()
                copy(it)
            }
            capabilities(capabilities, state.canEdit, isWriting, actions)
        }
    }
}

private fun LazyListScope.capabilities(state: CapabilitiesState, canEdit: Boolean, isWriting: Boolean, actions: IdentifierActions) {
    item(key = "capabilities") {
        StackSectionHeader(stringResource(Res.string.capabilities))
        if (state.isLoading) StackLoading(label = stringResource(Res.string.loading_capabilities))
        state.error?.let { StackInlineError(it.asString(), Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    // Without the right to change them only those that are on say something.
    val rows = if (canEdit) state.rows else state.rows.filter { it.enabled != null }
    if (rows.isEmpty() && !state.isLoading && state.error == null) {
        item(key = "none") { StackPlaceholderRow(stringResource(Res.string.no_capabilities_enabled)) }
    }
    stackGroup(rows, key = { it.type }) { row, position ->
        if (canEdit) {
            StackToggleRow(
                row.name,
                row.enabled != null,
                { actions.onToggle(row) },
                enabled = !isWriting,
                position = position,
                state = if (row.type == state.busyType) SaveState.Saving(stringResource(Res.string.syncing)) else SaveState.Idle,
            )
        } else {
            StackListRow(row.name, position = position)
        }
    }
    if (canEdit && rows.isNotEmpty()) {
        item(key = "note") { StackSectionFooter(stringResource(Res.string.some_capabilities_require_additional)) }
    }
}

/** What something is called, with a pencil when the account may change it. */
@Composable
internal fun NameRow(name: String, canEdit: Boolean, isBusy: Boolean, onEdit: () -> Unit) = StackListRow(
    name,
    Modifier.padding(top = Spacing.s),
    overline = stringResource(Res.string.name),
    trailing = if (canEdit) {
        { StackIconButton(StackIcons.Edit, stringResource(Res.string.android_edit_name), onEdit, enabled = !isBusy) }
    } else {
        null
    },
    position = RowPosition(0, 1),
)

private fun identifierFacts(identifier: BundleIdentifierModel): List<SigningFact> = listOfNotNull(
    signingFact(Res.string.bundle_id, identifier.identifier, isMonospaced = true, copies = true),
    SigningFact(Res.string.platform, Platforms.identifierName(identifier.platform)),
    signingFact(Res.string.seed_id, identifier.seedId, isMonospaced = true, copies = true),
    signingFact(Res.string.id, identifier.id, isMonospaced = true, copies = true),
)

@Composable
private fun NewIdentifier(accountId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<NewIdentifierViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    FeatureScreen(viewModel, rememberStackSnackbarState()) {
        NewIdentifierDialog(state, viewModel.identifier, viewModel.name, isSaving, viewModel::pick, viewModel::create) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
internal fun NewIdentifierDialog(
    state: SigningFormState,
    identifier: DraftField,
    name: DraftField,
    isSaving: Boolean,
    onPick: (String) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.new_identifier),
    onClose,
    stringResource(Res.string.create),
    onCreate,
    hasChanges = identifier.isChanged || name.isChanged,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        StackTextField(
            identifier.state,
            stringResource(Res.string.bundle_id),
            Modifier.fillMaxWidth(),
            supportingText = stringResource(Res.string.reverse_dns_format_e_g_com_company_app),
            errorText = identifier.error?.asString(),
            enabled = !isSaving,
            isMonospaced = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        )
        StackTextField(
            name.state,
            stringResource(Res.string.description),
            Modifier.fillMaxWidth(),
            errorText = name.error?.asString(),
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        PlatformChoice(listOf("IOS", "MAC_OS", "UNIVERSAL"), state.platform, isSaving, onPick)
    }
}

/** What an identifier or a device is for. */
@Composable
internal fun PlatformChoice(platforms: List<String>, selected: String, isSaving: Boolean, onPick: (String) -> Unit) =
    Column(Modifier.selectableGroup()) {
        StackSectionHeader(stringResource(Res.string.platform))
        CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
            platforms.forEachIndexed { index, platform ->
                StackRadioRow(
                    Platforms.identifierName(platform).asString(),
                    platform == selected,
                    { onPick(platform) },
                    enabled = !isSaving,
                    position = RowPosition(index, platforms.size),
                )
            }
        }
    }

// Previews

internal val previewIdentifiers = listOf(
    BundleIdentifierModel("B1", "com.northwind.trailhead", "Trailhead", "IOS", "NWLABS0001"),
    BundleIdentifierModel("B2", "com.northwind.ledger", "Ledger", "UNIVERSAL"),
)

@StackScreenPreview
@Composable
private fun IdentifiersPreview() = PreviewTheme {
    IdentifiersScreen(
        SigningListState(LoadState(hasContent = true), previewIdentifiers, canAdd = true),
        SigningListActions(),
        {},
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun IdentifierPreview() = PreviewTheme {
    IdentifierScreen(
        SigningDetailState(LoadState(hasContent = true), previewIdentifiers.first()),
        CapabilitiesState(
            listOf(CapabilityRow("ICLOUD", "iCloud", BundleCapabilityModel("1", "ICLOUD")), CapabilityRow("MAPS", "Maps", null)),
            isLoading = false,
        ),
        isWriting = false,
        rememberStackSnackbarState(),
        {},
        IdentifierActions(),
    )
}

@StackScreenPreview
@Composable
private fun NewIdentifierPreview() = PreviewTheme {
    NewIdentifierDialog(SigningFormState(), DraftField("com.northwind.trailhead"), DraftField(), isSaving = false, {}, {}, {})
}
