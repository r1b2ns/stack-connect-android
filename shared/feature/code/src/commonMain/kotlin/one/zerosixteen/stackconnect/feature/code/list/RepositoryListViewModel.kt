package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeDiscoveredRepository
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.providers.codehosts.namespace
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_last_repository
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_save_failed
import one.zerosixteen.stackconnect.core.resources.code_repositories_scope_mine
import one.zerosixteen.stackconnect.core.resources.code_repositories_scope_starred
import one.zerosixteen.stackconnect.core.resources.code_repositories_scope_watching
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_toast
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.resources.repository_hidden
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryItem
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryRow
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeViewModel
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.changesOfToken
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.feed.InboxCounts
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.refs.with
import one.zerosixteen.stackconnect.feature.code.settings.flags
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Whose repositories a list shows. */
enum class RepositoryScope(internal val title: StringResource) {
    MINE(Res.string.code_repositories_scope_mine),
    WATCHING(Res.string.code_repositories_scope_watching),
    STARRED(Res.string.code_repositories_scope_starred),
}

@Immutable
data class RepositoryListState(
    val accountName: String = "",
    val host: CodeHostKind = CodeHostKind.UNKNOWN,
    /** The server of GitLab or the organization of Azure DevOps. */
    val location: String? = null,
    val scope: RepositoryScope = RepositoryScope.MINE,
    /** Empty where the host has only one list. */
    val scopes: List<RepositoryScope> = emptyList(),
    /** Left out until known. */
    val counts: Map<RepositoryScope, Int> = emptyMap(),
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    val problem: Problem? = null,
    val pinned: List<RepositoryRow> = emptyList(),
    val rows: List<RepositoryRow> = emptyList(),
    /** The list of [scope] is on its way, or could not be read. */
    val isScopeLoading: Boolean = false,
    val scopeProblem: Problem? = null,
    val hasHidden: Boolean = false,
    /** The account imports a part of what its token reaches. */
    val importsSubset: Boolean = false,
    val showsFeed: Boolean = false,
    val unread: Int = 0,
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()

    val isEmpty: Boolean get() = scopes.isEmpty() && pinned.isEmpty() && rows.isEmpty()
}

/** A repository of the whole host. */
@Immutable
data class FoundRepository(
    val id: String,
    val name: String,
    val owner: String,
    val stars: Int?,
    val language: String?,
    val isWatched: Boolean,
)

@Immutable
data class HostSearchState(
    val query: String = "",
    val sort: CodeRepositorySearchSort = CodeRepositorySearchSort.BEST_MATCH,
    val results: List<FoundRepository> = emptyList(),
    val isLoading: Boolean = false,
    val hasMore: Boolean = false,
    val problem: Problem? = null,
)

class RepositoryListDependencies(
    val accounts: AccountRepository,
    val repositories: CodeRepositoryRepository,
    val hosts: CodeHosts,
    val inbox: InboxCounts,
    val flags: FeatureFlags,
    val clock: Clock,
    val secrets: SecretStore,
)

class RepositoryListViewModel(accountId: String, private val dependencies: RepositoryListDependencies, tracker: AnalyticsTracker) :
    CodeViewModel(tracker, AnalyticsScreen.CODE_REPOSITORY_LIST, accountId) {
    private val repositories = dependencies.repositories
    private val hosts = dependencies.hosts

    private data class Loads(
        val scope: RepositoryScope = RepositoryScope.MINE,
        val isRefreshing: Boolean = true,
        val problem: Problem? = null,
        val starred: Part<List<CodeRepository>> = Part(),
        val watched: Part<List<CodeRepository>> = Part(),
        /** Rows whose pipeline and pull requests are on their way. */
        val summaries: Set<String> = emptySet(),
        /** Of the repositories that are not imported, which have nowhere to be stored. */
        val otherSummaries: Map<String, CodeRepositorySummary> = emptyMap(),
        /** The host asked to slow down: no more summaries while the screen is open. */
        val isPaused: Boolean = false,
        val location: String? = null,
        val hasCredentials: Boolean = true,
    )

    private class Stored(val account: AccountModel?, val items: List<CodeRepositoryItem>, val marks: Map<String, RecordAnnotation>)

    private val loads = MutableStateFlow(Loads())
    private val searching = MutableStateFlow(HostSearchState())
    val search: StateFlow<HostSearchState> = searching.asStateFlow()
    private var searchJob: Job? = null
    private var nextPage: String? = null

    private val stored =
        combine(dependencies.accounts.observe(accountId), repositories.observe(accountId), repositories.observeMarks(accountId), ::Stored)

    val state: StateFlow<RepositoryListState> = combine(
        stored,
        loads,
        dependencies.inbox.observe(accountId),
        dependencies.flags.changes,
    ) { stored, loads, unread, flags -> stateOf(stored, loads).copy(showsFeed = flags.isEnabled(FeatureFlag.CODE_FEED), unread = unread) }
        .stateIn(viewModelScope, whileShown, RepositoryListState())

    init {
        viewModelScope.launch { load(isForced = false) }
        // A new token: what the old one could not read is asked for again.
        viewModelScope.launch { dependencies.secrets.changesOfToken(accountId).collect { load(isForced = false) } }
        viewModelScope.launch {
            hosts.discoveryChanges.filter { it == accountId }.collect { loadOthers(state.value.host) }
        }
    }

    private fun stateOf(stored: Stored, loads: Loads): RepositoryListState {
        val account = stored.account
        val host = account?.providerType.host
        val watched = loads.watched.value.orEmpty()
        val watchedIds = watched.mapTo(mutableSetOf()) { it.id }
        val imported = stored.items.associateBy { it.repository.id }

        fun row(repository: CodeRepository): RepositoryRow {
            val own = imported[repository.id]
            return repository.toRow(
                summary = own?.summary ?: loads.otherSummaries[repository.id],
                isPinned = stored.marks[repository.id]?.isFavorite == true,
                isWatched = repository.id in watchedIds,
                isImported = own != null,
                isLoading = repository.id in loads.summaries,
            )
        }

        fun isShown(repository: CodeRepository) = stored.marks[repository.id]?.isArchived != true
        val mine = stored.items.map { it.repository }.filter(::isShown)
        val starred = loads.starred.value.orEmpty()
        val part = when (loads.scope) {
            RepositoryScope.MINE -> Part(mine, isLoading = false)
            RepositoryScope.WATCHING -> loads.watched
            RepositoryScope.STARRED -> loads.starred
        }
        val hasScopes = CodeHostCapability.STARRING in host.capabilities
        return RepositoryListState(
            accountName = account?.name.orEmpty(),
            host = host,
            location = loads.location,
            scope = loads.scope,
            scopes = if (hasScopes) RepositoryScope.entries else emptyList(),
            counts = buildMap {
                if (mine.isNotEmpty()) put(RepositoryScope.MINE, mine.size)
                loads.watched.value?.let { put(RepositoryScope.WATCHING, it.count(::isShown)) }
                loads.starred.value?.let { put(RepositoryScope.STARRED, it.count(::isShown)) }
            },
            isLoading = stored.items.isEmpty() && loads.isRefreshing,
            isSyncing = loads.isRefreshing,
            issues = account
                ?.let {
                    val session = if (loads.hasCredentials) AccountIssue.Session.VALID else AccountIssue.Session.MISSING
                    AccountIssue.of(it, session, dependencies.clock.now())
                }.orEmpty(),
            problem = loads.problem,
            pinned = (mine + watched + starred)
                .distinctBy { it.id }
                .filter { isShown(it) && stored.marks[it.id]?.isFavorite == true }
                .map(::row),
            rows = part.value
                .orEmpty()
                .filter(::isShown)
                .map(::row),
            isScopeLoading = part.isLoading,
            scopeProblem = part.problem,
            hasHidden = stored.items.size > mine.size,
            importsSubset = !account?.appsBundles.isNullOrEmpty(),
        )
    }

    fun refresh() {
        if (loads.value.isRefreshing) return
        viewModelScope.launch {
            val problem = load(isForced = true)
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(problem))
        }
    }

    /** The list first: what the user stars and watches is checked against it. */
    private suspend fun load(isForced: Boolean): AppError? {
        loads.update { it.copy(isRefreshing = true, problem = null, isPaused = false) }
        val account = dependencies.accounts.find(accountId) ?: return null.also { loads.update { it.copy(isRefreshing = false) } }
        val host = account.providerType.host
        val credentials = dependencies.accounts.credentials<CodeHostCredentials>(accountId)
        loads.update {
            it.copy(location = (credentials as? SecretRead.Found)?.value?.location, hasCredentials = credentials !is SecretRead.Missing)
        }
        val outcome = repositories.refresh(account)
        val error = outcome.errorOrNull()
        val hasRows = repositories.observe(accountId).first().isNotEmpty()
        // Without a network what is stored says enough.
        val problem = error?.takeUnless { hasRows && (it is AppError.Offline || it is AppError.Network) }?.toProblem(host)
        loads.update { it.copy(isRefreshing = false, problem = problem) }
        if (isForced) {
            loadSummaries(
                state.value.rows
                    .map { it.id }
                    .take(VISIBLE),
                isForced = true,
            )
        }
        if (CodeHostCapability.STARRING in host.capabilities) loadOthers(host)
        return error
    }

    private suspend fun loadOthers(host: CodeHostKind) {
        loads.update { it.copy(starred = it.starred.loading(), watched = it.watched.loading()) }
        val starred = hosts.ask(accountId) { repositories.starred() }.map { found -> found.map { it.repository } }
        loads.update { it.copy(starred = it.starred.with(starred, host)) }
        val known = (repositories.observe(accountId).first().map { it.repository } + starred.getOrNull().orEmpty()).distinctBy { it.id }
        val watched = hosts.ask(accountId) { repositories.watched(known) }.map { found -> found.map { it.repository } }
        loads.update { it.copy(watched = it.watched.with(watched, host)) }
        (starred.getOrNull().orEmpty() + watched.getOrNull().orEmpty()).forEach { hosts.remember(accountId, it) }
    }

    /** The screen is in front again: something may have been starred or read meanwhile. */
    fun resumed() {
        viewModelScope.launch { if (dependencies.flags.isEnabled(FeatureFlag.CODE_FEED)) dependencies.inbox.refresh(accountId) }
    }

    /** A row came on screen. */
    fun loadSummary(id: String) = loadSummaries(listOf(id), isForced = false)

    private fun loadSummaries(ids: List<String>, isForced: Boolean) = ids.forEach { id ->
        if (id in loads.value.summaries || (loads.value.isPaused && !isForced)) return@forEach
        viewModelScope.launch {
            val repository = hosts.repository(RepositoryRef(accountId, id)).getOrNull() ?: return@launch
            loads.update { it.copy(summaries = it.summaries + id) }
            val outcome = repositories.loadSummary(accountId, repository, isForced)
            loads.update { current ->
                current.copy(
                    summaries = current.summaries - id,
                    otherSummaries = outcome.getOrNull()?.let { current.otherSummaries + (id to it) } ?: current.otherSummaries,
                    isPaused = current.isPaused || outcome.errorOrNull() is AppError.RateLimited,
                )
            }
        }
    }

    fun show(scope: RepositoryScope) {
        tap(AnalyticsButton.FILTER, details = mapOf(AnalyticsParameterKey.KIND to scope.name.lowercase().analytics))
        loads.update { it.copy(scope = scope) }
    }

    fun togglePin(row: RepositoryRow) {
        tap(AnalyticsButton.FAVORITE)
        viewModelScope.launch {
            val isPinned = !row.isPinned
            if (repositories.setFavorite(accountId, row.id, isPinned).getOrNull() != true) return@launch
            trackToggle(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
            tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
        }
    }

    fun hide(id: String) {
        tap(AnalyticsButton.ARCHIVE)
        viewModelScope.launch {
            if (repositories.setArchived(accountId, id, true).getOrNull() != true) return@launch
            trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = true)
            offer(UiText.of(Res.string.repository_hidden), UiText.of(Res.string.now_card_undo)) { showAgain(id) }
        }
    }

    private fun showAgain(id: String) {
        viewModelScope.launch {
            if (repositories.setArchived(accountId, id, false).getOrNull() ==
                true
            ) {
                trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = false)
            }
        }
    }

    fun stopImporting(id: String) {
        tap(AnalyticsButton.STOP_IMPORTING_REPOSITORY)
        single {
            val repository = hosts.repository(RepositoryRef(accountId, id)).getOrNull() ?: return@single
            val outcome = repositories.stopImporting(accountId, repository)
            track(AnalyticsAction.STOP_IMPORTING_REPOSITORY, outcome)
            when (outcome) {
                is Outcome.Success -> tell(Res.string.code_repositories_stop_importing_toast)
                is Outcome.Failure -> show(outcome.error.toImportProblem())
            }
        }
    }

    // The search of the whole host

    /** @param text what is typed: it is sent once the typing stops. */
    fun search(text: String) {
        val query = text.trim()
        if (query == searching.value.query) return
        searchHost(query, searching.value.sort, SEARCH_PAUSE)
    }

    fun sort(sort: CodeRepositorySearchSort) {
        tap(AnalyticsButton.SORT, details = mapOf(AnalyticsParameterKey.KIND to sort.name.lowercase().analytics))
        searchHost(searching.value.query, sort, Duration.ZERO)
    }

    fun retrySearch() = searchHost(searching.value.query, searching.value.sort, Duration.ZERO)

    /** An answer to an older question never shows: a new one cancels it. */
    private fun searchHost(query: String, sort: CodeRepositorySearchSort, pause: Duration) {
        searchJob?.cancel()
        nextPage = null
        val host = state.value.host
        val isPossible = query.isNotEmpty() && CodeHostCapability.REPOSITORY_SEARCH in host.capabilities
        searching.value = HostSearchState(query, sort, isLoading = isPossible)
        if (!isPossible) return
        searchJob = viewModelScope.launch {
            delay(pause)
            addPage(host)
        }
    }

    /** The last result came on screen. */
    fun loadMoreResults() {
        if (searchJob?.isActive == true || nextPage == null) return
        searchJob = viewModelScope.launch { addPage(state.value.host) }
    }

    private suspend fun addPage(host: CodeHostKind) {
        val asked = searching.updateAndGet { it.copy(isLoading = true, problem = null) }
        when (val page = hosts.ask(accountId) { repositories.search(asked.query, asked.sort, nextPage) }) {
            is Outcome.Success -> {
                page.value.items.forEach { hosts.remember(accountId, it.repository) }
                val watched = loads.value.watched.value
                    .orEmpty()
                    .mapTo(mutableSetOf()) { it.id }
                val results = (asked.results + page.value.items.map { it.toFound(watched) }).distinctBy { it.id }.take(MAX_RESULTS)
                nextPage = page.value.nextPageToken.takeIf { results.size < MAX_RESULTS }
                searching.value = asked.copy(results = results, isLoading = false, hasMore = nextPage != null)
            }

            is Outcome.Failure -> {
                searching.value = asked.copy(isLoading = false, problem = page.error.toProblem(host))
            }
        }
    }

    private companion object {
        val SEARCH_PAUSE = 400.milliseconds
        const val MAX_RESULTS = 90

        /** The rows a refresh asks for again. The others are asked for when they come on screen. */
        const val VISIBLE = 12
    }
}

private fun CodeDiscoveredRepository.toFound(watched: Set<String>) = FoundRepository(
    repository.id,
    repository.name,
    repository.namespace,
    extras.stars,
    extras.language,
    isWatched = repository.id in watched || extras.isWatching == true,
)

internal val ProviderType?.host: CodeHostKind
    get() = CodeHostKind.entries.firstOrNull { it.providerType == this } ?: CodeHostKind.UNKNOWN

private val CodeHostCredentials.location: String?
    get() = when (host) {
        CodeHostKind.GITLAB -> (instanceUrl ?: CodeHostInput.GITLAB).substringAfter("://")
        CodeHostKind.AZURE_DEV_OPS -> organization?.let { "dev.azure.com/$it" }
        else -> null
    }

/** The last repository cannot go; anything else is a change that was not saved. */
internal fun AppError.toImportProblem(): Problem {
    val isLast = this is AppError.Validation && field == CodeRepositoryRepository.LAST_REPOSITORY
    return Problem(
        UiText.of(if (isLast) Res.string.code_repositories_import_last_repository else Res.string.code_repositories_import_save_failed),
        errorCategory,
    )
}
