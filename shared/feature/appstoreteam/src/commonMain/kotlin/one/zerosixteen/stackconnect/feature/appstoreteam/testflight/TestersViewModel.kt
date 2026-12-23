package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.invite_resent
import one.zerosixteen.stackconnect.core.resources.tester_removed
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import org.jetbrains.compose.resources.StringResource

@Immutable
data class TestersState(
    val load: LoadState = LoadState(),
    val group: BetaGroupModel? = null,
    val testers: List<BetaTesterModel> = emptyList(),
    val canAdd: Boolean = false,
    val canRemove: Boolean = false,
    val canResend: Boolean = false,
    val prompt: BetaTesterModel? = null,
    val busyId: String? = null,
    val adds: Boolean = false,
)

/** The people of one group. */
class TestersViewModel(
    private val accountId: String,
    private val appId: String,
    private val groupId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : ListViewModel(tracker, AnalyticsScreen.BETA_GROUP_TESTERS) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<TestersState> = combine(
        loading,
        content,
        dependencies.access.account(accountId),
        dependencies.testFlight.observeGroups(accountId, appId),
        dependencies.testFlight.observeTesters(groupId),
    ) { load, content, account, groups, testers ->
        val group = groups?.firstOrNull { it.id == groupId }
        TestersState(
            load = load.copy(hasContent = testers != null && group != null),
            group = group,
            testers = testers.orEmpty(),
            canAdd = group != null && account?.canAdd(AccountRuleResource.TEST_FLIGHT) == true,
            canRemove = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
            canResend = group?.isInternalGroup == false && account?.canEdit(AccountRuleResource.TEST_FLIGHT) == true,
            prompt = content.prompt,
            busyId = content.busyId,
            adds = content.adds,
        )
    }.stateIn(viewModelScope, whileShown, TestersState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> {
        if (dependencies.testFlight.observeGroups(accountId, appId).first() == null) {
            dependencies.testFlight.refreshGroups(accountId, appId).onFailure { return Outcome.Failure(it) }
        }
        return dependencies.testFlight.refreshTesters(accountId, groupId)
    }

    override suspend fun hasRows(): Boolean = dependencies.testFlight.observeTesters(groupId).first() != null

    fun openAdd() {
        tap(AnalyticsButton.ADD)
        content.update { it.copy(adds = true) }
    }

    /** @param result what to tell, `null` when nothing was sent. */
    fun closeAdd(result: UiText?) {
        content.update { it.copy(adds = false) }
        if (result != null) {
            tell(result)
            load()
        }
    }

    fun askToRemove(tester: BetaTesterModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.REMOVE)
        content.update { it.copy(prompt = tester) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    fun confirmRemoval() {
        val tester = content.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_REMOVE)
        content.update { it.copy(prompt = null) }
        change(AnalyticsAction.REMOVE_TESTER, tester, Res.string.tester_removed) {
            dependencies.testFlight.removeTester(it, groupId, tester.id)
        }
    }

    fun resend(tester: BetaTesterModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.RESEND_INVITE)
        change(AnalyticsAction.RESEND_INVITE, tester, Res.string.invite_resent) {
            dependencies.testFlight.resendInvite(it, appId, tester.id)
        }
    }

    private fun change(
        action: AnalyticsAction,
        tester: BetaTesterModel,
        done: StringResource,
        change: suspend (AccountModel) -> Outcome<Unit>,
    ) {
        content.update { it.copy(busyId = tester.id) }
        write(
            action,
            onFailure = { error ->
                content.update { it.copy(busyId = null) }
                show(error.toProblem())
            },
            change = { dependencies.access.withAccount(accountId, change) },
        ) {
            content.update { it.copy(busyId = null) }
            tell(done)
        }
    }

    private data class Content(val prompt: BetaTesterModel? = null, val busyId: String? = null, val adds: Boolean = false)
}
