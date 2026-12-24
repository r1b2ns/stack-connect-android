package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.BuildPickerState
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaBuildLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.build_added
import one.zerosixteen.stackconnect.core.resources.build_removed
import one.zerosixteen.stackconnect.core.resources.group_updated
import one.zerosixteen.stackconnect.core.resources.submitted_for_review
import one.zerosixteen.stackconnect.core.sync.data.AppStoreBuildRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreTestFlightRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation

/** What is open above a group. */
@Immutable
sealed interface GroupSheet {
    data object Edit : GroupSheet

    data object AddBuild : GroupSheet

    data class Submit(val build: BuildModel) : GroupSheet

    /** Asks before a build leaves the group. */
    data class RemoveBuild(val build: BuildModel) : GroupSheet

    /** People outside the team cannot test yet. */
    data object InformationRequired : GroupSheet
}

@Immutable
data class GroupState(
    val load: LoadState = LoadState(),
    val group: BetaGroupModel? = null,
    val isGone: Boolean = false,
    val builds: List<BuildModel> = emptyList(),
    /** `null` until it is known. */
    val isInformationComplete: Boolean? = null,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val sheet: GroupSheet? = null,
    val busyId: String? = null,
) {
    fun canSubmit(build: BuildModel): Boolean = canEdit && group?.isInternalGroup == false && !build.isExpired &&
        build.externalBuildState == AppStoreTestFlightRepository.READY_TO_SUBMIT
}

class GroupViewModel(
    accountId: String,
    private val appId: String,
    private val groupId: String,
    dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : ExpiringViewModel(accountId, dependencies, tracker, AnalyticsScreen.BETA_GROUP_DETAIL) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<GroupState> = combine(
        loading,
        content,
        dependencies.access.account(accountId),
        dependencies.testFlight.observeGroups(accountId, appId),
        combine(
            dependencies.testFlight.observeBuildsOfGroup(groupId),
            dependencies.testFlight.observeInformation(accountId, appId),
            ::Pair,
        ),
    ) { load, content, account, groups, (builds, information) ->
        val group = groups?.firstOrNull { it.id == groupId }
        GroupState(
            load = load.copy(hasContent = builds != null),
            group = group,
            isGone = groups != null && group == null,
            builds = builds.orEmpty(),
            isInformationComplete = information?.isComplete,
            canEdit = account?.canEdit(AccountRuleResource.TEST_FLIGHT) == true,
            canDelete = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
            sheet = content.sheet,
            busyId = content.busyId,
        )
    }.stateIn(viewModelScope, whileShown, GroupState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> {
        val testFlight = dependencies.testFlight
        val groups = testFlight.observeGroups(accountId, appId).first() ?: run {
            testFlight.refreshGroups(accountId, appId).onFailure { return Outcome.Failure(it) }
            testFlight.observeGroups(accountId, appId).first()
        }
        val group = groups?.firstOrNull { it.id == groupId }
        if (group?.isInternalGroup == false) {
            val _ = viewModelScope.launch { val _ = testFlight.refreshInformation(accountId, appId) }
        }
        return testFlight.refreshBuildsOfGroup(accountId, groupId)
    }

    override suspend fun hasRows(): Boolean = dependencies.testFlight.observeBuildsOfGroup(groupId).first() != null

    fun closeSheet() {
        if (content.value.sheet is GroupSheet.RemoveBuild || content.value.sheet == GroupSheet.InformationRequired) {
            tap(AnalyticsButton.CANCEL)
        }
        content.update { it.copy(sheet = null) }
    }

    fun edit() {
        tap(AnalyticsButton.EDIT)
        content.update { it.copy(sheet = GroupSheet.Edit) }
    }

    fun onEdited() {
        content.update { it.copy(sheet = null) }
        tell(Res.string.group_updated)
        // The address of the public link comes with it.
        val _ = viewModelScope.launch { val _ = dependencies.testFlight.refreshGroups(accountId, appId) }
    }

    /** While it is unknown whether the information is complete, Apple decides. */
    fun addBuild() {
        tap(AnalyticsButton.ADD_BUILD)
        val state = state.value
        val isMissing = state.group?.isInternalGroup == false && state.isInformationComplete == false
        content.update { it.copy(sheet = if (isMissing) GroupSheet.InformationRequired else GroupSheet.AddBuild) }
    }

    fun onBuildAdded() {
        content.update { it.copy(sheet = null) }
        tell(Res.string.build_added)
        load()
    }

    fun submit(build: BuildModel) {
        tap(AnalyticsButton.SUBMIT_FOR_REVIEW)
        content.update { it.copy(sheet = GroupSheet.Submit(build)) }
    }

    /** Opened when Android ended the app: what to test was being typed. */
    fun resubmit(buildId: String) {
        val build = state.value.builds.find { it.id == buildId } ?: return
        content.update { it.copy(sheet = GroupSheet.Submit(build)) }
    }

    fun onSubmitted() {
        content.update { it.copy(sheet = null) }
        tell(Res.string.submitted_for_review)
        load()
    }

    fun askToRemove(build: BuildModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.REMOVE)
        content.update { it.copy(sheet = GroupSheet.RemoveBuild(build)) }
    }

    fun confirmRemoval() {
        val build = (content.value.sheet as? GroupSheet.RemoveBuild)?.build ?: return
        tap(AnalyticsButton.CONFIRM_REMOVE)
        content.update { it.copy(sheet = null, busyId = build.id) }
        write(
            AnalyticsAction.REMOVE_BUILD_FROM_GROUP,
            onFailure = { error ->
                content.update { it.copy(busyId = null) }
                show(error.toProblem())
            },
            change = { withAccount { dependencies.testFlight.removeBuild(it, groupId, build.id) } },
        ) {
            content.update { it.copy(busyId = null) }
            tell(Res.string.build_removed)
        }
    }

    private data class Content(val sheet: GroupSheet? = null, val busyId: String? = null)
}

/** Chooses a build that is ready and not in the group yet. */
class GroupBuildPickerViewModel(
    private val accountId: String,
    private val appId: String,
    private val groupId: String,
    private val dependencies: TestFlightDependencies,
    private val builds: AppStoreBuildRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.BUILD_PICKER) {
    private val current = MutableStateFlow(BuildPickerState())
    val state: StateFlow<BuildPickerState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.value = BuildPickerState()
        viewModelScope.launch {
            val outcome = builds.newest(accountId, appId)
            val added = inGroup()
            val error = outcome.errorOrNull()?.let(AppStoreErrors::text)
            val ready = outcome
                .getOrNull()
                .orEmpty()
                .filter { it.processingState == "VALID" && !it.isExpired && it.id !in added }
            current.value = BuildPickerState(isLoading = false, error = error, builds = ready)
        }
    }

    /** Those the longer list does not show again. */
    suspend fun inGroup(): Set<String> = dependencies.testFlight
        .observeBuildsOfGroup(groupId)
        .first()
        .orEmpty()
        .mapTo(mutableSetOf()) { it.id }

    fun pick(build: BuildModel, from: AnalyticsScreen = screen) {
        if (isWriting.value || current.value.pickedId != null) return
        tap(AnalyticsButton.BUILD, from)
        write(
            AnalyticsAction.ADD_BUILD_TO_GROUP,
            change = { dependencies.access.withAccount(accountId) { dependencies.testFlight.addBuild(it, groupId, build) } },
        ) { current.update { it.copy(pickedId = build.id) } }
    }
}

@Immutable
data class SubmitBuildState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val locale: String = AppStoreTestFlightRepository.DEFAULT_LOCALE,
    val failure: UiText? = null,
    val isDone: Boolean = false,
)

/** Says what to test and sends a build to Beta App Review. */
class SubmitBuildViewModel(
    private val accountId: String,
    private val buildId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.SUBMIT_BUILD_FOR_REVIEW) {
    private val current = MutableStateFlow(SubmitBuildState())
    private var existing: BetaBuildLocalizationModel? = null
    val state: StateFlow<SubmitBuildState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone
    val text = DraftField()

    init {
        load()
    }

    fun load() {
        current.value = SubmitBuildState()
        viewModelScope.launch {
            val outcome = dependencies.testFlight.whatToTest(accountId, buildId)
            existing = outcome.getOrNull()
            text.load(existing?.whatsNew)
            current.value = SubmitBuildState(
                isLoading = false,
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
                locale = existing?.locale ?: AppStoreTestFlightRepository.DEFAULT_LOCALE,
            )
        }
    }

    fun submit() {
        tap(AnalyticsButton.SUBMIT_FOR_REVIEW)
        if (!text.checkFilled() || !text.checkLimit(LIMIT)) return
        current.update { it.copy(failure = null) }
        write(
            AnalyticsAction.SUBMIT_BUILD_FOR_BETA_REVIEW,
            onFailure = { error -> current.update { it.copy(failure = error.toProblem().explanation) } },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.testFlight.submit(it, buildId, existing, text.text.trim())
                }
            },
        ) { current.update { it.copy(isDone = true) } }
    }

    companion object {
        const val LIMIT = 4000
    }
}
