package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTabs
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeFeedCategory
import one.zerosixteen.stackconnect.core.model.CodeFeedEvent
import one.zerosixteen.stackconnect.core.model.CodeFeedEventKind
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeInboxReason
import one.zerosixteen.stackconnect.core.model.CodeInboxSubjectKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_feed_inbox_footer_github
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.code_feed_activity_empty
import one.zerosixteen.stackconnect.core.resources.code_feed_activity_footer_github
import one.zerosixteen.stackconnect.core.resources.code_feed_activity_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_feed_activity_no_projects_gitlab
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_empty
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_unread
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_feed_mark_all_done
import one.zerosixteen.stackconnect.core.resources.code_feed_mark_done
import one.zerosixteen.stackconnect.core.resources.code_feed_mark_read
import one.zerosixteen.stackconnect.core.resources.code_feed_mute
import one.zerosixteen.stackconnect.core.resources.code_feed_notifications_unavailable_message
import one.zerosixteen.stackconnect.core.resources.code_feed_notifications_unavailable_title
import one.zerosixteen.stackconnect.core.resources.code_feed_read_all
import one.zerosixteen.stackconnect.core.resources.code_feed_tab_activity
import one.zerosixteen.stackconnect.core.resources.code_feed_title
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.update_token
import one.zerosixteen.stackconnect.feature.code.browsing.initials
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.day
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.history.dayTitle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

@Immutable
internal class FeedActions(
    val onBack: () -> Unit,
    val onShowTab: (FeedTab) -> Unit,
    val onFilterActivity: (ActivityFilter) -> Unit,
    val onFilterInbox: (InboxFilter) -> Unit,
    val onOpenEvent: (CodeFeedEvent) -> Unit,
    val onOpenItem: (CodeInboxItem) -> Unit,
    val onMarkRead: (CodeInboxItem) -> Unit,
    val onMarkAllRead: () -> Unit,
    val onMute: (CodeInboxItem) -> Unit,
    val onRefresh: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun FeedScreen(state: FeedState, actions: FeedActions, snackbar: StackSnackbarState) = StackScaffold(
    topBar = { scroll ->
        val readAll = stringResource(
            if (state.host ==
                CodeHostKind.GITLAB
            ) {
                Res.string.code_feed_mark_all_done
            } else {
                Res.string.code_feed_read_all
            },
        )
        val showsReadAll = state.tab == FeedTab.INBOX && state.hasReadState && !state.isInboxUnavailable
        StackLargeTopAppBar(
            stringResource(Res.string.code_feed_title),
            scroll,
            onBack = actions.onBack,
            actions = listOfNotNull(
                StackAction(
                    readAll,
                    StackIcons.DoneAll,
                    isEnabled = state.unread > 0,
                    onClick = actions.onMarkAllRead,
                ).takeIf { showsReadAll },
            ),
        )
    },
    kind = ScreenKind.TOP_LEVEL,
    snackbar = snackbar,
) { padding ->
    if (state.host == CodeHostKind.UNKNOWN) return@StackScaffold StackLoading(Modifier.padding(padding))
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        val pager = rememberPagerState(state.tabs.indexOf(state.tab).coerceAtLeast(0)) { state.tabs.size }
        LaunchedEffect(pager, state.tabs) {
            snapshotFlow { pager.targetPage }.collect { page ->
                state.tabs.getOrNull(page)?.let(actions.onShowTab)
            }
        }
        if (state.tabs.size > 1) StackTabs(state.tabs.map { it.title(state) }, pager)
        StackPullToRefresh(state.isRefreshing, actions.onRefresh, Modifier.weight(1f)) {
            // The rows swipe, so the pages do not.
            HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = false) { page ->
                when (state.tabs[page]) {
                    FeedTab.ACTIVITY -> Activity(state, actions, padding.withoutTop())
                    FeedTab.INBOX -> Inbox(state, actions, padding.withoutTop())
                }
            }
        }
    }
}

@Composable
private fun FeedTab.title(state: FeedState): String = when (this) {
    FeedTab.ACTIVITY -> stringResource(Res.string.code_feed_tab_activity)
    FeedTab.INBOX -> stringResource(state.host.inboxTitle).let { if (state.unread > 0) "$it · ${state.unread}" else it }
}

@Composable
private fun Activity(state: FeedState, actions: FeedActions, padding: PaddingValues) {
    val names = state.activityFilters.associateWith { stringResource(it.title(state.host)) }
    val days = remember(state.events) { state.events.byDay() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "filters") {
            StackFilterChips(state.activityFilters, state.activityFilter, names::getValue, actions.onFilterActivity)
        }
        state.activity.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRefresh) }
        }
        when {
            state.events.isNotEmpty() -> {
                for ((day, events) in days) {
                    stickyHeader(key = "day $day", contentType = "day") {
                        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                            StackSectionHeader(dayTitle(day))
                        }
                    }
                    stackGroup(events, key = CodeFeedEvent::id) { event, position ->
                        EventRow(event, state.host, state.openingId == event.id, position) { actions.onOpenEvent(event) }
                    }
                }
            }

            state.activity.isLoading -> {
                item(key = "loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.xl)) }
            }

            state.activity.problem == null -> {
                item(key = "empty") {
                    val text =
                        if (state.hasNoProjects) Res.string.code_feed_activity_no_projects_gitlab else Res.string.code_feed_activity_empty
                    StackEmptyState(stringResource(text), Modifier.fillParentMaxWidth())
                }
            }
        }
        val footer = if (state.host ==
            CodeHostKind.GITLAB
        ) {
            Res.string.code_feed_activity_footer_gitlab
        } else {
            Res.string.code_feed_activity_footer_github
        }
        if (!state.hasNoProjects) item(key = "footer") { StackSectionFooter(stringResource(footer)) }
    }
}

/** Newest first already: a day never comes back. */
private fun List<CodeFeedEvent>.byDay(): List<Pair<LocalDate, List<CodeFeedEvent>>> = groupBy { it.date.day() }.toList()

@Composable
private fun EventRow(event: CodeFeedEvent, host: CodeHostKind, isOpening: Boolean, position: RowPosition, onOpen: () -> Unit) = StackRow(
    action = RowAction.Click(onClick = onOpen),
    position = position,
    leading = {
        val (icon, tone) = event.kind.mark
        Box {
            StackAvatar(initials(event.actor))
            Mark(icon, tone, Modifier.align(Alignment.BottomEnd).offset(MARK_OUTSIDE, MARK_OUTSIDE))
        }
    },
    trailing = if (isOpening) ({ StackProgress(stringResource(Res.string.loading)) }) else null,
    supporting = {
        Column {
            event.excerpt?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            Text("${event.repositoryPath} · ${event.date.ago()}", style = MaterialTheme.typography.bodySmall)
        }
    },
) { Text(sentence(event, host)) }

@Composable
private fun Mark(icon: DrawableResource, tone: StatusTone, modifier: Modifier) {
    val colors = tone.colors
    Box(
        modifier.size(MARK).background(colors.container, CircleShape).border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) { StackIcon(icon, contentDescription = null, size = MARK_ICON, tint = colors.onContainer) }
}

private val MARK = 20.dp
private val MARK_ICON = 12.dp
private val MARK_OUTSIDE = 4.dp

@Composable
private fun Inbox(state: FeedState, actions: FeedActions, padding: PaddingValues) {
    if (state.isInboxUnavailable) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenMargin(), vertical = Spacing.l)) {
            StackMessageCard(
                stringResource(Res.string.code_feed_notifications_unavailable_message),
                title = stringResource(Res.string.code_feed_notifications_unavailable_title),
                tone = StatusTone.WARNING,
                actions = { StackButton(stringResource(Res.string.update_token), actions.onUpdateToken, emphasis = ButtonEmphasis.TEXT) },
            )
        }
        return
    }
    val names = state.inboxFilters.associateWith { stringResource(it.title(state.host)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "filters") { StackFilterChips(state.inboxFilters, state.inboxFilter, names::getValue, actions.onFilterInbox) }
        state.inbox.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRefresh) }
        }
        when {
            state.items.isNotEmpty() -> {
                stackGroup(state.items, key = CodeInboxItem::id) { item, position ->
                    InboxRow(item, state, position, actions)
                }
            }

            state.inbox.isLoading -> {
                item(key = "loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.xl)) }
            }

            state.inbox.problem == null -> {
                item(key = "empty") {
                    StackEmptyState(
                        stringResource(Res.string.code_feed_inbox_empty),
                        Modifier.fillParentMaxWidth(),
                        icon = StackIcons.CheckCircle,
                    )
                }
            }
        }
        val footer = when (state.host) {
            CodeHostKind.GITLAB -> Res.string.code_feed_inbox_footer_gitlab
            CodeHostKind.AZURE_DEV_OPS -> Res.string.code_feed_inbox_footer_azure
            else -> Res.string.android_feed_inbox_footer_github
        }
        item(key = "footer") { StackSectionFooter(stringResource(footer)) }
    }
}

/** Azure DevOps has no read state: its rows have no mark and nothing to swipe. */
@Composable
private fun InboxRow(item: CodeInboxItem, state: FeedState, position: RowPosition, actions: FeedActions) {
    val readLabel = stringResource(
        if (state.host ==
            CodeHostKind.GITLAB
        ) {
            Res.string.code_feed_mark_done
        } else {
            Res.string.code_feed_mark_read
        },
    )
    val muteLabel = stringResource(Res.string.code_feed_mute)
    val read = StackAction(readLabel, StackIcons.Check) { actions.onMarkRead(item) }.takeIf { item.canMarkRead && item.isUnread }
    val mute = StackAction(muteLabel, StackIcons.NotificationsOff) { actions.onMute(item) }
        .takeIf { CodeHostCapability.INBOX_MUTING in state.host.capabilities }
    val menu = listOfNotNull(read, mute)
    var isMenuOpen by remember { mutableStateOf(false) }
    StackSwipeRow(endAction = read) {
        Box {
            StackRow(
                action = RowAction.Click(onClick = { actions.onOpenItem(item) }),
                position = position,
                leading = { item.mark.let { (icon, tone) -> StackIcon(icon, contentDescription = null, tint = tone.colors.color) } },
                trailing = when {
                    state.openingId == item.id -> ({ StackProgress(stringResource(Res.string.loading)) })
                    item.isUnread && item.canMarkRead -> ({ UnreadDot() })
                    else -> null
                },
                overline = { Text(item.repositoryPath) },
                supporting = { Reason(item, state.host) },
                onLongClick = if (menu.isEmpty()) null else ({ isMenuOpen = true }),
                onLongClickLabel = if (menu.isEmpty()) null else stringResource(Res.string.android_more_options),
            ) { Text(item.title, fontWeight = if (item.isUnread && item.canMarkRead) FontWeight.SemiBold else null) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(menu))
            }
        }
    }
}

@Composable
private fun UnreadDot() = StackIcon(
    StackIcons.CircleFilled,
    stringResource(Res.string.code_feed_inbox_filter_unread),
    size = UNREAD,
    tint = MaterialTheme.colorScheme.primary,
)

private val UNREAD = 10.dp

@Composable
private fun Reason(item: CodeInboxItem, host: CodeHostKind) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val (label, tone) = item.reason.label(host)
    StackStatusLabel(stringResource(label), tone)
    item.updatedAt?.let { Text(it.ago()) }
}

private val previewEvents = listOf(
    CodeFeedEvent(
        "1",
        CodeFeedEventKind.PULL_REQUEST_MERGED,
        CodeFeedCategory.PULL_REQUESTS,
        "lukas-k",
        repositoryPath = "northwind-labs/trailhead-ios",
        subject = "#40",
        excerpt = "Map style picker",
        date = Clock.System.now(),
        target = CodeFeedTarget.PullRequest(40),
    ),
    CodeFeedEvent(
        "2",
        CodeFeedEventKind.STAR,
        CodeFeedCategory.STARS_AND_FORKS,
        "octo-hiker",
        repositoryPath = "northwind-labs/trailhead-ios",
        date = Clock.System.now(),
        target = CodeFeedTarget.Repository("northwind-labs/trailhead-ios"),
    ),
)
private val previewItems = listOf(CodeInboxReason.REVIEW_REQUESTED, CodeInboxReason.CI_FAILED, CodeInboxReason.MENTION).mapIndexed {
    index,
    reason,
    ->
    CodeInboxItem(
        "$index",
        "northwind-labs/trailhead-ios",
        "Bump version to 3.2.0",
        reason,
        subjectKind = CodeInboxSubjectKind.PULL_REQUEST,
        isUnread = index < 2,
        updatedAt = Clock.System.now(),
        target = CodeFeedTarget.PullRequest(42),
        canMarkRead = true,
    )
}
private val previewState = FeedState(
    CodeHostKind.GITHUB,
    activity = Part(previewEvents, isLoading = false),
    inbox = Part(previewItems, isLoading = false),
    inboxFilter = InboxFilter.ALL,
    unread = 2,
)
private val noActions = FeedActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun ActivityPreview() = PreviewTheme { FeedScreen(previewState, noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun InboxPreview() = PreviewTheme { FeedScreen(previewState.copy(tab = FeedTab.INBOX), noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun InboxUnavailablePreview() = PreviewTheme {
    FeedScreen(previewState.copy(tab = FeedTab.INBOX, isInboxUnavailable = true), noActions, rememberStackSnackbarState())
}
