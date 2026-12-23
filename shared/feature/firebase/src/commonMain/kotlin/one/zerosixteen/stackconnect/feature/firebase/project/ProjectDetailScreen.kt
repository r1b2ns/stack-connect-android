package one.zerosixteen.stackconnect.feature.firebase.project

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.navigation.FirebaseAnalyticsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RemoteConfigRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.analytics_dashboard
import one.zerosixteen.stackconnect.core.resources.android_firebase_edit_order
import one.zerosixteen.stackconnect.core.resources.android_move_item
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.location
import one.zerosixteen.stackconnect.core.resources.messaging
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.core.resources.project
import one.zerosixteen.stackconnect.core.resources.project_id
import one.zerosixteen.stackconnect.core.resources.remote_config
import one.zerosixteen.stackconnect.core.resources.services
import one.zerosixteen.stackconnect.core.resources.storage
import one.zerosixteen.stackconnect.core.resources.this_firebase_project_is_no_longer
import one.zerosixteen.stackconnect.feature.firebase.FirebaseAppsRoute
import one.zerosixteen.stackconnect.feature.firebase.MessagingRoute
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.TILE
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import one.zerosixteen.stackconnect.feature.firebase.data.FirebaseService
import one.zerosixteen.stackconnect.feature.firebase.projects.previewProjects
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ProjectDetail(accountId: String, projectId: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<ProjectDetailViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberCopy()
    FeatureScreen(viewModel, snackbar) {
        ProjectDetailScreen(
            state,
            ProjectDetailActions(
                onCopy = {
                    viewModel.tap(AnalyticsButton.COPY)
                    copy(it)
                },
                onOpen = { service ->
                    viewModel.tap(service.button)
                    navigator.open(service.route(accountId, projectId))
                },
                onMove = viewModel::move,
                onSaveOrder = viewModel::saveOrder,
                failure = failureActions(viewModel, accountId, navigator, onBack, viewModel::retry),
            ),
            snackbar,
        )
    }
}

private val FirebaseService.button: AnalyticsButton
    get() = when (this) {
        FirebaseService.APPS -> AnalyticsButton.APPS
        FirebaseService.REMOTE_CONFIG -> AnalyticsButton.REMOTE_CONFIG
        FirebaseService.MESSAGING -> AnalyticsButton.MESSAGING
        FirebaseService.ANALYTICS -> AnalyticsButton.ANALYTICS
    }

private fun FirebaseService.route(accountId: String, projectId: String): Route = when (this) {
    FirebaseService.APPS -> FirebaseAppsRoute(accountId, projectId)
    FirebaseService.REMOTE_CONFIG -> RemoteConfigRoute(accountId, projectId)
    FirebaseService.MESSAGING -> MessagingRoute(accountId, projectId)
    FirebaseService.ANALYTICS -> FirebaseAnalyticsRoute(accountId, projectId)
}

internal class ProjectDetailActions(
    val onCopy: (String) -> Unit = {},
    val onOpen: (FirebaseService) -> Unit = {},
    val onMove: (FirebaseService, FirebaseService) -> Unit = { _, _ -> },
    val onSaveOrder: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

@Composable
internal fun ProjectDetailScreen(
    state: ProjectDetailState,
    actions: ProjectDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) {
    var isReordering by rememberSaveable { mutableStateOf(false) }
    StackBackHandler(isEnabled = isReordering) { isReordering = false }
    StackScaffold(
        topBar = { behavior ->
            if (isReordering) {
                StackTopAppBar(
                    stringResource(Res.string.android_firebase_edit_order),
                    onBack = { isReordering = false },
                    scrollBehavior = behavior,
                )
            } else {
                val edit = StackAction(stringResource(Res.string.android_firebase_edit_order), StackIcons.SwapVert) { isReordering = true }
                StackTopAppBar(
                    state.project?.displayName.orEmpty(),
                    onBack = actions.failure.onBack,
                    menu = if (state.project == null) emptyList() else listOf(listOf(edit)),
                    scrollBehavior = behavior,
                )
            }
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        val failure = state.load.blocking(hasContent = state.project != null)
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.isGone -> StackEmptyState(
                stringResource(Res.string.this_firebase_project_is_no_longer),
                Modifier.padding(padding),
                icon = StackIcons.LocalFireDepartmentFilled,
            )

            state.project == null -> StackLoading(Modifier.padding(padding))

            else -> ProjectContent(state, state.project, actions, isReordering, padding)
        }
    }
}

@Composable
private fun ProjectContent(
    state: ProjectDetailState,
    project: FirebaseProjectModel,
    actions: ProjectDetailActions,
    isReordering: Boolean,
    padding: PaddingValues,
) {
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val keys = FirebaseService.entries.associateBy { it.key }
    val reorder = rememberStackReorderState(
        list,
        canMove = { from, to -> from in keys && to in keys },
        onMove = { from, to ->
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            actions.onMove(keys.getValue(from as String), keys.getValue(to as String))
        },
        onDrop = actions.onSaveOrder,
    )
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = Spacing.xl)) {
        if (!isReordering) {
            val facts = project.facts
            item(key = "project") { StackSectionHeader(stringResource(Res.string.project)) }
            item(key = "id") {
                StackCopyableRow(
                    stringResource(Res.string.project_id),
                    project.projectId,
                    { actions.onCopy(project.projectId) },
                    position = RowPosition(0, facts.size + 1),
                )
            }
            itemsIndexed(facts, key = { _, fact -> fact.first.key }) { index, (title, value) ->
                StackListRow(stringResource(title), subtitle = value, position = RowPosition(index + 1, facts.size + 1))
            }
        }
        item(key = "services") { StackSectionHeader(stringResource(Res.string.services)) }
        stackGroup(state.services, key = FirebaseService::key) { service, position ->
            StackListRow(
                stringResource(service.title),
                Modifier.stackReorderItem(reorder, service.key),
                leading = { StackIconTile(service.icon, service.color, size = TILE) },
                trailing = if (isReordering) ({ MoveHandle(reorder, service, state, actions) }) else null,
                onClick = if (isReordering) null else ({ actions.onOpen(service) }),
                position = position,
            )
        }
    }
}

private val FirebaseProjectModel.facts: List<Pair<StringResource, String>>
    get() = listOfNotNull(locationId?.let { Res.string.location to it }, storageBucket?.let { Res.string.storage to it })

@Composable
private fun MoveHandle(reorder: StackReorderState, service: FirebaseService, state: ProjectDetailState, actions: ProjectDetailActions) {
    fun step(label: String, icon: DrawableResource, step: Int): StackAction {
        val target = state.neighbour(service, step)
        return StackAction(label, icon, isEnabled = target != null) {
            if (target != null) {
                actions.onMove(service, target)
                actions.onSaveOrder()
            }
        }
    }
    StackReorderHandle(
        reorder,
        service.key,
        stringResource(Res.string.android_move_item, stringResource(service.title)),
        listOf(
            step(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, -1),
            step(stringResource(Res.string.now_widget_move_down), StackIcons.ArrowDownward, 1),
        ),
    )
}

private val FirebaseService.title: StringResource
    get() = when (this) {
        FirebaseService.APPS -> Res.string.apps_89dd
        FirebaseService.REMOTE_CONFIG -> Res.string.remote_config
        FirebaseService.MESSAGING -> Res.string.messaging
        FirebaseService.ANALYTICS -> Res.string.analytics_dashboard
    }

private val FirebaseService.icon: DrawableResource
    get() = when (this) {
        FirebaseService.APPS -> StackIcons.AppsFilled
        FirebaseService.REMOTE_CONFIG -> StackIcons.Tune
        FirebaseService.MESSAGING -> StackIcons.NotificationsFilled
        FirebaseService.ANALYTICS -> StackIcons.BarChartFilled
    }

private val FirebaseService.color: Color
    get() = when (this) {
        FirebaseService.APPS -> TileColors.blue
        FirebaseService.REMOTE_CONFIG -> TileColors.green
        FirebaseService.MESSAGING -> TileColors.purple
        FirebaseService.ANALYTICS -> TileColors.teal
    }

@StackScreenPreview
@Composable
private fun ProjectDetailPreview() = PreviewTheme {
    val state = ProjectDetailState(LoadState(isSyncing = false), previewProjects.last())
    ProjectDetailScreen(state, ProjectDetailActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun ProjectGonePreview() = PreviewTheme {
    ProjectDetailScreen(ProjectDetailState(LoadState(isSyncing = false)), ProjectDetailActions(), rememberStackSnackbarState())
}
