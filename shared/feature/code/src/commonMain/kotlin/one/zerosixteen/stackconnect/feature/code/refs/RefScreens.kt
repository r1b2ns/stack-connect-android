package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_branches_empty
import one.zerosixteen.stackconnect.core.resources.code_branches_filter_active
import one.zerosixteen.stackconnect.core.resources.code_branches_filter_all
import one.zerosixteen.stackconnect.core.resources.code_branches_filter_yours
import one.zerosixteen.stackconnect.core.resources.code_branches_search
import one.zerosixteen.stackconnect.core.resources.code_menu_branches
import one.zerosixteen.stackconnect.core.resources.code_menu_tags
import one.zerosixteen.stackconnect.core.resources.code_new_release_title
import one.zerosixteen.stackconnect.core.resources.code_new_tag_title
import one.zerosixteen.stackconnect.core.resources.code_tags_empty
import one.zerosixteen.stackconnect.core.resources.code_tags_search
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.home.shown
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class RefsActions(
    val onBack: () -> Unit,
    val onSelect: (RefRow) -> Unit,
    val onOpenCommits: (RefRow) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
    val onOpenRelease: (RefRow) -> Unit = {},
)

@Composable
internal fun BranchesScreen(state: RefsState, actions: RefsActions, onFilter: (BranchFilter) -> Unit, snackbar: StackSnackbarState) =
    RefsScreen(
        stringResource(Res.string.code_menu_branches),
        stringResource(Res.string.code_branches_search),
        stringResource(Res.string.code_branches_empty),
        StackIcons.GitBranch,
        state,
        actions,
        snackbar,
    ) {
        if (state.filter != null) {
            val names = BranchFilter.entries.associateWith { stringResource(it.title) }
            StackSegmentedChoice(
                BranchFilter.entries,
                state.filter,
                names::getValue,
                onFilter,
                Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.m),
            )
        }
    }

private val BranchFilter.title: StringResource
    get() = when (this) {
        BranchFilter.YOURS -> Res.string.code_branches_filter_yours
        BranchFilter.ACTIVE -> Res.string.code_branches_filter_active
        BranchFilter.ALL -> Res.string.code_branches_filter_all
    }

@Composable
internal fun TagsScreen(
    state: RefsState,
    actions: RefsActions,
    onNewTag: () -> Unit,
    /** `null` on a host without releases. */
    onNewRelease: (() -> Unit)?,
    snackbar: StackSnackbarState,
) = RefsScreen(
    stringResource(Res.string.code_menu_tags),
    stringResource(Res.string.code_tags_search),
    stringResource(Res.string.code_tags_empty),
    StackIcons.Sell,
    state,
    actions,
    snackbar,
    floatingActionButton = { if (state.all.value != null) NewTagButton(onNewTag, onNewRelease) },
)

@Composable
private fun NewTagButton(onNewTag: () -> Unit, onNewRelease: (() -> Unit)?) = Box {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val newTag = stringResource(Res.string.code_new_tag_title)
    val label = if (onNewRelease == null) newTag else stringResource(Res.string.create)
    StackFab(label, StackIcons.Add, { if (onNewRelease == null) onNewTag() else isOpen = true })
    if (onNewRelease != null) {
        val newRelease = stringResource(Res.string.code_new_release_title)
        StackMenu(
            isOpen,
            onDismiss = { isOpen = false },
            listOf(
                listOf(
                    StackAction(newTag, StackIcons.Sell, onClick = onNewTag),
                    StackAction(newRelease, StackIcons.Package2, onClick = onNewRelease),
                ),
            ),
        )
    }
}

@Composable
private fun RefsScreen(
    title: String,
    searchHint: String,
    emptyText: String,
    emptyIcon: DrawableResource,
    state: RefsState,
    actions: RefsActions,
    snackbar: StackSnackbarState,
    floatingActionButton: @Composable () -> Unit = {},
    filter: @Composable () -> Unit = {},
) = StackScaffold(
    topBar = { StackTopAppBar(title, onBack = actions.onBack, scrollBehavior = it) },
    snackbar = snackbar,
    floatingActionButton = floatingActionButton,
) { padding ->
    PartContent(state.all, actions.onRetry, actions.onUpdateToken, padding) { all ->
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = BELOW_THE_BUTTON)) {
                if (all.isNotEmpty()) item(key = "search") { RefSearch(all, searchHint, state.selected, actions.onSelect) }
                state.all.problem?.let { problem ->
                    item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin())) }
                }
                item(key = "filter") { filter() }
                if (state.shown.isEmpty()) {
                    item(
                        key = "empty",
                    ) { StackEmptyState(emptyText, Modifier.fillParentMaxWidth(), icon = emptyIcon) }
                }
                stackGroup(state.shown, key = RefRow::name) { row, position ->
                    RefItem(
                        row,
                        row.reference == state.selected,
                        { actions.onSelect(row) },
                        position = position,
                        onOpenRelease = if (row.hasRelease) ({ actions.onOpenRelease(row) }) else null,
                    ) { actions.onOpenCommits(row) }
                }
            }
        }
    }
}

/** The last row can be scrolled clear of the floating button. */
internal val BELOW_THE_BUTTON = 88.dp

private val noActions = RefsActions({}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun BranchesPreview() = PreviewTheme {
    val state = RefsState(
        CodeHostKind.GITHUB,
        Part(previewBranches, isLoading = false),
        previewBranches,
        BranchFilter.YOURS,
        previewBranches.first().reference,
    )
    BranchesScreen(state, noActions, {}, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun TagsPreview() = PreviewTheme {
    val tags = listOf("v2.6.0", "v2.5.1").map {
        RefRow(CodeRef(it, CodeRefKind.TAG), "8db10b9c2f", "Faster cold start", Clock.System.now(), hasRelease = true)
    }
    TagsScreen(RefsState(CodeHostKind.GITHUB, Part(tags, isLoading = false), tags), noActions, {}, {}, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun NoTagsPreview() = PreviewTheme {
    TagsScreen(
        RefsState(CodeHostKind.AZURE_DEV_OPS, Part(emptyList(), isLoading = false)),
        noActions,
        {},
        null,
        rememberStackSnackbarState(),
    )
}
