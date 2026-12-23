package one.zerosixteen.stackconnect.feature.firebase.projects

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.data.FirebaseProjectRepository

@Immutable
data class ProjectListState(
    val accountName: String = "",
    val load: LoadState = LoadState(),
    val issue: AccountIssue? = null,
    /** `null` until they are read once. */
    val projects: List<FirebaseProjectModel>? = null,
)

class ProjectListViewModel(
    accountId: String,
    accounts: AccountRepository,
    private val repository: FirebaseProjectRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.PROJECTS, tracker, AnalyticsScreen.FIREBASE_PROJECT_LIST) {
    val state: StateFlow<ProjectListState> = combine(
        accounts.observe(accountId),
        repository.observeProjects(accountId),
        access.observeIssue(accountId),
        loads,
    ) { account, projects, issue, load -> ProjectListState(account?.name.orEmpty(), load, issue, projects) }
        .stateIn(viewModelScope, whileShown, ProjectListState())

    init {
        sync()
    }

    fun refresh() = sync(isManual = true)

    override fun onAccessGranted() = sync()

    private fun sync(isManual: Boolean = false) = load(
        isManual,
        hasContent = { repository.observeProjects(accountId).first() != null },
        retry = ::refresh,
    ) { repository.refreshProjects(accountId) }
}
