package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryExtras
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.CodeRunStatusFilter
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.CodePullRequestCount
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_home_forked_from_unavailable
import one.zerosixteen.stackconnect.core.resources.code_write_toast_restarting_failed
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.resources.repository_hidden
import one.zerosixteen.stackconnect.core.resources.repository_visible_again
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryItem
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryDocument
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.files.Readmes
import one.zerosixteen.stackconnect.feature.code.history.HistoryStore
import one.zerosixteen.stackconnect.feature.code.history.summary

@Immutable
data class RepositoryHomeState(
    val host: CodeHostKind,
    val repository: Part<CodeRepository> = Part(),
    val isPinned: Boolean = false,
    val isHidden: Boolean = false,
    val extras: CodeRepositoryExtras? = null,
    val reference: CodeRef? = null,
    /** Its value is `null` when nothing ran. */
    val run: Part<RepositoryHomeState.LatestRun> = Part(),
    val commits: Part<List<CommitRow>> = Part(),
    val readme: RepositoryDocument? = null,
    val counts: HomeCounts = HomeCounts(),
    val isInProject: Boolean = false,
    /** The original of a fork is being looked for. */
    val isOpeningParent: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    /** [run] is wrapped so that "nothing ran" is something that was read. */
    @Immutable
    data class LatestRun(val run: CodePipelineRun?)
}

/** What waits behind each row of the menu. One that is not known shows nothing. */
@Immutable
data class HomeCounts(
    val pullRequests: String? = null,
    val issues: String? = null,
    val running: Int = 0,
    val latestRelease: String? = null,
    val contributors: Int? = null,
)

class RepositoryHomeDependencies(
    val hosts: CodeHosts,
    val repositories: CodeRepositoryRepository,
    val projects: ProjectRepository,
    val selections: RefSelections,
    val readmes: Readmes,
    val history: HistoryStore,
)

class RepositoryHomeViewModel(target: RepositoryRef, private val dependencies: RepositoryHomeDependencies, tracker: AnalyticsTracker) :
    RepositoryViewModel(dependencies.hosts, tracker, AnalyticsScreen.CODE_REPOSITORY_HOME, target) {
    private val repositories = dependencies.repositories
    private val selection = dependencies.selections.of(target)
    private val loads = MutableStateFlow(RepositoryHomeState(target.host))
    private var refJob: Job? = null
    private var wasShown = false

    /** To open the original of a fork once it was found. */
    private val openings = Channel<String>(Channel.BUFFERED)
    val opening: Flow<String> = openings.receiveAsFlow()

    val state: StateFlow<RepositoryHomeState> = combine(
        loads,
        hosts.observe(target),
        selection,
        dependencies.projects.observe(),
    ) { loads, item, selected, projects ->
        val repository = item?.repository ?: loads.repository.value
        loads.copy(
            repository = loads.repository.copy(value = repository),
            isPinned = item?.isFavorite == true,
            isHidden = item?.isArchived == true,
            reference = repository?.reference(selected),
            // What the list knows shows until the host answers.
            run = if (loads.run.value == null && loads.run.isLoading && selected == null) loads.run.copy(item?.known) else loads.run,
            counts = loads.counts.copy(pullRequests = loads.counts.pullRequests ?: item?.summary?.openText),
            isInProject = projects.any { project -> project.items.any { it.isRepository(hosts.current(target)) } },
        )
    }.stateIn(viewModelScope, whileShown, RepositoryHomeState(target.host))

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { selection.drop(1).collect { loadReference(clears = true) } }
    }

    fun refresh() {
        if (loads.value.isRefreshing) return
        viewModelScope.launch {
            loads.update { it.copy(isRefreshing = true) }
            load()
            loads.update { it.copy(isRefreshing = false) }
            val problem = state.value.run.problem ?: state.value.commits.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    /** The user is back from a screen where something was merged, closed, published or started: what is counted here may be old. */
    fun shown() {
        val isBack = wasShown
        wasShown = true
        if (!isBack || loads.value.isRefreshing) return
        viewModelScope.launch {
            val repository = hosts.repository(target).getOrNull() ?: return@launch
            launch { loadReference(clears = false).join() }
            // Not read yet: the token may be another one now.
            if (loads.value.extras == null) launch { loadAbout(repository) }
            if (loads.value.readme == null) launch { loadReadme() }
            loadCounts(repository)
        }
    }

    private suspend fun load() {
        loads.update { it.copy(repository = it.repository.loading()) }
        val found = hosts.repository(target)
        loads.update { it.copy(repository = it.repository.with(found, host)) }
        val repository = found.getOrNull() ?: return
        coroutineScope {
            launch { loadReference(clears = false).join() }
            launch { loadAbout(repository) }
            launch { loadCounts(repository) }
            launch { loadReadme() }
        }
    }

    private suspend fun loadAbout(repository: CodeRepository) {
        if (CodeHostCapability.REPOSITORY_EXTRAS !in host.capabilities) return
        val extras = ask { repositories.extras(repository) }.getOrNull() ?: return
        loads.update { it.copy(extras = extras) }
    }

    private suspend fun loadCounts(repository: CodeRepository) = coroutineScope {
        fun update(change: HomeCounts.() -> HomeCounts) = loads.update { it.copy(counts = it.counts.change()) }
        launch {
            ask { pullRequests.openCount(repository) }.getOrNull()?.let { update { copy(pullRequests = it.shown) } }
        }
        launch {
            val filter = if (host == CodeHostKind.AZURE_DEV_OPS) CodeIssueFilter.ACTIVE else CodeIssueFilter.OPEN
            ask { issues.list(repository, filter) }.getOrNull()?.let { page ->
                update { copy(issues = CodePullRequestCount(page.items.size, isLowerBound = page.nextPageToken != null).shown) }
            }
        }
        launch {
            ask { pipelines.runs(repository, CodeRunFilter(status = CodeRunStatusFilter.IN_PROGRESS)) }.getOrNull()?.let {
                update { copy(running = it.items.size) }
            }
        }
        if (CodeHostCapability.RELEASES in host.capabilities) {
            launch { ask { releases.list(repository) }.getOrNull()?.let { page -> update { copy(latestRelease = page.items.latestTag) } } }
        }
        if (CodeHostCapability.CONTRIBUTORS in host.capabilities) {
            launch { ask { repositories.contributors(repository) }.getOrNull()?.let { update { copy(contributors = it.size) } } }
        }
    }

    /** Always the one of the default branch, whatever is being browsed. */
    private suspend fun loadReadme() {
        val document = dependencies.readmes.read(target, isFresh = true).getOrNull() ?: return
        loads.update { it.copy(readme = document) }
    }

    /** The run and the commits of the branch or tag. */
    private fun loadReference(clears: Boolean): Job {
        refJob?.cancel()
        return viewModelScope
            .launch {
                loads.update {
                    if (clears) it.copy(run = Part(), commits = Part()) else it.copy(run = it.run.loading(), commits = it.commits.loading())
                }
                val repository = hosts.repository(target).getOrNull() ?: return@launch
                val reference = repository.reference(selection.value)
                if (reference == null) {
                    loads.update {
                        it.copy(
                            run = Part(RepositoryHomeState.LatestRun(null), isLoading = false),
                            commits = Part(emptyList(), isLoading = false),
                        )
                    }
                    return@launch
                }
                launch {
                    val run = ask { pipelines.latestRun(repository, reference) }.map { RepositoryHomeState.LatestRun(it) }
                    loads.update { it.copy(run = it.run.with(run, host)) }
                }
                launch { loadCommits(repository, reference) }
            }.also { refJob = it }
    }

    private suspend fun loadCommits(repository: CodeRepository, reference: CodeRef) {
        val commits = ask { history.commits(repository, reference) }.map { page -> page.items.take(RECENT).map { it.toRow() } }
        loads.update { it.copy(commits = it.commits.with(commits, host)) }
        val rows = commits.getOrNull()?.ifEmpty { null } ?: return
        dependencies.history.remember(target, rows)
        val statuses = ask { pipelines.commitStatuses(repository, rows.map(CommitRow::sha), reference) }.getOrNull()
        loads.update { it.copy(commits = it.commits.copy(value = rows.with(statuses))) }
    }

    fun togglePin() {
        val isPinned = !state.value.isPinned
        tap(AnalyticsButton.FAVORITE)
        viewModelScope.launch {
            if (repositories.setFavorite(accountId, hosts.current(target).id, isPinned).getOrNull() != true) return@launch
            trackToggle(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
            tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
        }
    }

    fun toggleHidden() {
        val isHidden = !state.value.isHidden
        tap(if (isHidden) AnalyticsButton.ARCHIVE else AnalyticsButton.UNARCHIVE)
        viewModelScope.launch {
            if (!setHidden(isHidden)) return@launch
            val text = UiText.of(if (isHidden) Res.string.repository_hidden else Res.string.repository_visible_again)
            offer(text, UiText.of(Res.string.now_card_undo)) { viewModelScope.launch { setHidden(!isHidden) } }
        }
    }

    private suspend fun setHidden(isHidden: Boolean): Boolean {
        val isSaved = repositories.setArchived(accountId, hosts.current(target).id, isHidden).getOrNull() == true
        if (isSaved) trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isHidden)
        return isSaved
    }

    // Changes on the host. They show at once and go back when the host refuses.

    fun toggleStar() {
        val before = loads.value.extras ?: return
        val isStarred = before.isStarred != true
        tap(AnalyticsButton.STAR_REPOSITORY)
        discover(AnalyticsAction.STAR_REPOSITORY, before, before.starred(isStarred), isStarred) { repositories.setStarred(it, isStarred) }
    }

    fun toggleWatch() {
        val before = loads.value.extras ?: return
        val isWatching = before.isWatching != true
        tap(AnalyticsButton.WATCH_REPOSITORY)
        discover(AnalyticsAction.WATCH_REPOSITORY, before, before.copy(isWatching = isWatching), isWatching) {
            repositories.setWatching(it, isWatching)
        }
    }

    private fun discover(
        action: AnalyticsAction,
        before: CodeRepositoryExtras,
        after: CodeRepositoryExtras,
        isOn: Boolean,
        change: suspend CodeHostConnection.(CodeRepository) -> Outcome<Unit>,
    ) {
        if (isWriting.value) return
        loads.update { it.copy(extras = after) }
        write(
            CodeHostWrite.DISCOVERY,
            action,
            details = mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics),
            onFailure = { loads.update { it.copy(extras = before) } },
            change = change,
        ) { hosts.discoveryChanged(accountId) }
    }

    fun restartFailed() {
        val run = state.value.run.value
            ?.run ?: return
        tap(AnalyticsButton.RESTART_FAILED_JOBS)
        write(
            CodeHostWrite.PIPELINES,
            AnalyticsAction.RESTART_FAILED_JOBS,
            CodeHostErrors.Operation.CHANGE_RUN,
            change = { pipelines.rerunFailedJobs(it, run) },
        ) {
            tell(UiText.of(Res.string.code_write_toast_restarting_failed, run.runName))
            val _ = loadReference(clears = false)
        }
    }

    fun openParent() {
        val path = loads.value.extras?.forkedFrom ?: return
        if (loads.value.isOpeningParent) return
        tap(AnalyticsButton.CODE_FORK_PARENT)
        val known = loads.value.extras?.parent
        if (known != null) hosts.remember(accountId, known)
        loads.update { it.copy(isOpeningParent = true) }
        viewModelScope.launch {
            val id = "${host.raw}:$path"
            val found = hosts.repository(RepositoryRef(accountId, id))
            loads.update { it.copy(isOpeningParent = false) }
            when (found) {
                is Outcome.Success -> openings.send(found.value.id)
                is Outcome.Failure -> tell(UiText.of(Res.string.code_home_forked_from_unavailable, path))
            }
        }
    }

    override fun onCleared() = dependencies.selections.forget(target)

    private companion object {
        const val RECENT = 3
    }
}

private val CodeRepositoryItem.known: RepositoryHomeState.LatestRun? get() = summary?.latestRun?.let { RepositoryHomeState.LatestRun(it) }

private val CodeRepositorySummary.openText: String?
    get() = openPullRequestCount?.let { CodePullRequestCount(it, openPullRequestCountIsLowerBound == true).shown }

/** `7` or `100+`. */
internal val CodePullRequestCount.shown: String get() = if (isLowerBound) "$count+" else "$count"

private val List<CodeRelease>.latestTag: String? get() = (firstOrNull { it.isLatest } ?: firstOrNull())?.tagName

private fun CodeRepositoryExtras.starred(isStarred: Boolean) =
    copy(isStarred = isStarred, stars = stars?.let { (it + if (isStarred) 1 else -1).coerceAtLeast(0) })

internal fun StackProjectItem.isRepository(target: RepositoryRef): Boolean = this is StackProjectItem.Repository &&
    accountId == target.accountId && codeRepositoryIdsMatch("${host.raw}:$path", target.id)

/** "Release #51": what people call a run. */
internal val CodePipelineRun.runName: String
    get() = listOfNotNull(name ?: title, runNumber?.let { "#$it" }).joinToString(" ").ifEmpty { "#$id" }
