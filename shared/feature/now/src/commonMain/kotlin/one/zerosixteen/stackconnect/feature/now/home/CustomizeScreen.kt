package one.zerosixteen.stackconnect.feature.now.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.HomeWidgetGroup
import one.zerosixteen.stackconnect.core.now.NowLayouts.move
import one.zerosixteen.stackconnect.core.now.pinsFirebaseProject
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.android_now_reorder_label
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.choose_project
import one.zerosixteen.stackconnect.core.resources.connect_a_firebase_account_to_add_these
import one.zerosixteen.stackconnect.core.resources.customize_widgets
import one.zerosixteen.stackconnect.core.resources.no_active_widgets
import one.zerosixteen.stackconnect.core.resources.now_target_picker_empty_title
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.core.resources.now_widget_remove_label
import one.zerosixteen.stackconnect.core.resources.now_widgets_add_label
import one.zerosixteen.stackconnect.core.resources.open_your_firebase_projects_once_so_they
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun CustomizeWidgets(navigator: Navigator) {
    val viewModel = koinViewModel<CustomizeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    FeatureScreen(viewModel, rememberStackSnackbarState()) {
        CustomizeScreen(
            state,
            CustomizeActions(
                onBack = navigator::back,
                onAdd = viewModel::add,
                onRemove = viewModel::remove,
                onDrag = viewModel::drag,
                onDrop = viewModel::drop,
                onMove = viewModel::move,
            ),
        )
    }
}

@Immutable
internal class CustomizeActions(
    val onBack: () -> Unit = {},
    val onAdd: (HomeWidgetKind, FirebaseProjectNumbers?) -> Unit = { _, _ -> },
    val onRemove: (HomeWidgetConfiguration) -> Unit = {},
    val onDrag: (from: String, to: String) -> Unit = { _, _ -> },
    val onDrop: () -> Unit = {},
    val onMove: (HomeWidgetConfiguration, Int) -> Unit = { _, _ -> },
)

@Composable
internal fun CustomizeScreen(state: CustomizeState, actions: CustomizeActions, modifier: Modifier = Modifier) {
    var choosing by rememberSaveable { mutableStateOf<HomeWidgetKind?>(null) }
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.customize_widgets), onBack = actions.onBack, scrollBehavior = it) },
        modifier = modifier,
    ) { padding ->
        if (state.isLoading) StackLoading(Modifier.padding(padding)) else Widgets(state, actions, padding) { choosing = it }
    }
    choosing?.let { kind ->
        ProjectChooser(
            kind,
            state,
            onPick = {
                choosing = null
                actions.onAdd(kind, it)
            },
            onDismiss = { choosing = null },
        )
    }
}

@Composable
private fun Widgets(state: CustomizeState, actions: CustomizeActions, padding: PaddingValues, onChoose: (HomeWidgetKind) -> Unit) {
    val list = rememberLazyListState()
    val ids = state.active.map { it.id }
    val reorder = rememberStackReorderState(
        list,
        canMove = { _, to -> to in ids },
        onMove = { from, to -> actions.onDrag(from as String, to as String) },
        onDrop = actions.onDrop,
    )
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = Spacing.xl)) {
        item(key = "active") { StackSectionHeader(stringResource(Res.string.active)) }
        if (state.active.isEmpty()) {
            item(key = "none") {
                StackPlaceholderRow(stringResource(Res.string.no_active_widgets), Modifier.padding(horizontal = screenMargin()))
            }
        }
        stackGroup(state.active, key = { it.id }) { widget, position ->
            ActiveRow(widget, position, actions, Modifier.stackReorderItem(reorder, widget.id)) { label ->
                StackReorderHandle(reorder, widget.id, label, moves(widget, position, actions))
            }
        }
        HomeWidgetGroup.entries.forEach { group ->
            item(key = group.name) { StackSectionHeader(group.title.asString()) }
            stackGroup(group.kinds, key = { it.raw }) { kind, position ->
                GalleryRow(kind, position, isAdded = state.isActive(kind) && !kind.pinsFirebaseProject) {
                    if (kind.pinsFirebaseProject) onChoose(kind) else actions.onAdd(kind, null)
                }
            }
        }
    }
}

@Composable
private fun moves(widget: HomeWidgetConfiguration, position: RowPosition, actions: CustomizeActions): List<StackAction> = listOf(
    StackAction(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, isEnabled = position.index > 0) {
        actions.onMove(widget, -1)
    },
    StackAction(
        stringResource(Res.string.now_widget_move_down),
        StackIcons.ArrowDownward,
        isEnabled = position.index < position.count - 1,
    ) { actions.onMove(widget, 1) },
)

@Composable
private fun ActiveRow(
    widget: HomeWidgetConfiguration,
    position: RowPosition,
    actions: CustomizeActions,
    modifier: Modifier,
    handle: @Composable (label: String) -> Unit,
) {
    val title = widget.kind.title.asString()
    val name = listOfNotNull(title, widget.firebaseProject?.displayName).joinToString(" · ")
    StackListRow(
        title,
        modifier,
        subtitle = widget.firebaseProject?.displayName,
        leading = { StackIcon(widget.kind.icon, contentDescription = null) },
        trailing = {
            Row {
                StackIconButton(
                    StackIcons.Delete,
                    stringResource(Res.string.now_widget_remove_label, name),
                    { actions.onRemove(widget) },
                    tint = MaterialTheme.colorScheme.error,
                )
                handle(stringResource(Res.string.android_now_reorder_label, name))
            }
        },
        position = position,
    )
}

/** @param isAdded a kind that is there once: the mark says it, and there is nothing more to add */
@Composable
private fun GalleryRow(kind: HomeWidgetKind, position: RowPosition, isAdded: Boolean, onAdd: () -> Unit) {
    val title = kind.title.asString()
    StackListRow(
        title,
        subtitle = kind.summary.asString(),
        leading = { StackIcon(kind.icon, contentDescription = null) },
        trailing = {
            if (isAdded) {
                StackIcon(StackIcons.Check, stringResource(Res.string.active), tint = MaterialTheme.colorScheme.primary)
            } else {
                StackIconButton(StackIcons.Add, stringResource(Res.string.now_widgets_add_label, title), onAdd)
            }
        },
        position = position,
    )
}

/** By account: two of them can have projects of one name. */
@Composable
private fun ProjectChooser(kind: HomeWidgetKind, state: CustomizeState, onPick: (FirebaseProjectNumbers) -> Unit, onDismiss: () -> Unit) =
    StackBottomSheet(onDismiss, title = stringResource(Res.string.choose_project)) {
        if (state.projects.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.now_target_picker_empty_title),
                message = stringResource(
                    if (state.hasFirebaseAccount) {
                        Res.string.open_your_firebase_projects_once_so_they
                    } else {
                        Res.string.connect_a_firebase_account_to_add_these
                    },
                ),
                icon = kind.icon,
            )
            return@StackBottomSheet
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            state.projects.groupBy { it.accountId }.values.forEach { projects ->
                StackSectionHeader(projects.first().accountName)
                projects.forEachIndexed { index, project ->
                    val isUsed = state.follows(kind, project)
                    StackListRow(
                        project.name,
                        subtitle = stringResource(Res.string.active).takeIf { isUsed },
                        leading = { StackProviderTile(ProviderType.FIREBASE) },
                        onClick = { onPick(project) },
                        enabled = !isUsed,
                        position = RowPosition(index, projects.size),
                    )
                }
            }
        }
    }

@StackScreenPreview
@Composable
private fun CustomizePreview() = PreviewTheme {
    val active = listOf(HomeWidgetKind.IN_REVIEW, HomeWidgetKind.RUNNING_PIPELINES).map { HomeWidgetConfiguration(it.name, it) }
    CustomizeScreen(CustomizeState(isLoading = false, active = active), CustomizeActions())
}
