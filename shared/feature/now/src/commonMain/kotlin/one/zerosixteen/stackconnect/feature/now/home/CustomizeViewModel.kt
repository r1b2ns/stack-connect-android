package one.zerosixteen.stackconnect.feature.now.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetFirebaseTarget
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.HomeWidgetStore
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import kotlin.uuid.Uuid

@Immutable
internal data class CustomizeState(
    val isLoading: Boolean = true,
    val active: List<HomeWidgetConfiguration> = emptyList(),
    /** The projects a widget can follow. */
    val projects: List<FirebaseProjectNumbers> = emptyList(),
    val hasFirebaseAccount: Boolean = false,
) {
    fun isActive(kind: HomeWidgetKind): Boolean = active.any { it.kind == kind }

    fun follows(kind: HomeWidgetKind, project: FirebaseProjectNumbers): Boolean = active.any {
        it.kind == kind && it.firebaseProject?.accountId == project.accountId && it.firebaseProject?.projectId == project.projectId
    }
}

/** The widgets of "All apps and accounts": which ones and in which order. Stored at once. */
internal class CustomizeViewModel(repository: NowRepository, private val widgets: HomeWidgetStore, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.CUSTOMIZE_WIDGETS) {
    private val dragged = MutableStateFlow<List<String>?>(null)

    val state: StateFlow<CustomizeState> = combine(repository.snapshots, widgets.widgets, dragged) { snapshot, active, order ->
        CustomizeState(
            isLoading = false,
            active = if (order == null) active else active.sortedBy { order.indexOf(it.id) },
            projects = snapshot.board.data.firebaseProjects,
            hasFirebaseAccount = snapshot.board.data.accounts.values
                .any { it.providerType == ProviderType.FIREBASE },
        )
    }.stateIn(viewModelScope, whileShown, CustomizeState())

    fun add(kind: HomeWidgetKind, project: FirebaseProjectNumbers? = null) {
        val target = project?.let { HomeWidgetFirebaseTarget(it.accountId, it.projectId, it.name, it.accountName) }
        val widget = HomeWidgetConfiguration(Uuid.random().toString(), kind, firebaseProject = target)
        viewModelScope.launch { widgets.update { it + widget } }
        action(AnalyticsAction.ADD_WIDGET, kind)
    }

    fun remove(widget: HomeWidgetConfiguration) {
        viewModelScope.launch { widgets.update { all -> all.filter { it.id != widget.id } } }
        action(AnalyticsAction.REMOVE_WIDGET, widget.kind)
    }

    fun drag(from: String, to: String) {
        val order = dragged.value ?: state.value.active.map { it.id }
        dragged.value = (order - from).toMutableList().apply { add(order.indexOf(to), from) }
    }

    fun drop() {
        val order = dragged.value ?: return
        viewModelScope.launch {
            widgets.update { all -> all.sortedBy { order.indexOf(it.id) } }
            dragged.value = null
        }
        action(AnalyticsAction.REORDER_WIDGETS)
    }

    fun move(widget: HomeWidgetConfiguration, by: Int) {
        viewModelScope.launch {
            widgets.update { all ->
                val index = all.indexOfFirst { it.id == widget.id }
                if (index < 0 || index + by !in all.indices) return@update all
                all.toMutableList().apply { add(index + by, removeAt(index)) }
            }
        }
        action(AnalyticsAction.REORDER_WIDGETS)
    }

    private fun action(action: AnalyticsAction, kind: HomeWidgetKind? = null) = tracker.track(
        AnalyticsEvent.action(
            action,
            result = null,
            screen,
            kind?.let { mapOf(AnalyticsParameterKey.KIND to it.analyticsValue.analytics) }.orEmpty(),
        ),
    )
}
