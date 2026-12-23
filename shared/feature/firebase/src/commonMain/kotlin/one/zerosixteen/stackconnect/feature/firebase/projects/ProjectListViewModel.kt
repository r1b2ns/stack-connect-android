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
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

@Immutable
data class ProjectListState(
    val accountName: String = "",
    val load: LoadState = LoadState(),
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    /** `null` until they are read once. */
    val projects: List<FirebaseProjectModel>? = null,
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()
}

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
        access.observeIssues(accountId),
        loads,
    ) { account, projects, issues, load -> ProjectListState(account?.name.orEmpty(), load, issues, projects) }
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
