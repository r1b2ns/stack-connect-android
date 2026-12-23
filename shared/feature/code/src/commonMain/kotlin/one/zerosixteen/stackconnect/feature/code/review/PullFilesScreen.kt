package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_pr_files_changed
import one.zerosixteen.stackconnect.core.resources.code_review_files_comments
import one.zerosixteen.stackconnect.core.resources.code_review_files_empty
import one.zerosixteen.stackconnect.core.resources.code_review_files_viewed_count
import one.zerosixteen.stackconnect.core.resources.code_review_mark_not_viewed
import one.zerosixteen.stackconnect.core.resources.code_review_mark_viewed
import one.zerosixteen.stackconnect.core.resources.code_review_pending_count
import one.zerosixteen.stackconnect.core.resources.code_review_review_button
import one.zerosixteen.stackconnect.core.resources.code_review_viewed
import one.zerosixteen.stackconnect.feature.code.common.PageEnd
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.diff.FileChangeItem
import one.zerosixteen.stackconnect.feature.code.diff.previewFiles
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.pulls.pullReference
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.nio.file.Files

@Immutable
internal class PullFilesActions(
    val onBack: () -> Unit,
    val onOpen: (CodeFileChange) -> Unit,
    val onSetViewed: (CodeFileChange, Boolean) -> Unit,
    val onReview: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onMore: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun PullFilesScreen(state: PullFilesState, actions: PullFilesActions, snackbar: StackSnackbarState, selectedPath: String? = null) =
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.code_pr_files_changed),
                subtitle = state.host.pullReference(state.number),
                onBack = actions.onBack,
                scrollBehavior = it,
            )
        },
        snackbar = snackbar,
        bottomBar = { if (state.isOpen && state.pendingCount > 0) PendingBar(state.pendingCount, actions.onReview) },
    ) { padding ->
        PartContent(state.files.asPart, actions.onRetry, actions.onUpdateToken, padding, { StackSkeletonRows(Modifier.padding(padding)) }) {
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) { Files(state, it, actions, selectedPath, padding) }
        }
    }

@Composable
internal fun PendingBar(count: Int, onReview: () -> Unit) = StackActionBar {
    Text(
        pluralStringResource(Res.plurals.code_review_pending_count, count, count),
        Modifier.weight(1f),
        style = MaterialTheme.typography.bodyMedium,
    )
    StackButton(stringResource(Res.string.code_review_review_button), onReview)
}

@Composable
private fun Files(
    state: PullFilesState,
    rows: List<PullFileRow>,
    actions: PullFilesActions,
    selectedPath: String?,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    state.files.problem?.let { problem ->
        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    if (rows.isEmpty()) {
        item(key = "empty") { StackEmptyState(stringResource(Res.string.code_review_files_empty), icon = StackIcons.Description) }
    } else {
        item(key = "viewed") {
            val total = maxOf(state.total ?: 0, rows.size)
            StackSectionHeader(stringResource(Res.string.code_review_files_viewed_count, state.viewedCount, total))
        }
    }
    stackGroup(rows, key = { it.file.path }) { row, position ->
        FileRow(
            row,
            { actions.onOpen(row.file) },
            { actions.onSetViewed(row.file, it) },
            position,
            selectedPath?.let { it == row.file.path },
        )
    }
    item(key = "end") { PageEnd(state.files, actions.onMore) }
}

@Composable
private fun FileRow(
    row: PullFileRow,
    onOpen: () -> Unit,
    onSetViewed: (Boolean) -> Unit,
    position: RowPosition,
    isSelected: Boolean?,
) {
    val label = stringResource(if (row.isViewed) Res.string.code_review_mark_not_viewed else Res.string.code_review_mark_viewed)
    val toggle = StackAction(label, if (row.isViewed) StackIcons.VisibilityOff else StackIcons.Visibility) { onSetViewed(!row.isViewed) }
    StackSwipeRow(startAction = toggle) {
        FileChangeItem(
            row.file,
            onOpen,
            position = position,
            isSelected = isSelected,
            facts = if (row.comments + row.pending == 0 && !row.isViewed) null else ({ Facts(row) }),
            menu = { StackOverflowMenu(listOf(listOf(toggle))) },
        )
    }
}

@Composable
private fun Facts(row: PullFileRow) = FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
    if (row.isViewed) StackStatusLabel(stringResource(Res.string.code_review_viewed), StatusTone.SUCCESS, icon = StackIcons.Check)
    if (row.comments > 0) {
        StackStatusLabel(
            pluralStringResource(Res.plurals.code_review_files_comments, row.comments, row.comments),
            StatusTone.NEUTRAL,
            icon = StackIcons.ChatFilled,
        )
    }
    if (row.pending > 0) {
        StackStatusLabel(
            pluralStringResource(Res.plurals.code_review_pending_count, row.pending, row.pending),
            StatusTone.WARNING,
            icon = StackIcons.ScheduleFilled,
        )
    }
}

private val previewState = PullFilesState(
    CodeHostKind.GITHUB,
    48,
    Paged(
        previewFiles.mapIndexed { index, file -> PullFileRow(file, comments = index, pending = index % 2, isViewed = index == 2) },
        isLoading = false,
    ),
    pendingCount = 2,
    isOpen = true,
)
private val noActions = PullFilesActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun PullFilesPreview() = PreviewTheme { PullFilesScreen(previewState, noActions, rememberStackSnackbarState()) }
