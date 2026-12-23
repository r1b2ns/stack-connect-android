package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeFeedCategory
import one.zerosixteen.stackconnect.core.model.CodeFeedEvent
import one.zerosixteen.stackconnect.core.model.CodeFeedEventKind
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeInboxFilter
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeInboxReason
import one.zerosixteen.stackconnect.core.model.CodeInboxSubjectKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_feed_open_failed
import one.zerosixteen.stackconnect.core.resources.code_feed_toast_all_read
import one.zerosixteen.stackconnect.core.resources.code_feed_toast_marked_read
import one.zerosixteen.stackconnect.core.resources.code_feed_toast_muted
import one.zerosixteen.stackconnect.core.resources.code_feed_write_failed
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeViewModel
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.refs.with
import org.jetbrains.compose.resources.StringResource

enum class FeedTab { ACTIVITY, INBOX }

/** The chips over the activity. */
enum class ActivityFilter { ALL, PULL_REQUESTS, RELEASES, STARS_AND_FORKS }

/** The chips over the inbox. The last ones are those of Azure DevOps, which only gathers what waits. */
enum class InboxFilter { UNREAD, PARTICIPATING, ALL, REVIEW, MINE, WORK_ITEMS, BUILDS }

@Immutable
data class FeedState(
    val host: CodeHostKind,
    val tab: FeedTab = FeedTab.ACTIVITY,
    val activity: Part<List<CodeFeedEvent>> = Part(),
    val activityFilter: ActivityFilter = ActivityFilter.ALL,
    /** GitLab reads the activity of pinned and starred projects only. */
    val hasNoProjects: Boolean = false,
    val inbox: Part<List<CodeInboxItem>> = Part(),
    val inboxFilter: InboxFilter = InboxFilter.UNREAD,
    val unread: Int = 0,
    /** GitHub gives its notifications only to some tokens. */
    val isInboxUnavailable: Boolean = false,
    /** What was tapped, until its screen is known. */
    val openingId: String? = null,
    val isRefreshing: Boolean = false,
) {
    val tabs: List<FeedTab> get() = if (CodeHostCapability.ACTIVITY_FEED in host.capabilities) FeedTab.entries else listOf(FeedTab.INBOX)
    val hasReadState: Boolean get() = CodeHostCapability.INBOX_READ_STATE in host.capabilities
    val activityFilters: List<ActivityFilter>
        get() = ActivityFilter.entries.filter { it != ActivityFilter.STARS_AND_FORKS || host == CodeHostKind.GITHUB }
    val inboxFilters: List<InboxFilter>
        get() = when (host) {
            CodeHostKind.AZURE_DEV_OPS -> listOf(
                InboxFilter.ALL,
                InboxFilter.REVIEW,
                InboxFilter.MINE,
                InboxFilter.WORK_ITEMS,
                InboxFilter.BUILDS,
            )

            CodeHostKind.GITLAB -> listOf(InboxFilter.UNREAD, InboxFilter.ALL)

            else -> listOf(InboxFilter.UNREAD, InboxFilter.PARTICIPATING, InboxFilter.ALL)
        }
    val events: List<CodeFeedEvent> get() = activity.value.orEmpty().filter { it.isIn(activityFilter) }
    val items: List<CodeInboxItem> get() = inbox.value.orEmpty().filter { it.isIn(inboxFilter) }
}

private fun CodeFeedEvent.isIn(filter: ActivityFilter): Boolean = when (filter) {
    ActivityFilter.ALL -> true

    // A push is work on the code as well.
    ActivityFilter.PULL_REQUESTS -> category == CodeFeedCategory.PULL_REQUESTS || kind == CodeFeedEventKind.PUSH

    ActivityFilter.RELEASES -> category == CodeFeedCategory.RELEASES

    ActivityFilter.STARS_AND_FORKS -> category == CodeFeedCategory.STARS_AND_FORKS
}

private fun CodeInboxItem.isIn(filter: InboxFilter): Boolean = when (filter) {
    InboxFilter.UNREAD -> isUnread
    InboxFilter.PARTICIPATING -> isParticipating
    InboxFilter.ALL -> true
    InboxFilter.REVIEW -> reason == CodeInboxReason.REVIEW_REQUESTED
    InboxFilter.MINE -> reason == CodeInboxReason.AUTHOR
    InboxFilter.WORK_ITEMS -> subjectKind == CodeInboxSubjectKind.ISSUE
    InboxFilter.BUILDS -> subjectKind == CodeInboxSubjectKind.RUN
}

/** What happened around the account, and what waits for the user. */
class FeedViewModel(
    accountId: String,
    private val dependencies: FeedDependencies,
    tracker: AnalyticsTracker,
) : CodeViewModel(tracker, AnalyticsScreen.CODE_FEED, accountId) {
    private val hosts = dependencies.hosts
    private val current = MutableStateFlow(FeedState(CodeHostKind.UNKNOWN))
    private val opened = Channel<FeedDestination>(Channel.BUFFERED)
    private val marking = mutableSetOf<String>()
    private var inboxJob: Job? = null
    val state: StateFlow<FeedState> = current.asStateFlow()
    val opening: Flow<FeedDestination> = opened.receiveAsFlow()

    init {
        viewModelScope.launch {
            val host = hosts.ask(accountId) { Outcome.Success(host) }.getOrNull() ?: CodeHostKind.GITHUB
            current.update {
                FeedState(host).let { state -> state.copy(tab = state.tabs.first(), inboxFilter = state.inboxFilters.first()) }
            }
            load()
            hosts.newTokens(accountId).collect { load() }
        }
    }

    private suspend fun load() = coroutineScope {
        if (FeedTab.ACTIVITY in current.value.tabs) launch { loadActivity() }
        launch { loadInbox().join() }
    }

    private suspend fun loadActivity() {
        current.update { it.copy(activity = it.activity.loading()) }
        val host = current.value.host
        val pinned = dependencies.repositories
            .observe(accountId)
            .first()
            .filter { it.isFavorite }
            .map { it.repository }
        val starred = if (host == CodeHostKind.GITLAB) {
            hosts
                .ask(accountId) { repositories.starred() }
                .getOrNull()
                .orEmpty()
                .map { it.repository }
        } else {
            emptyList()
        }
        val projects = (pinned + starred).distinctBy { it.id }
        val events = hosts.ask(accountId) {
            when (val viewer = currentUser()) {
                is Outcome.Success -> feed.activity(viewer.value, projects)
                is Outcome.Failure -> viewer
            }
        }
        current.update {
            it.copy(activity = it.activity.with(events, host), hasNoProjects = host == CodeHostKind.GITLAB && projects.isEmpty())
        }
    }

    private fun loadInbox(clears: Boolean = false): Job {
        inboxJob?.cancel()
        current.update { it.copy(inbox = if (clears) Part() else it.inbox.loading()) }
        return viewModelScope
            .launch {
                val state = current.value
                val known = dependencies.repositories
                    .observe(accountId)
                    .first()
                    .map { it.repository }
                val items = hosts.ask(accountId) { feed.inbox(state.inboxFilter.asked, currentUser().getOrNull(), known) }
                val countsAll = state.inboxFilter != InboxFilter.PARTICIPATING
                val isRefused = state.host == CodeHostKind.GITHUB && items.errorOrNull()?.lacksPermission == true
                current.update {
                    it.copy(
                        inbox = if (isRefused) Part(emptyList(), isLoading = false) else it.inbox.with(items, state.host),
                        isInboxUnavailable = isRefused,
                        // What the user takes part in is only some of what waits.
                        unread = items.getOrNull()?.takeIf { countsAll }?.count { item -> item.isUnread } ?: it.unread,
                    )
                }
                if (items is Outcome.Success && countsAll) dependencies.counts.set(accountId, current.value.unread)
            }.also { inboxJob = it }
    }

    /** Azure DevOps sends everything: its chips look at what is here. */
    private val InboxFilter.asked: CodeInboxFilter
        get() = when (this) {
            InboxFilter.UNREAD -> CodeInboxFilter.UNREAD
            InboxFilter.PARTICIPATING -> CodeInboxFilter.PARTICIPATING
            else -> CodeInboxFilter.ALL
        }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            current.update { it.copy(isRefreshing = false) }
            val state = current.value
            val problem = if (state.tab == FeedTab.ACTIVITY) state.activity.problem else state.inbox.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun show(tab: FeedTab) {
        if (tab == current.value.tab) return
        tap(AnalyticsButton.CODE_FEED_TAB, details = mapOf(AnalyticsParameterKey.TAB to tab.name.lowercase().analytics))
        current.update { it.copy(tab = tab) }
    }

    fun show(filter: ActivityFilter) {
        tapFilter(filter)
        current.update { it.copy(activityFilter = filter) }
    }

    fun show(filter: InboxFilter) {
        tapFilter(filter)
        current.update { it.copy(inboxFilter = filter) }
        if (current.value.hasReadState) loadInbox(clears = true)
    }

    private fun tapFilter(filter: Enum<*>) =
        tap(AnalyticsButton.CODE_FEED_FILTER, details = mapOf(AnalyticsParameterKey.KIND to filter.name.lowercase().analytics))

    fun open(event: CodeFeedEvent) {
        tap(
            AnalyticsButton.CODE_FEED_EVENT,
            details = mapOf(
                AnalyticsParameterKey.KIND to event.kind.name
                    .lowercase()
                    .analytics,
            ),
        )
        open(event.id, event.repositoryPath, event.target, event.webUrl)
    }

    fun open(item: CodeInboxItem) {
        val isFirst = open(item.id, item.repositoryPath, item.target, item.webUrl)
        if (!isFirst) return
        tap(
            AnalyticsButton.CODE_INBOX_ITEM,
            details = mapOf(
                AnalyticsParameterKey.KIND to item.subjectKind.name
                    .lowercase()
                    .analytics,
            ),
        )
        // Opening it is reading it. Nobody asked for the mark, so nothing says that it failed.
        if (item.isUnread && item.canMarkRead) mark(item, isSilent = true)
    }

    /** One at a time: other taps wait for nothing. */
    private fun open(id: String, path: String, target: CodeFeedTarget, webUrl: String?): Boolean {
        if (current.value.openingId != null) return false
        current.update { it.copy(openingId = id) }
        viewModelScope.launch {
            val destination = dependencies.targets.find(accountId, current.value.host, path, target, webUrl)
            current.update { it.copy(openingId = null) }
            if (destination == null) tell(Res.string.code_feed_open_failed) else opened.send(destination)
        }
        return true
    }

    fun markRead(item: CodeInboxItem) {
        val now = current.value.inbox.value
            ?.firstOrNull { it.id == item.id }
        if (now?.isUnread == true) mark(item, isSilent = false)
    }

    private fun mark(item: CodeInboxItem, isSilent: Boolean) = change(
        item.id,
        AnalyticsAction.MARK_INBOX_READ,
        Res.string.code_feed_toast_marked_read,
        isSilent,
        after = { items -> items.map { if (it.id == item.id) it.copy(isUnread = false) else it } },
    ) { feed.markRead(item) }

    fun markAllRead() = change(
        ALL,
        AnalyticsAction.MARK_ALL_INBOX_READ,
        Res.string.code_feed_toast_all_read,
        after = { items -> items.map { it.copy(isUnread = false) } },
    ) { feed.markAllRead() }

    fun mute(item: CodeInboxItem) = change(
        item.id,
        AnalyticsAction.MUTE_INBOX_THREAD,
        Res.string.code_feed_toast_muted,
        after = { items -> items.filterNot { it.id == item.id } },
    ) { feed.mute(item) }

    /** Shows [after] at once and goes back when the host refuses. The same item is not sent twice. */
    private fun change(
        id: String,
        action: AnalyticsAction,
        done: StringResource,
        isSilent: Boolean = false,
        after: (List<CodeInboxItem>) -> List<CodeInboxItem>,
        change: suspend CodeHostConnection.() -> Outcome<Unit>,
    ) {
        val before = current.value.inbox.value ?: return
        if (ALL in marking || !marking.add(id)) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                val waiting = current.value.unread
                put(after(before), if (id == ALL) 0 else null)
                val outcome = hosts.ask(accountId) {
                    if (CodeHostWrite.INBOX in deniedWrites.value) Outcome.Failure(AppError.Forbidden()) else change()
                }
                marking.remove(id)
                track(action, outcome)
                when (outcome) {
                    is Outcome.Success -> {
                        if (!isSilent) tell(done)
                    }

                    is Outcome.Failure -> {
                        restore(id, before, waiting)
                        if (!isSilent) refused(outcome.error)
                    }
                }
            }
        }
    }

    private fun refused(error: AppError) {
        if (error.lacksPermission) {
            showRefusal(error, current.value.host, CodeHostWrite.INBOX, CodeHostErrors.Operation.READ)
        } else {
            tell(Res.string.code_feed_write_failed)
        }
    }

    /** Only what this change touched: another one may have ended meanwhile. */
    private fun restore(id: String, before: List<CodeInboxItem>, waiting: Int) {
        val now = current.value.inbox.value
            .orEmpty()
            .associateBy { it.id }
        put(before.mapNotNull { if (id == ALL || it.id == id) it else now[it.id] }, waiting.takeIf { id == ALL })
    }

    /** @param unread how many wait now; without it, as many fewer or more as in the list. */
    private fun put(items: List<CodeInboxItem>, unread: Int?) {
        current.update { state ->
            val change = items.count { it.isUnread } - state.inbox.value
                .orEmpty()
                .count { it.isUnread }
            state.copy(inbox = state.inbox.copy(value = items), unread = unread ?: (state.unread + change).coerceAtLeast(0))
        }
        dependencies.counts.set(accountId, current.value.unread)
    }

    private companion object {
        const val ALL = "*"
    }
}

class FeedDependencies(
    val hosts: CodeHosts,
    val repositories: CodeRepositoryRepository,
    val counts: InboxCounts,
    val targets: FeedTargets,
)
