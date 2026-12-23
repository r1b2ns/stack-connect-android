package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.byPlatform
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.group_created
import one.zerosixteen.stackconnect.core.resources.group_deleted
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName

@Immutable
data class TestFlightState(
    val load: LoadState = LoadState(),
    val appName: String? = null,
    val groups: List<BetaGroupModel> = emptyList(),
    val builds: List<BuildModel> = emptyList(),
    val canView: Boolean = false,
    val canAdd: Boolean = false,
    val canDelete: Boolean = false,
    val prompt: BetaGroupModel? = null,
    val busyId: String? = null,
    val creates: Boolean = false,
) {
    val internalGroups: List<BetaGroupModel> get() = groups.filter { it.isInternalGroup }
    val externalGroups: List<BetaGroupModel> get() = groups.filter { !it.isInternalGroup }
}

/** The home of TestFlight for one app: who tests and what they test. */
class TestFlightViewModel(accountId: String, private val appId: String, dependencies: TestFlightDependencies, tracker: AnalyticsTracker) :
    ExpiringViewModel(accountId, dependencies, tracker, AnalyticsScreen.TEST_FLIGHT) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<TestFlightState> = combine(
        loading,
        content,
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
        combine(
            dependencies.testFlight.observeGroups(accountId, appId),
            dependencies.testFlight.observeBuilds(accountId, appId),
            ::Pair,
        ),
    ) { load, content, account, app, (groups, builds) ->
        TestFlightState(
            load = load.copy(hasContent = groups != null && builds != null),
            appName = app?.name,
            groups = groups.orEmpty().sortedByName { it.name },
            builds = builds.orEmpty().sortedByDescending { it.uploadedDate },
            canView = account?.canView(AccountRuleResource.TEST_FLIGHT) == true,
            canAdd = account?.canAdd(AccountRuleResource.TEST_FLIGHT) == true,
            canDelete = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
            prompt = content.prompt,
            busyId = content.busyId,
            creates = content.creates,
        )
    }.stateIn(viewModelScope, whileShown, TestFlightState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> = dependencies.testFlight.refresh(accountId, appId).also {
        if (it is Outcome.Success) {
            val _ = viewModelScope.launch { dependencies.testFlight.refreshTesterCounts(accountId, appId) }
        }
    }

    override suspend fun hasRows(): Boolean = dependencies.testFlight.observeBuilds(accountId, appId).first() != null

    fun openNewGroup() {
        tap(AnalyticsButton.ADD)
        content.update { it.copy(creates = true) }
    }

    fun closeNewGroup(isCreated: Boolean) {
        content.update { it.copy(creates = false) }
        if (isCreated) tell(Res.string.group_created)
    }

    fun askToDelete(group: BetaGroupModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.DELETE)
        content.update { it.copy(prompt = group) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    fun confirmDeletion() {
        val group = content.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        content.update { it.copy(prompt = null, busyId = group.id) }
        write(
            AnalyticsAction.DELETE_BETA_GROUP,
            onFailure = { error ->
                content.update { it.copy(busyId = null) }
                show(error.toProblem())
            },
            change = { withAccount { dependencies.testFlight.deleteGroup(it, group.id) } },
        ) {
            content.update { it.copy(busyId = null) }
            tell(Res.string.group_deleted)
        }
    }

    private data class Content(val prompt: BetaGroupModel? = null, val busyId: String? = null, val creates: Boolean = false)
}
