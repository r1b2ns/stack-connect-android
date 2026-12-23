package one.zerosixteen.stackconnect.feature.now.homescreen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.now_target_picker_empty_title
import one.zerosixteen.stackconnect.core.resources.open_your_firebase_projects_once_so_they
import one.zerosixteen.stackconnect.core.resources.search_projects
import one.zerosixteen.stackconnect.core.resources.widget_choose_the_firebase_project_the_widget
import one.zerosixteen.stackconnect.core.resources.widget_connect_a_firebase_account_in
import one.zerosixteen.stackconnect.core.resources.widget_firebase_project
import org.jetbrains.compose.resources.stringResource

/** @param projects `null` until they are read */
@Immutable
internal data class ProjectPickerState(
    val projects: List<FirebaseProjectNumbers>? = null,
    val hasFirebaseAccount: Boolean = true,
    val chosen: NowWidgetTarget.FirebaseProject? = null,
)

/** The settings of a Firebase widget of the home screen: the project it follows. */
@Composable
internal fun ProjectPicker(state: ProjectPickerState, onPick: (ChosenProject) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val query = rememberTextFieldState()
    StackScaffold(
        topBar = {
            StackTopAppBar(stringResource(Res.string.widget_firebase_project), onBack = onClose, scrollBehavior = it, isClose = true)
        },
        modifier = modifier,
    ) { padding ->
        when {
            state.projects == null -> StackLoading(Modifier.padding(padding))
            state.projects.isEmpty() -> NoProjects(state.hasFirebaseAccount, Modifier.padding(padding))
            else -> Projects(state.projects, state.chosen, query, onPick, padding)
        }
    }
}

@Composable
private fun NoProjects(hasAccount: Boolean, modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.now_target_picker_empty_title),
    modifier,
    message = stringResource(
        if (hasAccount) Res.string.open_your_firebase_projects_once_so_they else Res.string.widget_connect_a_firebase_account_in,
    ),
    icon = StackIcons.Folder,
)

@Composable
private fun Projects(
    projects: List<FirebaseProjectNumbers>,
    chosen: NowWidgetTarget.FirebaseProject?,
    query: TextFieldState,
    onPick: (ChosenProject) -> Unit,
    padding: PaddingValues,
) {
    val text = query.text.trim().toString()
    val found = StackSearch.filter(projects, text) { listOf(it.name, it.projectId, it.accountName) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "about") {
            Column(
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Text(
                    stringResource(Res.string.widget_choose_the_firebase_project_the_widget),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StackTextField(
                    query,
                    stringResource(Res.string.search_projects),
                    leading = { StackIcon(StackIcons.Search, contentDescription = null) },
                )
            }
        }
        if (found.isEmpty()) item(key = "nothing") { StackNoResults(text, Modifier.padding(horizontal = screenMargin())) }
        stackGroup(found, key = { "${it.accountId}/${it.projectId}" }) { project, position ->
            StackListRow(
                project.name,
                subtitle = project.accountName,
                leading = { StackProviderTile(ProviderType.FIREBASE) },
                onClick = { onPick(ChosenProject(project.accountId, project.projectId, project.name)) },
                isSelected = chosen?.let { it.accountId == project.accountId && it.projectId == project.projectId },
                position = position,
            )
        }
    }
}

@StackScreenPreview
@Composable
private fun ProjectPickerPreview() = PreviewTheme {
    val projects = listOf("Pulse Timer", "Trailhead").map { FirebaseProjectNumbers("1", it, it, "Northwind Labs") }
    ProjectPicker(ProjectPickerState(projects, chosen = NowWidgetTarget.FirebaseProject("1", "Trailhead")), {}, {})
}
