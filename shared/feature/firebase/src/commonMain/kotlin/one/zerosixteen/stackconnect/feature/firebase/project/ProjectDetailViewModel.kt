package one.zerosixteen.stackconnect.feature.firebase.project

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.the_new_order_couldnt_be_saved
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.data.FirebaseService
import one.zerosixteen.stackconnect.feature.firebase.data.ServiceOrder

@Immutable
data class ProjectDetailState(
    val load: LoadState = LoadState(),
    val project: FirebaseProjectModel? = null,
    val services: List<FirebaseService> = FirebaseService.entries,
) {
    /** The account no longer has it, or may not see it. */
    val isGone: Boolean get() = project == null && !load.isSyncing && load.failure == null

    fun neighbour(service: FirebaseService, step: Int): FirebaseService? = services.getOrNull(services.indexOf(service) + step)
}

class ProjectDetailViewModel(
    accountId: String,
    override val projectId: String,
    private val repository: FirebaseProjectRepository,
    private val order: ServiceOrder,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.PROJECTS, tracker, AnalyticsScreen.FIREBASE_PROJECT_DETAIL) {
    /** The order under the finger, before it is stored. */
    private val moved = MutableStateFlow<List<FirebaseService>?>(null)

    val state: StateFlow<ProjectDetailState> = combine(
        repository.observeProject(accountId, projectId),
        order.observe(projectId),
        moved,
        loads,
    ) { project, stored, moved, load -> ProjectDetailState(load, project, moved ?: stored) }
        .stateIn(viewModelScope, whileShown, ProjectDetailState())

    init {
        viewModelScope.launch {
            // It comes with the list. Only a project opened from elsewhere may not be known yet.
            if (repository.observeProject(accountId, projectId).first() == null) sync() else loads.value = LoadState(isSyncing = false)
        }
    }

    fun retry() = sync(isManual = true)

    override fun onAccessGranted() = sync()

    private fun sync(isManual: Boolean = false) = load(
        isManual,
        hasContent = { repository.observeProject(accountId, projectId).first() != null },
        retry = ::retry,
    ) { repository.refreshProjects(accountId) }

    fun move(service: FirebaseService, target: FirebaseService) {
        val services = state.value.services.toMutableList()
        val (from, to) = services.indexOf(service) to services.indexOf(target)
        if (from < 0 || to < 0) return
        services.add(to, services.removeAt(from))
        moved.value = services
    }

    fun saveOrder() {
        val services = moved.value ?: return
        viewModelScope.launch {
            val saved = order.save(projectId, services)
            track(AnalyticsAction.REORDER_SERVICES, saved)
            if (saved is Outcome.Failure) {
                moved.value = null
                tell(Res.string.the_new_order_couldnt_be_saved)
            }
        }
    }
}
