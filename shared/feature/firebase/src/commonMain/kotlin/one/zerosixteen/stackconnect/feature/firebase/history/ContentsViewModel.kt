package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

@Immutable
data class ContentsState(
    val number: String,
    val load: LoadState = LoadState(),
    /** What the search leaves of it, `null` until it is read. */
    val contents: ContentsModel? = null,
    val isEmpty: Boolean = false,
    /** The parameter this screen is about, when it is about one. */
    val parameter: RemoteConfigParameterInfo? = null,
    /** Firebase no longer keeps the version. */
    val isExpired: Boolean = false,
)

/** @param parameter `null` for everything the version has. */
class ContentsViewModel(
    accountId: String,
    projectId: String,
    private val number: String,
    private val parameter: String?,
    versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : HistoryViewModel(
        accountId,
        projectId,
        versions,
        access,
        tracker,
        if (parameter == null) AnalyticsScreen.REMOTE_CONFIG_VERSION_CONTENTS else AnalyticsScreen.REMOTE_CONFIG_VERSION_PARAMETER,
    ) {
    private val all = MutableStateFlow<ContentsModel?>(null)
    private val query = MutableStateFlow("")
    private val isExpired = MutableStateFlow(false)

    val state: StateFlow<ContentsState> = combine(all, loads, query, isExpired) { all, load, query, isExpired ->
        ContentsState(
            number,
            load,
            all?.matching(query),
            all?.isEmpty == true,
            all
                ?.groups
                ?.flatMap { it.parameters }
                ?.firstOrNull { it.info.name == parameter }
                ?.info,
            isExpired,
        )
    }.stateIn(viewModelScope, whileShown, ContentsState(number))

    init {
        retry()
    }

    override fun retry() = read {
        storageOutcome {
            val snapshot = versions.snapshot(accountId, projectId, number).getOrThrow()
            withContext(Dispatchers.Default) { snapshot.toContents() }
        }.onSuccess { all.value = it }.onFailure { isExpired.value = it.isExpired }
    }

    fun search(text: String) {
        query.value = text
    }

    fun reloadList() {
        tap(AnalyticsButton.RELOAD_LIST)
        viewModelScope.launch {
            val _ = versions.refresh(accountId, projectId)
        }
    }
}
