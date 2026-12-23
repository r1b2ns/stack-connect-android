package one.zerosixteen.stackconnect.feature.firebase.projects

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.none
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.FirebaseProjectStatus
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_the_server_check_your
import one.zerosixteen.stackconnect.core.resources.no_firebase_projects_found_for_this
import one.zerosixteen.stackconnect.core.resources.no_projects
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_project_id
import one.zerosixteen.stackconnect.core.resources.syncing_8a04
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.IssueCard
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.TILE
import one.zerosixteen.stackconnect.feature.firebase.common.label
import org.jetbrains.compose.resources.stringResource

internal class ProjectListActions(
    val onOpen: (String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param selectedId the project open in the pane beside the list. */
@Composable
internal fun ProjectListScreen(
    state: ProjectListState,
    actions: ProjectListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = StackScaffold(
    topBar = { behavior ->
        StackLargeTopAppBar(
            state.accountName,
            behavior,
            onBack = actions.failure.onBack,
            actions = listOf(
                StackAction(stringResource(Res.string.account_settings), StackIcons.Settings, onClick = actions.onOpenSettings),
            ),
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
        )
    },
    modifier = modifier,
    kind = ScreenKind.TOP_LEVEL,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_8a04).takeIf { state.load.isSyncing && state.projects != null },
) { padding ->
    val failure = state.load.blocking(hasContent = state.projects != null)
    StackPullToRefresh(state.load.isSyncing && state.projects != null, actions.onRefresh) {
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
            state.projects == null -> StackSkeletonRows(Modifier.padding(padding))
            state.projects.isEmpty() -> NoProjects(state, actions, Modifier.padding(padding))
            else -> ProjectRows(state, state.projects, actions, padding, selectedId)
        }
    }
}

@Composable
private fun NoProjects(state: ProjectListState, actions: ProjectListActions, modifier: Modifier) = Column(modifier) {
    IssueCard(state.issues, actions.failure.onReconnect)
    StackEmptyState(
        stringResource(Res.string.no_projects),
        message = stringResource(Res.string.no_firebase_projects_found_for_this),
        icon = StackIcons.LocalFireDepartmentFilled,
    )
}

@Composable
private fun ProjectRows(
    state: ProjectListState,
    projects: List<FirebaseProjectModel>,
    actions: ProjectListActions,
    padding: PaddingValues,
    selectedId: String?,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    item(key = "search", contentType = "search") { ProjectSearch(projects, actions.onOpen) }
    if (state.issues.isNotEmpty()) item(key = "issue") { IssueCard(state.issues, actions.failure.onReconnect) }
    stackGroup(projects, key = FirebaseProjectModel::projectId) { project, position ->
        ProjectRow(project, RowAction.Click(selectedId?.let { it == project.projectId }) { actions.onOpen(project.projectId) }, position)
    }
}

@Composable
private fun ProjectRow(project: FirebaseProjectModel, action: RowAction, position: RowPosition? = null) {
    val status = project.state.label
    val isStacked = isLargeText
    StackRow(
        action = action,
        position = position,
        leading = { StackIconTile(StackIcons.LocalFireDepartmentFilled, TileColors.orange, size = TILE) },
        trailing = if (status != null && !isStacked) ({ StatusLabelView(status) }) else null,
        supporting = {
            Column {
                Text(project.projectId)
                project.locationId?.let { Text(it) }
                if (status != null && isStacked) StatusLabelView(status)
            }
        },
    ) { Text(project.displayName) }
}

@Composable
private fun ProjectSearch(projects: List<FirebaseProjectModel>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_name_or_project_id), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(projects, text) { listOf(it.displayName, it.projectId) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = FirebaseProjectModel::projectId) { project ->
                    ProjectRow(
                        project,
                        RowAction.Click {
                            close()
                            onOpen(project.projectId)
                        },
                    )
                }
            }
        }
    }
}

internal val previewProjects = listOf(
    FirebaseProjectModel("mosaic-notes-91c0e", "Mosaic Notes", FirebaseProjectStatus.ACTIVE, "719305846211", "europe-west"),
    FirebaseProjectModel("old-trail-0001", "Old trail", FirebaseProjectStatus.DELETED),
    FirebaseProjectModel(
        "trailhead-prod-4f2a1",
        "Trailhead",
        FirebaseProjectStatus.ACTIVE,
        "483920175624",
        "us-central",
        "trailhead.example",
    ),
)

@Composable
private fun PreviewList(state: ProjectListState) =
    PreviewTheme { ProjectListScreen(state.copy(accountName = "Northwind Labs"), ProjectListActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun ProjectListPreview() = PreviewList(ProjectListState(load = LoadState(isSyncing = false), projects = previewProjects))

@StackScreenPreview
@Composable
private fun ProjectListIssuePreview() =
    PreviewList(ProjectListState(issues = listOf(AccountIssue.MISSING_CREDENTIALS), projects = previewProjects))

@StackScreenPreview
@Composable
private fun NoProjectsPreview() = PreviewList(ProjectListState(load = LoadState(isSyncing = false), projects = emptyList()))

@StackScreenPreview
@Composable
private fun LoadingProjectsPreview() = PreviewList(ProjectListState())

@StackScreenPreview
@Composable
private fun ProjectListFailurePreview() {
    val failure = FirebaseFailure.Other(UiText.of(Res.string.couldnt_reach_the_server_check_your), AnalyticsErrorCategory.NETWORK)
    PreviewList(ProjectListState(load = LoadState(isSyncing = false, failure)))
}
