package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_no_run
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_pr_empty_closed
import one.zerosixteen.stackconnect.core.resources.code_pr_empty_mine
import one.zerosixteen.stackconnect.core.resources.code_pr_empty_to_review
import one.zerosixteen.stackconnect.core.resources.code_pr_filter_all
import one.zerosixteen.stackconnect.core.resources.code_pr_filter_closed
import one.zerosixteen.stackconnect.core.resources.code_pr_filter_mine
import one.zerosixteen.stackconnect.core.resources.code_pr_filter_to_review
import one.zerosixteen.stackconnect.core.resources.code_pr_footer_to_review
import one.zerosixteen.stackconnect.core.resources.nothing_open
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.pullRequestsTitle
import one.zerosixteen.stackconnect.feature.code.history.CommitState
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class PullListActions(
    val onBack: () -> Unit,
    val onOpen: (CodePullRequest) -> Unit,
    val onFilter: (PullFilter) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun PullListScreen(state: PullListState, actions: PullListActions, snackbar: StackSnackbarState, selected: Int? = null) =
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                stringResource(state.host.pullRequestsTitle),
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        PartContent(
            state.open,
            actions.onRetry,
            actions.onUpdateToken,
            padding,
            loading = { StackSkeletonRows(Modifier.padding(padding)) },
        ) {
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) { Pulls(state, actions, selected, padding) }
        }
    }

@Composable
private fun Pulls(state: PullListState, actions: PullListActions, selected: Int?, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        state.open.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
        }
        if (state.filters.size > 1) {
            item(key = "filters") {
                val titles = state.filters.associateWith { it.title(state.toReviewCount) }
                StackFilterChips(state.filters, state.filter, { titles[it].orEmpty() }, actions.onFilter)
            }
        }
        val rows = state.rows
        if (rows.isEmpty()) {
            item(
                key = "empty ${state.filter}",
            ) { StackEmptyState(stringResource(state.filter.emptyText), icon = StackIcons.GitPullRequest) }
        }
        val showsStatus = rows.any { it.isStatusKnown }
        stackGroup(rows, key = { it.pull.number }) { row, position ->
            PullItem(row, state.host, showsStatus, { actions.onOpen(row.pull) }, position, selected?.let { it == row.pull.number })
        }
        if (state.filter == PullFilter.TO_REVIEW && rows.isNotEmpty()) {
            item(key = "footer") { StackSectionFooter(stringResource(Res.string.code_pr_footer_to_review)) }
        }
    }

@Composable
private fun PullFilter.title(toReview: Int): String = when (this) {
    PullFilter.ALL -> stringResource(Res.string.code_pr_filter_all)
    PullFilter.TO_REVIEW -> stringResource(Res.string.code_pr_filter_to_review) + " · $toReview"
    PullFilter.MINE -> stringResource(Res.string.code_pr_filter_mine)
    PullFilter.CLOSED -> stringResource(Res.string.code_pr_filter_closed)
}

private val PullFilter.emptyText: StringResource
    get() = when (this) {
        PullFilter.ALL -> Res.string.nothing_open
        PullFilter.TO_REVIEW -> Res.string.code_pr_empty_to_review
        PullFilter.MINE -> Res.string.code_pr_empty_mine
        PullFilter.CLOSED -> Res.string.code_pr_empty_closed
    }

/** @param showsStatus some row has the state of its last commit: the others keep the place. */
@Composable
private fun PullItem(
    row: PullRow,
    host: CodeHostKind,
    showsStatus: Boolean,
    onOpen: () -> Unit,
    position: RowPosition,
    isSelected: Boolean?,
) {
    val pull = row.pull
    val badges = row.badges()
    StackRow(
        action = RowAction.Click(isSelected, onOpen),
        position = position,
        leading = if (showsStatus) ({ CommitState(row) }) else null,
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    listOfNotNull(
                        host.pullReference(pull.number),
                        pull.author,
                        (pull.closedAt ?: pull.createdAt)?.ago(),
                    ).joinToString(" · "),
                )
                if (badges.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) { badges.forEach { it() } }
            }
        },
    ) { Text(pull.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

private fun PullRow.badges(): List<@Composable () -> Unit> = buildList {
    when (pull.closure) {
        CodePullRequestClosure.MERGED -> {
            add { PullStateLabel(CodePullRequestState.MERGED) }
        }

        CodePullRequestClosure.CLOSED -> {
            add { PullStateLabel(CodePullRequestState.CLOSED) }
        }

        null -> {
            val state = review?.review() ?: PullReview.YOURS.takeIf { awaitsViewer }
            if (state != null) add { PullReviewLabel(state, review?.approvals ?: 0) }
            if (pull.isDraft) add { PullStateLabel(CodePullRequestState.DRAFT) }
        }
    }
}

@Composable
private fun CommitState(row: PullRow) {
    val status = row.status
    when {
        status != null -> StackRunIcon(status.runState, status.text.asString())
        row.isStatusKnown -> StackRunIcon(RunState.NOT_RUN, stringResource(Res.string.android_code_no_run))
        else -> Spacer(Modifier.size(Sizes.icon))
    }
}

internal val previewPulls = listOf(
    CodePullRequest(48, "Keep the camera where it was after a rotation", "avery-j", Clock.System.now(), headSha = "a"),
    CodePullRequest(47, "Evict cached map tiles by region and age, not by insertion order", "mateus-r", Clock.System.now(), isDraft = true),
)
private val noActions = PullListActions({}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun PullListPreview() = PreviewTheme {
    val rows = listOf(
        PullRow(
            previewPulls[0],
            CodeReviewSummary(48, 0, awaitsViewer = true),
            awaitsViewer = true,
            isStatusKnown = true,
            status = CodePipelineStatus.FAILED,
        ),
        PullRow(previewPulls[1], CodeReviewSummary(47, 2)),
    )
    PullListScreen(
        PullListState(
            CodeHostKind.GITHUB,
            Part(rows, isLoading = false),
            emptyList(),
            CodeHostUser("avery-j"),
            true,
            webUrl = "https://example.com",
        ),
        noActions,
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoPullsPreview() = PreviewTheme {
    PullListScreen(PullListState(CodeHostKind.GITLAB, Part(emptyList(), isLoading = false)), noActions, rememberStackSnackbarState())
}
