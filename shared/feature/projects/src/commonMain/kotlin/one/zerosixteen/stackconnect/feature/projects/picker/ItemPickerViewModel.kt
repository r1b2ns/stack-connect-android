package one.zerosixteen.stackconnect.feature.projects.picker

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectItems

/** One account in the picker. */
@Immutable
data class PickerSection(val account: AccountModel, val rows: List<ProjectCandidate>, val status: Status) {
    sealed interface Status {
        /** The rows are what the account has. */
        data object Loaded : Status

        data object Loading : Status

        data class Failed(val text: UiText) : Status
    }
}

@Immutable
data class ItemPickerState(
    val isLoading: Boolean = true,
    val sections: List<PickerSection> = emptyList(),
    /** In the order they were linked. */
    val picked: List<StackProjectItem> = emptyList(),
    val hasChanges: Boolean = false,
)

/** Chooses among everything in every account. */
internal class ItemPickerViewModel(
    private val initial: List<StackProjectItem>,
    private val inventory: ProjectInventory,
    sync: SyncService,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.PROJECT_ITEM_PICKER) {
    private val picked = MutableStateFlow(initial)
    private val failures = MutableStateFlow<Map<String, UiText>>(emptyMap())

    val state: StateFlow<ItemPickerState> = combine(
        inventory.observe(),
        picked,
        failures,
        sync.state.map { it.accountsInProgress }.distinctUntilChanged(),
    ) { items, picked, failures, syncing ->
        ItemPickerState(isLoading = false, sections(items, failures, syncing), picked, hasChanges = picked.toSet() != initial.toSet())
    }.stateIn(viewModelScope, whileShown, ItemPickerState())

    init {
        viewModelScope.launch {
            val asked = mutableSetOf<String>()
            // Also those of an account that was added from here.
            inventory.observe().map { it.unread }.distinctUntilChanged().collect { unread ->
                unread.filter(asked::add).forEach { launch { read(it) } }
            }
        }
    }

    private fun sections(items: ProjectItems, failures: Map<String, UiText>, syncing: Set<String>): List<PickerSection> {
        // What is linked shows even when its app is archived or not in the list any more: otherwise it could not be unlinked.
        val linked = initial.mapNotNull(items::resolve).groupBy { it.account.id }
        return items.sections.map { section ->
            val stored = section.items.orEmpty()
            val known = stored.mapTo(mutableSetOf()) { it.item }
            val rows = stored + linked[section.account.id].orEmpty().filter { link ->
                link.item !in known && stored.none { it.title == link.title && it.detail == link.detail }
            }
            val failure = failures[section.account.id]
            val status = when {
                section.items == null && failure != null -> PickerSection.Status.Failed(failure)
                section.items == null || (stored.isEmpty() && section.account.id in syncing) -> PickerSection.Status.Loading
                else -> PickerSection.Status.Loaded
            }
            PickerSection(section.account, rows, status)
        }
    }

    private suspend fun read(accountId: String) {
        failures.update { it - accountId }
        val outcome = inventory.refreshFirebaseProjects(accountId)
        if (outcome is Outcome.Failure) failures.update { it + (accountId to AppStoreErrors.text(outcome.error)) }
    }

    fun retry(accountId: String) {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { read(accountId) }
    }

    fun toggle(item: StackProjectItem) = picked.update { if (item in it) it - item else it + item }
}
