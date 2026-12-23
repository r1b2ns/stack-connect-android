package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.LocalItemName
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_new_accessibility_declaration_will_be
import one.zerosixteen.stackconnect.core.resources.add_device
import one.zerosixteen.stackconnect.core.resources.android_features_supported
import one.zerosixteen.stackconnect.core.resources.android_not_supported
import one.zerosixteen.stackconnect.core.resources.android_publish
import one.zerosixteen.stackconnect.core.resources.android_publish_declaration
import one.zerosixteen.stackconnect.core.resources.android_supported
import one.zerosixteen.stackconnect.core.resources.app_accessibility
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_the
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_declaration
import one.zerosixteen.stackconnect.core.resources.draft
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.no_accessibility_declarations_found_tap
import one.zerosixteen.stackconnect.core.resources.no_declarations
import one.zerosixteen.stackconnect.core.resources.published_2ef4
import one.zerosixteen.stackconnect.core.resources.publishing_will_make_this_declaration
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.save_publish
import one.zerosixteen.stackconnect.core.resources.select_device_family
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.appstore.submit.shortTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun AppAccessibility(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<AccessibilityViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<AccessibilityDeclarationModel?>(null) }
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        AccessibilityScreen(
            state,
            snackbar,
            AccessibilityActions(
                onBack = navigator::back,
                onAdd = {
                    viewModel.tap(AnalyticsButton.ADD)
                    isAdding = true
                },
                onEdit = viewModel::edit,
                onDelete = {
                    viewModel.tap(AnalyticsButton.DELETE)
                    toDelete = it
                },
                onRefresh = viewModel::refresh,
            ),
            isWriting = isWriting && form == null && !isAdding,
        )
        if (isAdding) {
            TrackedScreen(AnalyticsScreen.APP_ACCESSIBILITY_ADD_DEVICE_FAMILY) {
                FamilySheet(state.missing, isWriting, { family -> viewModel.add(family) { isAdding = false } }) {
                    viewModel.tap(AnalyticsButton.CANCEL, AnalyticsScreen.APP_ACCESSIBILITY_ADD_DEVICE_FAMILY)
                    isAdding = false
                }
            }
        }
        form?.let {
            TrackedScreen(AnalyticsScreen.APP_ACCESSIBILITY_EDIT) {
                AccessibilityDialog(it, isWriting, viewModel::save, viewModel::publish, viewModel::closeForm)
            }
        }
        toDelete?.let {
            DeleteDialog(it, {
                viewModel.delete(it)
                toDelete = null
            }) {
                viewModel.tap(AnalyticsButton.CANCEL)
                toDelete = null
            }
        }
    }
}

@Immutable
internal class AccessibilityActions(
    val onBack: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onEdit: (AccessibilityDeclarationModel) -> Unit = {},
    val onDelete: (AccessibilityDeclarationModel) -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun AccessibilityScreen(
    state: AccessibilityState,
    snackbar: StackSnackbarState,
    actions: AccessibilityActions,
    modifier: Modifier = Modifier,
    isWriting: Boolean = false,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.app_accessibility),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { isWriting || (state.isRefreshing && !state.isLoading) },
    fillsWidth = true,
    floatingActionButton = {
        if (state.canAdd) StackFab(stringResource(Res.string.add_device), StackIcons.Add, actions.onAdd)
    },
) { padding ->
    StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), actions.onRefresh)

            state.declarations.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_declarations),
                Modifier.padding(padding),
                stringResource(Res.string.no_accessibility_declarations_found_tap),
                StackIcons.AccessibilityNew,
            )

            else -> LazyVerticalStaggeredGrid(
                StaggeredGridCells.Adaptive(CARD_WIDTH),
                Modifier.fillMaxSize(),
                // The last card stays clear of the button.
                contentPadding = padding.withExtra(top = Spacing.s, bottom = FAB_SPACE),
                verticalItemSpacing = Spacing.m,
            ) {
                items(state.declarations, key = { it.id }) { DeclarationCard(it, state, actions) }
            }
        }
    }
}

@Composable
private fun DeclarationCard(declaration: AccessibilityDeclarationModel, state: AccessibilityState, actions: AccessibilityActions) {
    val family = DeviceFamily.of(declaration.deviceFamily)
    val isDraft = declaration.state == AccessibilityStates.DRAFT
    val supported = AccessibilityFeature.entries.count { it.isOn(declaration) }
    val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) { actions.onDelete(declaration) }
    StackCard(
        Modifier.padding(horizontal = screenMargin()),
        title = familyName(declaration),
        subtitle = stringResource(Res.string.android_features_supported, supported, AccessibilityFeature.entries.size),
        icon = family?.icon ?: StackIcons.AccessibilityNew,
        accessory = if (isDraft && state.canDelete) ({ StackOverflowMenu(listOf(listOf(delete))) }) else null,
    ) {
        StackStatusLabel(
            stringResource(if (isDraft) Res.string.draft else Res.string.published_2ef4),
            if (isDraft) StatusTone.WARNING else StatusTone.SUCCESS,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            AccessibilityFeature.entries.forEach { FeatureLabel(it, it.isOn(declaration)) }
        }
        if (state.canEdit) {
            CompositionLocalProvider(LocalItemName provides familyName(declaration)) {
                StackButton(
                    stringResource(Res.string.edit),
                    { actions.onEdit(declaration) },
                    Modifier.align(Alignment.End),
                    ButtonEmphasis.TEXT,
                )
            }
        }
    }
}

/** On or off in its icon and its color, and in words for TalkBack. */
@Composable
private fun FeatureLabel(feature: AccessibilityFeature, isSupported: Boolean) {
    val state = stringResource(if (isSupported) Res.string.android_supported else Res.string.android_not_supported)
    val description = "${stringResource(feature.title)}, $state"
    StackStatusLabel(
        stringResource(feature.shortTitle),
        if (isSupported) StatusTone.SUCCESS else StatusTone.NEUTRAL,
        Modifier.clearAndSetSemantics { contentDescription = description },
        icon = if (isSupported) StackIcons.Check else feature.icon,
    )
}

@Composable
private fun familyName(declaration: AccessibilityDeclarationModel): String =
    DeviceFamily.of(declaration.deviceFamily)?.let { stringResource(it.title) } ?: declaration.deviceFamily

@Composable
internal fun FamilySheet(families: List<DeviceFamily>, isAdding: Boolean, onPick: (DeviceFamily) -> Unit, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.select_device_family)) {
        families.forEach { family ->
            StackListRow(
                stringResource(family.title),
                leading = { StackIcon(family.icon, contentDescription = null) },
                onClick = { onPick(family) },
                enabled = !isAdding,
            )
        }
        StackSectionFooter(stringResource(Res.string.a_new_accessibility_declaration_will_be))
    }

@Composable
internal fun AccessibilityDialog(
    form: AccessibilityForm,
    isSaving: Boolean,
    onSave: () -> Unit,
    onPublish: () -> Unit,
    onClose: () -> Unit,
) {
    var asksToPublish by rememberSaveable { mutableStateOf(false) }
    StackFormDialog(
        familyName(form.saved),
        onClose,
        stringResource(Res.string.save),
        onSave,
        form.hasChanges,
        isSaving = isSaving,
    ) { padding ->
        StackFormColumn(padding) {
            form.failure?.let { StackInlineError(it.asString()) }
            FeatureGroup.entries.forEach { group ->
                val features = AccessibilityFeature.entries.filter { it.group == group }
                Column {
                    StackSectionHeader(stringResource(group.title))
                    features.forEachIndexed { index, feature ->
                        StackToggleRow(
                            stringResource(feature.title),
                            feature.isOn(form.declaration),
                            { isOn -> form.declaration = feature.set(form.declaration, isOn) },
                            subtitle = stringResource(feature.text),
                            leading = { StackIcon(feature.icon, contentDescription = null) },
                            enabled = !isSaving,
                            position = RowPosition(index, features.size),
                        )
                    }
                }
            }
            if (form.saved.state == AccessibilityStates.DRAFT) {
                Column {
                    StackButton(
                        stringResource(Res.string.save_publish),
                        { asksToPublish = true },
                        Modifier.fillMaxWidth(),
                        size = ButtonSize.MEDIUM,
                        enabled = !isSaving,
                    )
                    StackSectionFooter(stringResource(Res.string.publishing_will_make_this_declaration))
                }
            }
        }
    }
    if (asksToPublish) {
        StackConfirmDialog(
            title = stringResource(Res.string.android_publish_declaration),
            message = stringResource(Res.string.publishing_will_make_this_declaration),
            confirmText = stringResource(Res.string.android_publish),
            onConfirm = {
                asksToPublish = false
                onPublish()
            },
            onDismiss = { asksToPublish = false },
        )
    }
}

@Composable
private fun DeleteDialog(declaration: AccessibilityDeclarationModel, onDelete: () -> Unit, onClose: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.delete_declaration),
    message = stringResource(Res.string.are_you_sure_you_want_to_delete_the, familyName(declaration)),
    confirmText = stringResource(Res.string.delete),
    onConfirm = onDelete,
    onDismiss = onClose,
    isDestructive = true,
)

private val CARD_WIDTH = 340.dp
private val FAB_SPACE = 96.dp

// Previews

private val previewDeclarations = listOf(
    AccessibilityDeclarationModel(
        "1",
        "IPHONE",
        AccessibilityStates.PUBLISHED,
        supportsDarkInterface = true,
        supportsLargerText = true,
        supportsVoiceover = true,
        supportsSufficientContrast = true,
    ),
    AccessibilityDeclarationModel("2", "IPAD", AccessibilityStates.DRAFT, supportsDarkInterface = true),
)

@StackScreenPreview
@Composable
private fun AccessibilityPreview() = PreviewTheme {
    AccessibilityScreen(
        AccessibilityState(isLoading = false, declarations = previewDeclarations, canAdd = true, canEdit = true, canDelete = true),
        rememberStackSnackbarState(),
        AccessibilityActions(),
    )
}

@StackScreenPreview
@Composable
private fun NoAccessibilityPreview() = PreviewTheme {
    AccessibilityScreen(AccessibilityState(isLoading = false, canAdd = true), rememberStackSnackbarState(), AccessibilityActions())
}

@StackScreenPreview
@Composable
private fun AccessibilityDialogPreview() = PreviewTheme {
    AccessibilityDialog(remember { AccessibilityForm(previewDeclarations.last()) }, isSaving = false, {}, {}, {})
}
