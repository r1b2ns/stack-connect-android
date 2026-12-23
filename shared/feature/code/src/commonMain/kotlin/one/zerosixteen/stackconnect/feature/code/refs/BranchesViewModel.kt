package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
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
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.providers.codehosts.isAuthoredBy
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.isTag
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

enum class BranchFilter { YOURS, ACTIVE, ALL }

@Immutable
data class RefsState(
    val host: CodeHostKind,
    val all: Part<List<RefRow>> = Part(),
    /** What the filter leaves. */
    val shown: List<RefRow> = emptyList(),
    val filter: BranchFilter? = null,
    val selected: CodeRef? = null,
    val isRefreshing: Boolean = false,
)

/** What the lists of branches and tags share: the selection is that of the repository's screen. */
abstract class RefsViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    selections: RefSelections,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) :
    RepositoryViewModel(hosts, tracker, screen, target) {
    protected val selection = selections.of(target)
    protected val rows = MutableStateFlow(Part<List<RefRow>>())
    protected val refreshing = MutableStateFlow(false)
    protected val selected: Flow<CodeRef?> =
        combine(hosts.observe(target), selection) { item, selected -> item?.repository?.reference(selected) ?: selected }

    protected abstract suspend fun read(): Outcome<List<RefRow>>

    protected suspend fun load() {
        rows.update { it.loading() }
        val found = read()
        rows.update { it.with(found, host) }
        // The pipelines of the first ones, at best.
        val asked = found
            .getOrNull()
            .orEmpty()
            .take(WITH_STATUS)
            .mapNotNull { it.sha }
        if (asked.isEmpty()) return
        val statuses = ask { pipelines.commitStatuses(it, asked) }.getOrNull()
        rows.update { part -> part.copy(value = part.value?.with(statuses, asked.toSet())) }
    }

    fun select(row: RefRow) {
        tap(if (row.reference.isTag) AnalyticsButton.CODE_TAG else AnalyticsButton.CODE_BRANCH)
        // The default branch is what shows without a selection.
        selection.value = row.reference.takeUnless { row.isDefault }
    }

    fun refresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            load()
            refreshing.value = false
            track(AnalyticsAction.REFRESH, if (rows.value.problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }

    private companion object {
        const val WITH_STATUS = 10
    }
}

class BranchesViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    selections: RefSelections,
    tracker: AnalyticsTracker,
    private val clock: Clock,
) : RefsViewModel(target, hosts, selections, tracker, AnalyticsScreen.CODE_BRANCHES) {
    private val filter = MutableStateFlow<BranchFilter?>(null)
    private var yours: Set<String> = emptySet()

    val state: StateFlow<RefsState> = combine(rows, filter, selected, refreshing) { rows, filter, selected, isRefreshing ->
        RefsState(host, rows, rows.value.orEmpty().filter { it.isIn(filter) }, filter, selected, isRefreshing)
    }.stateIn(viewModelScope, whileShown, RefsState(host))

    init {
        viewModelScope.launch { load() }
    }

    override suspend fun read(): Outcome<List<RefRow>> = coroutineScope {
        val user = async { ask { currentUser() }.getOrNull() }
        ask { history.branches(it) }.map { branches ->
            yours = user.await()?.let { me -> branches.filter { it.isAuthoredBy(me) }.map { it.name }.toSet() }.orEmpty()
            branches.map { it.toRow() }.also { rows -> if (filter.value == null) filter.value = firstFilter(rows) }
        }
    }

    /** The first one that has more than the default branch. */
    private fun firstFilter(rows: List<RefRow>): BranchFilter = listOf(BranchFilter.YOURS, BranchFilter.ACTIVE)
        .firstOrNull { filter -> rows.any { !it.isDefault && it.isIn(filter) } } ?: BranchFilter.ALL

    private fun RefRow.isIn(filter: BranchFilter?): Boolean = isDefault || when (filter) {
        BranchFilter.YOURS -> name in yours
        BranchFilter.ACTIVE -> date != null && clock.now() - date <= ACTIVE
        BranchFilter.ALL, null -> true
    }

    fun show(filter: BranchFilter) {
        tap(AnalyticsButton.BRANCH_FILTER, details = mapOf(AnalyticsParameterKey.KIND to filter.name.lowercase().analytics))
        this.filter.value = filter
    }

    private companion object {
        val ACTIVE = 14.days
    }
}

class TagsViewModel(target: RepositoryRef, hosts: CodeHosts, selections: RefSelections, tracker: AnalyticsTracker) :
    RefsViewModel(target, hosts, selections, tracker, AnalyticsScreen.CODE_TAGS) {
    val state: StateFlow<RefsState> = combine(rows, selected, refreshing) { rows, selected, isRefreshing ->
        RefsState(host, rows, rows.value.orEmpty(), null, selected, isRefreshing)
    }.stateIn(viewModelScope, whileShown, RefsState(host))

    init {
        viewModelScope.launch { load() }
    }

    override suspend fun read(): Outcome<List<RefRow>> = ask {
        history.tags(
            it,
            withDetails = true,
        )
    }.map { tags -> tags.map { it.toRow() } }

    /** A tag was created here, or with a release on another screen. */
    fun reload() {
        if (!rows.value.isLoading) viewModelScope.launch { load() }
    }
}
