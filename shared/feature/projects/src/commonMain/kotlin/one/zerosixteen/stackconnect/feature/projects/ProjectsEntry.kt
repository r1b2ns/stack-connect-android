package one.zerosixteen.stackconnect.feature.projects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsOpen
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NewProjectRoute
import one.zerosixteen.stackconnect.core.navigation.ProjectRoute
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.feature.projects.common.route
import one.zerosixteen.stackconnect.feature.projects.delivery.DeliveryTracker
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectActions
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectScreen
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectViewModel
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectWindow
import one.zerosixteen.stackconnect.feature.projects.editor.EditorMode
import one.zerosixteen.stackconnect.feature.projects.editor.ProjectEditor
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListActions
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListScreen
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListViewModel
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListWindow
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListWindows
import one.zerosixteen.stackconnect.feature.projects.list.ProjectsIntro
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPicker
import one.zerosixteen.stackconnect.feature.projects.revenue.Revenue
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The second tab, and the two screens that tell what became of a release. */
internal class ProjectsEntry : FeatureEntry {
    override val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> =
        mapOf(TopLevelDestination.PROJECTS to { navigator -> ProjectsRoot(navigator) })

    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<ProjectRoute> { Project(it.toRoute<ProjectRoute>().projectId, navigator, navigator::back) }
        composable<NewProjectRoute> { NewProject(navigator) }
        composable<DeliveryRoute> { DeliveryTracker(it.toRoute<DeliveryRoute>(), navigator) }
        composable<RevenueRoute> { Revenue(it.toRoute<RevenueRoute>(), navigator) }
    }
}

@Composable
private fun ProjectsRoot(navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> Projects(onOpen, selectedId) },
            detail = { id, onBack -> key(id) { Project(id, navigator, onBack) } },
        )
    } else {
        Projects(onOpen = { navigator.open(ProjectRoute(it)) })
    }
}

/** A shortcut or another area asked for it. On a wide window the editor does not cover the page: the projects are behind it. */
@Composable
private fun NewProject(navigator: Navigator) {
    if (currentWidthClass() != WidthClass.COMPACT) {
        val state by koinViewModel<ProjectListViewModel>().state.collectAsStateWithLifecycle()
        ProjectListScreen(state, ProjectListActions(), rememberStackSnackbarState())
    }
    ProjectEditor(EditorMode.New(), session = "new", onClose = navigator::back) { id ->
        navigator.back()
        navigator.open(ProjectRoute(id))
    }
}

@Composable
private fun Projects(onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<ProjectListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val window by viewModel.window.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        ProjectListScreen(
            state,
            ProjectListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.PROJECT)
                    onOpen(it)
                },
                onWindow = viewModel::open,
                onCloseTip = viewModel::closeTip,
            ),
            snackbar,
            selectedId = selectedId,
        )
    }
    KeepsOpen(viewModel, (window as? ProjectListWindow.Editor)?.run { groupId.orEmpty() }) { viewModel.reopenEditor(it.ifEmpty { null }) }
    window?.let { ProjectListWindows(it, state, viewModel, onOpen) }
    if (state.showsIntro && window == null) {
        TrackedScreen(AnalyticsScreen.PROJECTS_INTRO) {
            ProjectsIntro(
                hasProjects = state.rows.isNotEmpty(),
                onTap = { viewModel.tap(it, AnalyticsScreen.PROJECTS_INTRO) },
                onClose = viewModel::closeIntro,
                onCreate = { viewModel.open(ProjectListWindow.Editor(groupId = null)) },
            )
        }
    }
}

/** @param onBack `null` beside the list */
@Composable
private fun Project(id: String, navigator: Navigator, onBack: (() -> Unit)?) {
    // The windows over the project keep what was typed while another screen is open, so it stays as long as the screen below.
    val viewModel = koinViewModel<ProjectViewModel>(key = "project.$id") { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val window by viewModel.window.collectAsStateWithLifecycle()
    val isDeleted by viewModel.isDeleted.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(isDeleted) { if (isDeleted) onBack?.invoke() }
    if (isDeleted) {
        StackNothingSelected()
        return
    }
    FeatureScreen(viewModel, snackbar) {
        ProjectScreen(
            state,
            ProjectActions(
                onBack = onBack,
                onItem = { candidate ->
                    viewModel.tap(AnalyticsButton.PROJECT_ITEM)
                    candidate.item.route?.let(navigator::open)
                },
                onPin = viewModel::setPinned,
                onRemove = viewModel::remove,
                onLinkItems = viewModel::openItems,
                onEdit = viewModel::openEditor,
                onDelete = viewModel::delete,
            ),
            snackbar,
        )
    }
    KeepsOpen(viewModel, (window as? ProjectWindow.Editor)?.let { id }) { viewModel.reopenEditor() }
    val project = state.project ?: return
    when (val open = window) {
        is ProjectWindow.Editor -> ProjectEditor(EditorMode.Edit(id), "$id.${open.session}", viewModel::close) { viewModel.close() }

        is ProjectWindow.Items -> ItemPicker(
            "$id.${open.session}",
            project.items.filter { it !is StackProjectItem.Unknown },
            viewModel::link,
            viewModel::close,
        )

        null -> Unit
    }
}
