package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorDot
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_a_condition_to_target_specific_users
import one.zerosixteen.stackconnect.core.resources.android_move_item
import one.zerosixteen.stackconnect.core.resources.android_rc_conditions_timing
import one.zerosixteen.stackconnect.core.resources.conditions_97d4
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.duplicate
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.new_condition
import one.zerosixteen.stackconnect.core.resources.no_conditions
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ConditionListActions(
    val onOpen: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onDuplicate: (String) -> Unit = {},
    val onDelete: (String) -> Unit = {},
    val onMove: (String, String) -> Unit = { _, _ -> },
    val failure: FailureActions = FailureActions(onBack = {}),
)

@Composable
internal fun ConditionList(accountId: String, projectId: String, navigator: Navigator) {
    val viewModel = koinViewModel<ConditionListViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var edited by rememberSaveable { mutableStateOf<String?>(null) }
    FeatureScreen(viewModel, snackbar) {
        ConditionListScreen(
            state,
            ConditionListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.EDIT)
                    edited = it
                },
                onAdd = {
                    viewModel.tap(AnalyticsButton.ADD)
                    isAdding = true
                },
                onDuplicate = viewModel::duplicate,
                onDelete = viewModel::delete,
                onMove = viewModel::move,
                failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::retry),
            ),
            snackbar,
        )
    }
    if (isAdding || edited != null) {
        ScreenScope {
            ConditionEditor(accountId, projectId, edited, navigator) { isSaved ->
                if (isSaved) viewModel.tellSaved(isNew = edited == null)
                isAdding = false
                edited = null
            }
        }
    }
}

@Composable
internal fun ConditionListScreen(
    state: ConditionListState,
    actions: ConditionListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) {
    val failure = state.load.blocking(hasContent = state.conditions != null)
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.conditions_97d4), onBack = actions.failure.onBack, scrollBehavior = it) },
        modifier = modifier,
        snackbar = snackbar,
        floatingActionButton = {
            if (failure == null && state.conditions != null) {
                StackFab(stringResource(Res.string.new_condition), StackIcons.Add, actions.onAdd)
            }
        },
    ) { padding ->
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.conditions == null -> StackSkeletonRows(Modifier.padding(padding))

            state.conditions.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_conditions),
                Modifier.padding(padding),
                stringResource(Res.string.add_a_condition_to_target_specific_users),
                StackIcons.FilterList,
            )

            else -> Conditions(state, state.conditions, actions, padding)
        }
    }
}

@Composable
private fun Conditions(
    state: ConditionListState,
    conditions: List<RemoteConfigConditionInfo>,
    actions: ConditionListActions,
    padding: PaddingValues,
) {
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val names = conditions.mapTo(mutableSetOf()) { it.name }
    val reorder = rememberStackReorderState(
        list,
        canMove = { from, to -> from in names && to in names },
        onMove = { from, to ->
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            actions.onMove(from as String, to as String)
        },
        onDrop = {},
    )
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
        stackGroup(conditions, key = RemoteConfigConditionInfo::name) { condition, position ->
            ConditionRow(state, condition, actions, reorder, position)
        }
        // No condition can be called this: a name never has more than 100 characters.
        item(key = "footer".padEnd(MAX_CONDITION_NAME + 1)) { StackSectionFooter(stringResource(Res.string.android_rc_conditions_timing)) }
    }
}

@Composable
private fun ConditionRow(
    state: ConditionListState,
    condition: RemoteConfigConditionInfo,
    actions: ConditionListActions,
    reorder: StackReorderState,
    position: RowPosition,
) {
    val name = condition.name
    val color = condition.tagColor?.title?.let { stringResource(it) }
    StackRow(
        Modifier.stackReorderItem(reorder, name),
        action = RowAction.Click { actions.onOpen(name) },
        position = position,
        leading = { StackColorDot(condition.tagColor.color, Modifier.semantics { if (color != null) contentDescription = color }) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoveHandle(state, name, actions, reorder)
                StackOverflowMenu(conditionMenu(name, actions))
            }
        },
        supporting = {
            Column {
                condition.expression?.let {
                    Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.monospace())
                }
                condition.description?.ifBlank { null }?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        },
    ) { Text(name) }
}

@Composable
private fun conditionMenu(name: String, actions: ConditionListActions) = listOf(
    listOf(
        StackAction(stringResource(Res.string.edit), StackIcons.Edit) { actions.onOpen(name) },
        StackAction(stringResource(Res.string.duplicate), StackIcons.ContentCopy) { actions.onDuplicate(name) },
    ),
    listOf(StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) { actions.onDelete(name) }),
)

@Composable
private fun MoveHandle(state: ConditionListState, name: String, actions: ConditionListActions, reorder: StackReorderState) {
    fun step(label: String, icon: DrawableResource, step: Int): StackAction {
        val target = state.neighbour(name, step)
        return StackAction(label, icon, isEnabled = target != null) { if (target != null) actions.onMove(name, target) }
    }
    StackReorderHandle(
        reorder,
        name,
        stringResource(Res.string.android_move_item, name),
        listOf(
            step(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, -1),
            step(stringResource(Res.string.now_widget_move_down), StackIcons.ArrowDownward, 1),
        ),
    )
}

/** The last row can be scrolled above the button. */
private val ROOM_FOR_BUTTON = 96.dp

@Composable
private fun PreviewConditions(conditions: List<RemoteConfigConditionInfo>?) = PreviewTheme {
    ConditionListScreen(
        ConditionListState(LoadState(isSyncing = false), conditions),
        ConditionListActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun ConditionsPreview() = PreviewConditions(
    listOf(
        RemoteConfigConditionInfo("iOS users", "device.os == 'ios'", RemoteConfigTagColor.Blue, null),
        RemoteConfigConditionInfo("Brazil", "device.country in ['br']", RemoteConfigTagColor.Green, "Everybody in Brazil"),
        RemoteConfigConditionInfo(
            "Beta testers",
            "app.userProperty['beta_tester'].exactlyMatches(['true'])",
            RemoteConfigTagColor.Purple,
            null,
        ),
    ),
)

@StackScreenPreview
@Composable
private fun NoConditionsPreview() = PreviewConditions(emptyList())
