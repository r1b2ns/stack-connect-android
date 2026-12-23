package one.zerosixteen.stackconnect.feature.now.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.now.NowLayouts.move
import one.zerosixteen.stackconnect.core.now.NowWidget
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_now_edit_hint
import one.zerosixteen.stackconnect.core.resources.android_now_reorder_label
import one.zerosixteen.stackconnect.core.resources.now_edit_add_widget
import one.zerosixteen.stackconnect.core.resources.now_edit_title
import one.zerosixteen.stackconnect.core.resources.now_empty_add_widgets
import one.zerosixteen.stackconnect.core.resources.now_empty_message
import one.zerosixteen.stackconnect.core.resources.now_empty_title
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.core.resources.now_widget_remove
import one.zerosixteen.stackconnect.core.resources.now_widget_remove_label
import one.zerosixteen.stackconnect.core.resources.now_widget_remove_message
import one.zerosixteen.stackconnect.core.resources.now_widget_remove_title
import one.zerosixteen.stackconnect.feature.now.NowGalleryRoute
import one.zerosixteen.stackconnect.feature.now.common.ItemActions
import one.zerosixteen.stackconnect.feature.now.common.PreviewNow
import one.zerosixteen.stackconnect.feature.now.common.ProvideTime
import one.zerosixteen.stackconnect.feature.now.common.WidgetBody
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import one.zerosixteen.stackconnect.feature.now.common.WidgetHeader
import one.zerosixteen.stackconnect.feature.now.common.widgetTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun EditNow(source: String, navigator: Navigator) {
    val viewModel = koinViewModel<EditNowViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    EditNowScreen(
        state,
        EditNowActions(
            onDone = navigator::back,
            onAdd = { navigator.open(NowGalleryRoute("edit_mode")) },
            onDrag = viewModel::drag,
            onDrop = viewModel::drop,
            onMove = viewModel::move,
            onRemove = viewModel::remove,
            onKeep = viewModel::keep,
        ),
        snackbar,
    )
}

@Immutable
internal class EditNowActions(
    val onDone: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onDrag: (from: String, to: String) -> Unit = { _, _ -> },
    val onDrop: () -> Unit = {},
    /** One step up, -1, or down, 1. */
    val onMove: (NowWidget, Int) -> Unit = { _, _ -> },
    val onRemove: (NowWidget) -> Unit = {},
    /** The user thought better of it. */
    val onKeep: (NowWidget) -> Unit = {},
)

@Composable
internal fun EditNowScreen(state: EditNowState, actions: EditNowActions, snackbar: StackSnackbarState, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    var removedId by rememberSaveable { mutableStateOf<String?>(null) }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.now_edit_title),
                onBack = actions.onDone,
                actions = listOf(
                    StackAction(stringResource(Res.string.now_edit_add_widget), StackIcons.Add, onClick = actions.onAdd),
                ),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.widgets.isEmpty() -> StackEmptyState(
                stringResource(Res.string.now_empty_title),
                Modifier.padding(padding),
                message = stringResource(Res.string.now_empty_message),
                icon = StackIcons.AppsFilled,
                actionText = stringResource(Res.string.now_empty_add_widgets),
                onAction = actions.onAdd,
            )

            else -> ProvideTime(state.now, ticks = false) { Widgets(state, actions, list, padding) { removedId = it.id } }
        }
    }
    state.widgets.firstOrNull { it.id == removedId }?.let { widget ->
        RemoveWidgetDialog(
            widgetTitle(widget.kind, widget.body.targetName),
            onRemove = {
                removedId = null
                actions.onRemove(widget)
            },
            onKeep = {
                removedId = null
                actions.onKeep(widget)
            },
        )
    }
}

@Composable
internal fun RemoveWidgetDialog(title: String, onRemove: () -> Unit, onKeep: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.now_widget_remove_title, title),
    message = stringResource(Res.string.now_widget_remove_message),
    confirmText = stringResource(Res.string.now_widget_remove),
    onConfirm = onRemove,
    onDismiss = onKeep,
    isDestructive = true,
)

@Composable
private fun Widgets(
    state: EditNowState,
    actions: EditNowActions,
    list: LazyListState,
    padding: PaddingValues,
    onAskRemove: (NowWidget) -> Unit,
) {
    val ids = state.widgets.map { it.id }
    val reorder = rememberStackReorderState(
        list,
        canMove = { _, to -> to in ids },
        onMove = { from, to -> actions.onDrag(from as String, to as String) },
        onDrop = actions.onDrop,
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        list,
        padding.withExtra(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "hint", contentType = "hint") {
            Text(
                stringResource(Res.string.android_now_edit_hint),
                Modifier.card().padding(vertical = Spacing.s),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(state.widgets, key = { it.id }, contentType = { it.kind }) { widget ->
            val index = ids.indexOf(widget.id)
            EditCard(
                widget,
                state.context,
                Modifier.animateItem().stackReorderItem(reorder, widget.id).card(),
                onRemove = { onAskRemove(widget) },
            ) {
                StackReorderHandle(
                    reorder,
                    widget.id,
                    stringResource(Res.string.android_now_reorder_label, widgetTitle(widget.kind, widget.body.targetName)),
                    listOf(
                        StackAction(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, isEnabled = index > 0) {
                            actions.onMove(widget, -1)
                        },
                        StackAction(
                            stringResource(Res.string.now_widget_move_down),
                            StackIcons.ArrowDownward,
                            isEnabled = index < ids.lastIndex,
                        ) { actions.onMove(widget, 1) },
                    ),
                )
            }
        }
    }
}

/** One order from top to bottom: on a wide window the cards do not get wider than a text. */
@Composable
private fun Modifier.card(): Modifier = padding(horizontal = screenMargin()).widthIn(max = Sizes.maxContentWidth).fillMaxWidth()

/** Raised: it can be moved. Nothing in it opens. */
@Composable
private fun EditCard(
    widget: NowWidget,
    context: WidgetContext,
    modifier: Modifier,
    onRemove: () -> Unit,
    handle: @Composable () -> Unit,
) {
    val title = widgetTitle(widget.kind, widget.body.targetName)
    ElevatedCard(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.xs, top = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetHeader(widget.kind, widget.body.targetName, Modifier.weight(1f))
            StackIconButton(
                StackIcons.Delete,
                stringResource(Res.string.now_widget_remove_label, title),
                onRemove,
                tint = MaterialTheme.colorScheme.error,
            )
            handle()
        }
        Box(Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l)) {
            WidgetBody(widget.kind, widget.body, context.copy(isPreview = !widget.body.isEmpty), ItemActions())
        }
    }
}

@StackScreenPreview
@Composable
private fun EditNowPreview() = PreviewTheme {
    val state = EditNowState(isLoading = false, now = PreviewNow.now, widgets = PreviewNow.widgets, context = PreviewNow.context)
    EditNowScreen(state, EditNowActions(), rememberStackSnackbarState())
}
