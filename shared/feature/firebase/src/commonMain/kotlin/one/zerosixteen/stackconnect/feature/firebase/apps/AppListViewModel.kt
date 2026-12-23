package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_removed
import one.zerosixteen.stackconnect.core.resources.failed_to_remove_app
import one.zerosixteen.stackconnect.core.sync.FirstAppsLoaded
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.text

/** @param isStored apps of before are still on screen for it. */
@Immutable
data class FailedPlatform(val platform: FirebaseAppPlatform, val message: UiText, val isStored: Boolean)

@Immutable
data class AppListState(
    val projectName: String = "",
    val load: LoadState = LoadState(),
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    /** `null` until they are read once. */
    val apps: List<FirebaseAppModel>? = null,
    val failedPlatforms: List<FailedPlatform> = emptyList(),
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()

    val platforms: List<Pair<FirebaseAppPlatform, List<FirebaseAppModel>>>
        get() = apps
            .orEmpty()
            .groupBy { it.platform }
            .toList()
            .sortedBy { it.first }
}

class AppListViewModel(
    accountId: String,
    override val projectId: String,
    private val repository: FirebaseProjectRepository,
    private val firstApps: FirstAppsLoaded,
    events: AppEvents,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.PROJECTS, tracker, AnalyticsScreen.FIREBASE_APP_LIST) {
    private val failures = MutableStateFlow<List<FailedPlatform>>(emptyList())

    val state: StateFlow<AppListState> = combine(
        repository.observeProject(accountId, projectId),
        repository.observeApps(accountId, projectId),
        access.observeIssues(accountId),
        failures,
        loads,
    ) { project, apps, issues, failures, load ->
        val stored = failures.map { failure -> failure.copy(isStored = apps.orEmpty().any { it.platform == failure.platform }) }
        AppListState(project?.displayName ?: projectId, load, issues, apps, stored)
    }.stateIn(viewModelScope, whileShown, AppListState())

    init {
        sync()
        viewModelScope.launch {
            events.of(projectId).collect { event ->
                event.text?.let { tell(it) }
                event.problem?.let { show(it) }
                if (event.changesList) sync()
            }
        }
    }

    fun refresh() = sync(isManual = true)

    override fun onAccessGranted() = sync()

    private fun sync(isManual: Boolean = false) = load(
        isManual,
        hasContent = { repository.observeApps(accountId, projectId).first() != null },
        retry = ::refresh,
    ) {
        repository.refreshApps(accountId, projectId).onSuccess { failed ->
            failures.value = failed.map { FailedPlatform(it.platform, explain(it.error).text, isStored = false) }
            val count = repository
                .observeApps(accountId, projectId)
                .first()
                .orEmpty()
                .size
            firstApps.record(SyncChange.LoadedApps(ProviderType.FIREBASE, count), screen)
        }
    }

    fun delete(app: FirebaseAppModel) {
        tap(AnalyticsButton.CONFIRM_DELETE)
        write(
            AnalyticsAction.DELETE_FIREBASE_APP,
            app.platform.asDetail,
            onFailure = { showFailure(it, UiText.of(Res.string.failed_to_remove_app)) },
            change = { repository.removeApp(accountId, projectId, app) },
        ) { tell(Res.string.app_removed) }
    }
}

/** Only the platform goes to analytics. */
internal val FirebaseAppPlatform.asDetail: Map<String, AnalyticsValue> get() = mapOf(AnalyticsParameterKey.KIND to raw.analytics)
