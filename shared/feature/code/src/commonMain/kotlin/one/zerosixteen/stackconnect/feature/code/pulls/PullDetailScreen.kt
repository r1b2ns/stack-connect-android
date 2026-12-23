package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackComposer
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTabs
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdown
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewer
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_check_status
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_merge_button
import one.zerosixteen.stackconnect.core.resources.code_merge_button_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks
import one.zerosixteen.stackconnect.core.resources.code_pr_branches_accessibility
import one.zerosixteen.stackconnect.core.resources.code_pr_checks_failed
import one.zerosixteen.stackconnect.core.resources.code_pr_checks_passed
import one.zerosixteen.stackconnect.core.resources.code_pr_checks_running
import one.zerosixteen.stackconnect.core.resources.code_pr_conversation_empty
import one.zerosixteen.stackconnect.core.resources.code_pr_description
import one.zerosixteen.stackconnect.core.resources.code_pr_description_empty
import one.zerosixteen.stackconnect.core.resources.code_pr_files_changed
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewer_required
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewer_team
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewer_you
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewers
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewers_none
import one.zerosixteen.stackconnect.core.resources.code_pr_tab_conversation
import one.zerosixteen.stackconnect.core.resources.code_pr_tab_overview
import one.zerosixteen.stackconnect.core.resources.code_review_general_placeholder
import one.zerosixteen.stackconnect.core.resources.code_review_general_placeholder_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_pending_count
import one.zerosixteen.stackconnect.core.resources.code_review_review_button
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.today_pr_comments_new_since_last_visit
import one.zerosixteen.stackconnect.feature.code.browsing.initials
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.merge.text
import one.zerosixteen.stackconnect.feature.code.review.ReplyButton
import one.zerosixteen.stackconnect.feature.code.review.isOpen
import one.zerosixteen.stackconnect.feature.code.review.position
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
internal class PullDetailActions(
    /** `null` in a pane beside the list. */
    val onBack: (() -> Unit)?,
    val onTab: (PullTab) -> Unit,
    val onConversationShown: () -> Unit,
    val onOpenFiles: () -> Unit,
    val onOpenChecks: (CommitChecks) -> Unit,
    val onOpenLine: (CodeReviewLinePosition) -> Unit,
    val onReply: (CodeReviewThread) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onSend: () -> Unit,
    val onReview: () -> Unit,
    val onMerge: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onRetryConversation: () -> Unit,
    val onUpdateToken: () -> Unit,
)

enum class PullTab(val key: String) { OVERVIEW("overview"), CONVERSATION("conversation") }

/** @param focusedComment opens the conversation at this comment. */
@Composable
internal fun PullDetailScreen(
    state: PullDetailState,
    comment: TextFieldState,
    isSending: Boolean,
    actions: PullDetailActions,
    snackbar: StackSnackbarState,
    focusedComment: String? = null,
) {
    // Both sides at once when there is room; beside the list only on the widest windows.
    val showsBoth = currentWidthClass() >= if (actions.onBack == null) WidthClass.EXTRA_LARGE else WidthClass.EXPANDED
    var isTyping by remember { mutableStateOf(false) }
    val pager = rememberPagerState(if (focusedComment == null) 0 else 1) { PullTab.entries.size }
    val reference = state.host.pullReference(state.number)
    StackScaffold(
        fillsWidth = showsBoth,
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                reference,
                subtitle = state.title,
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
        // The keyboard and the two buttons do not fit together on a phone.
        bottomBar = { if (state.isOpen && !isTyping) PullButtons(state, actions) },
    ) { padding ->
        if (state.title == null) {
            PartContent(state.detail, actions.onRetry, actions.onUpdateToken, padding) { }
            return@StackScaffold
        }
        val conversation = @Composable { inner: PaddingValues, modifier: Modifier ->
            Conversation(state, comment, isSending, actions, focusedComment, { isTyping = it }, inner, modifier)
        }
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            if (showsBoth) {
                Row(Modifier.fillMaxSize()) {
                    Overview(state, actions, padding, Modifier.weight(1f))
                    conversation(padding, Modifier.weight(1f))
                }
                LaunchedEffect(state.conversation.value == null) { actions.onConversationShown() }
            } else {
                LaunchedEffect(pager.currentPage, state.conversation.value == null) {
                    if (pager.currentPage == PullTab.CONVERSATION.ordinal) actions.onConversationShown()
                }
                TrackTabs(pager, actions.onTab)
                Column(Modifier.padding(top = padding.calculateTopPadding())) {
                    StackTabs(PullTab.entries.map { it.title(state) }, pager)
                    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                        if (page ==
                            PullTab.OVERVIEW.ordinal
                        ) {
                            Overview(state, actions, padding.withoutTop())
                        } else {
                            conversation(padding.withoutTop(), Modifier)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackTabs(pager: PagerState, onTab: (PullTab) -> Unit) = LaunchedEffect(pager) {
    snapshotFlow { pager.settledPage }.drop(1).collect { onTab(PullTab.entries[it]) }
}

@Composable
private fun PullTab.title(state: PullDetailState): String = when (this) {
    PullTab.OVERVIEW -> stringResource(Res.string.code_pr_tab_overview)

    PullTab.CONVERSATION -> stringResource(Res.string.code_pr_tab_conversation) +
        state.conversation.value
            ?.let { " · ${it.size}" }
            .orEmpty()
}

@Composable
private fun PullButtons(state: PullDetailState, actions: PullDetailActions) = StackActionBar {
    val review = stringResource(Res.string.code_review_review_button)
    val count = state.pendingCount
    val pending = pluralStringResource(Res.plurals.code_review_pending_count, count, count)
    StackButton(
        if (count == 0) review else "$review · $count",
        actions.onReview,
        Modifier.weight(1f).semantics { if (count > 0) contentDescription = "$review, $pending" },
    )
    if (state.merge != null) return@StackActionBar
    StackButton(
        stringResource(if (state.host == CodeHostKind.AZURE_DEV_OPS) Res.string.code_merge_button_azure else Res.string.code_merge_button),
        actions.onMerge,
        Modifier.weight(1f),
        emphasis = ButtonEmphasis.OUTLINED,
        icon = StackIcons.Merge,
    )
}

@Composable
private fun Overview(state: PullDetailState, actions: PullDetailActions, padding: PaddingValues, modifier: Modifier = Modifier) =
    LazyColumn(modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "header") { PullHeader(state) }
        val detail = state.detail.value
        state.detail.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
        }
        if (detail == null) {
            if (state.detail.isLoading) item(key = "loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.xl)) }
            return@LazyColumn
        }
        state.merge?.let { merge ->
            item(key = "merge") {
                StackMessageCard(
                    merge.text(state.host).asString(),
                    Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.m),
                    tone = StatusTone.INFO,
                    icon = StackIcons.ScheduleFilled,
                )
            }
        }
        item(key = "files") { FilesRow(detail, state.host, actions.onOpenFiles) }
        state.checks?.let { checks -> item(key = "checks") { ChecksRow(checks) { actions.onOpenChecks(checks) } } }
        state.reviewers?.let { reviewers(it, state.host) }
        item(key = "description title") { StackSectionHeader(stringResource(Res.string.code_pr_description)) }
        item(key = "description") {
            val inner = Modifier.padding(horizontal = screenMargin())
            if (detail.body.isBlank()) {
                StackPlaceholderRow(stringResource(Res.string.code_pr_description_empty), inner)
            } else {
                SelectionContainer(inner) { StackMarkdown(detail.body) }
            }
        }
    }

@Composable
private fun PullHeader(state: PullDetailState) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    val detail = state.detail.value
    Text(state.title.orEmpty(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        state.state?.let { PullStateLabel(it) }
        val author = detail?.authorDisplayName ?: detail?.author ?: state.row?.author
        Text(
            listOfNotNull(author, (detail?.createdAt ?: state.row?.createdAt)?.ago()).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val source = detail?.sourceBranch ?: state.row?.sourceBranch
    val goal = detail?.targetBranch ?: state.row?.targetBranch
    if (source != null && goal != null) {
        val label = stringResource(Res.string.code_pr_branches_accessibility, source, goal)
        FlowRow(
            Modifier.clearAndSetSemantics { contentDescription = label },
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            StackTag(source, isMonospaced = true)
            StackIcon(StackIcons.ArrowForward, contentDescription = null, size = Sizes.icon)
            StackTag(goal, isMonospaced = true)
        }
    }
}

@Composable
private fun FilesRow(detail: CodePullRequestDetail, host: CodeHostKind, onOpen: () -> Unit) {
    // GitLab stops counting at a thousand.
    val count = detail.changedFilesCount?.let { if (host == CodeHostKind.GITLAB && it >= MANY_FILES) "$MANY_FILES+" else it.toString() }
    StackListRow(
        listOfNotNull(stringResource(Res.string.code_pr_files_changed), count).joinToString(" · "),
        leading = { StackIcon(StackIcons.Description, contentDescription = null) },
        trailing = {
            val additions = detail.additions
            val deletions = detail.deletions
            if (additions != null && deletions != null) StackLineCounts(additions, deletions)
        },
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
}

private const val MANY_FILES = 1_000

@Composable
private fun ChecksRow(checks: CommitChecks, onOpen: () -> Unit) {
    val total = checks.runs.size
    val failed = checks.runs.count { it.pipelineStatus == CodePipelineStatus.FAILED }
    val live = checks.runs.count { it.pipelineStatus == CodePipelineStatus.RUNNING || it.pipelineStatus == CodePipelineStatus.QUEUED }
    StackListRow(
        when {
            failed > 0 -> stringResource(Res.string.code_pr_checks_failed, failed, total)

            live > 0 -> stringResource(Res.string.code_pr_checks_running, live, total)

            checks.status == CodePipelineStatus.SUCCEEDED -> stringResource(Res.string.code_pr_checks_passed)

            else -> stringResource(
                Res.string.android_check_status,
                stringResource(Res.string.code_merge_ready_checks),
                checks.status.text.asString(),
            )
        },
        Modifier.padding(top = Spacing.s),
        subtitle = if (total == 0) null else checks.summary(),
        leading = { StackRunIcon(checks.status.runState, label = null) },
        trailing = if (total == 0) ({ StackIcon(StackIcons.OpenInNew, contentDescription = null) }) else null,
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
}

private fun LazyListScope.reviewers(reviewers: List<CodeReviewer>, host: CodeHostKind) {
    item(key = "reviewers title") { StackSectionHeader(stringResource(Res.string.code_pr_reviewers)) }
    if (reviewers.isEmpty()) {
        item(key = "no reviewers") {
            StackPlaceholderRow(stringResource(Res.string.code_pr_reviewers_none), Modifier.padding(horizontal = screenMargin()))
        }
    }
    stackGroup(reviewers, key = { "reviewer ${it.id}" }) { reviewer, position ->
        val name = reviewer.displayName ?: reviewer.login ?: reviewer.id
        val facts = listOfNotNull(
            stringResource(Res.string.code_pr_reviewer_required).takeIf { reviewer.isRequired },
            stringResource(Res.string.code_pr_reviewer_team).takeIf { reviewer.isTeam },
        )
        StackPersonRow(
            if (reviewer.isViewer) stringResource(Res.string.code_pr_reviewer_you) else name,
            if (reviewer.isTeam) "" else initials(name),
            subtitle = facts.joinToString(" · ").ifEmpty { null },
            badge = { VerdictLabel(reviewer.verdict, host) },
            position = position,
        )
    }
}

@Composable
private fun Conversation(
    state: PullDetailState,
    comment: TextFieldState,
    isSending: Boolean,
    actions: PullDetailActions,
    focusedComment: String?,
    onTyping: (Boolean) -> Unit,
    padding: PaddingValues,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    val items = state.conversation.value
    var isFocused by rememberSaveable { mutableStateOf(focusedComment == null) }
    LaunchedEffect(items == null) {
        val index = items?.indexOfFirst { it.comment.id == focusedComment } ?: return@LaunchedEffect
        if (!isFocused && index >= 0) list.scrollToItem(index)
        isFocused = true
    }
    LazyColumn(
        modifier.fillMaxSize().imePadding(),
        list,
        contentPadding = padding.withExtra(top = Spacing.m, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        items(items.orEmpty(), key = { it.key }) { item ->
            Column(Modifier.padding(horizontal = screenMargin()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (item.startsNew) NewSince()
                CommentCard(
                    item.comment,
                    state.host,
                    isReply = item.isReply,
                    location = item.thread.position,
                    onOpenLocation = item.thread.position?.let { { actions.onOpenLine(it) } },
                    badges = if (item.isReply) null else ({ ThreadBadges(item.thread) }),
                    actions = if (item.thread.canReply && item.isLast) ({ ReplyButton { actions.onReply(item.thread) } }) else null,
                )
            }
        }
        state.conversation.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetryConversation) }
        }
        if (items == null && state.conversation.isLoading && state.detail.problem == null) {
            item(key = "loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.xl)) }
        }
        if (items?.isEmpty() == true) {
            item(key = "empty") { StackEmptyState(stringResource(Res.string.code_pr_conversation_empty), icon = StackIcons.ForumFilled) }
        }
        if (state.detail.value != null) {
            item(key = "composer") {
                StackComposer(
                    comment,
                    stringResource(
                        state.host.pullWord(Res.string.code_review_general_placeholder, Res.string.code_review_general_placeholder_gitlab),
                    ),
                    stringResource(Res.string.send),
                    actions.onSend,
                    Modifier.padding(horizontal = screenMargin() - Spacing.l).onFocusChanged { onTyping(it.hasFocus) },
                    isSending = isSending,
                )
            }
        }
    }
}

@Composable
private fun NewSince() = Row(
    Modifier.fillMaxWidth().padding(vertical = Spacing.s).semantics(mergeDescendants = true) { heading() },
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
    Text(
        stringResource(Res.string.today_pr_comments_new_since_last_visit),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
}

internal val previewDetail = CodePullRequestDetail(
    48,
    "Keep the camera where it was after a rotation",
    "## Why\n\nThe map went back to the start.\n\n- [x] Unit tests\n- [ ] Tablet",
    "avery-j",
    state = CodePullRequestState.OPEN,
    sourceBranch = "fix/camera",
    targetBranch = "main",
    createdAt = Clock.System.now(),
    webUrl = "https://example.com",
    mergeability = CodeMergeability(listOf(CodeMergeBlock.ApprovalsMissing(1), CodeMergeBlock.ChecksPending)),
    allowedMergeMethods = listOf(CodeMergeMethod.MERGE, CodeMergeMethod.SQUASH, CodeMergeMethod.REBASE),
    defaultMergeMethod = CodeMergeMethod.SQUASH,
    changedFilesCount = 4,
    additions = 38,
    deletions = 11,
    viewerCanBypassRules = true,
)
internal val previewThreads = listOf(
    CodeReviewThread(
        "1",
        CodeReviewThreadKind.LINE,
        CodeReviewLinePosition("Trailhead/Map/MapScreen.swift", newLine = 12, side = CodeReviewLineSide.NEW),
        listOf(
            CodeReviewComment("1", "mateus-r", "Could this be a `let`?", Clock.System.now()),
            CodeReviewComment("2", "avery-j", "Done.", Clock.System.now(), isViewer = true),
        ),
        isOutdated = true,
        canReply = true,
    ),
    CodeReviewThread(
        "2",
        CodeReviewThreadKind.REVIEW,
        comments = listOf(CodeReviewComment("3", "mateus-r", "", Clock.System.now(), CodeReviewVerdict.APPROVED)),
    ),
)
private val previewState = PullDetailState(
    CodeHostKind.GITHUB,
    48,
    detail = Part(previewDetail, isLoading = false),
    reviewers = listOf(
        CodeReviewer("1", "avery-j", verdict = CodeReviewVerdict.PENDING, isViewer = true),
        CodeReviewer("2", "mobile", verdict = CodeReviewVerdict.CHANGES_REQUESTED, isTeam = true, isRequired = true),
    ),
    checks = CommitChecks(CodePipelineStatus.FAILED),
    conversation = Part(previewThreads.toConversation(Instant.DISTANT_PAST), isLoading = false),
    pendingCount = 2,
)
private val noActions = PullDetailActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun PullOverviewPreview() = PreviewTheme {
    PullDetailScreen(previewState, TextFieldState(), false, noActions, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun PullConversationPreview() = PreviewTheme {
    PullDetailScreen(previewState, TextFieldState("Looks good"), false, noActions, rememberStackSnackbarState(), focusedComment = "1")
}
