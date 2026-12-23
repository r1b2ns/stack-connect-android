package one.zerosixteen.stackconnect.feature.now.edit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.ktor.util.toMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.now.NowLayouts.move
import one.zerosixteen.stackconnect.core.now.NowLayouts.remove
import one.zerosixteen.stackconnect.core.now.NowWidget
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import kotlin.math.abs
import kotlin.time.Instant

@Immutable
internal data class EditNowState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.DISTANT_PAST,
    /** All of them, also the ones without anything to show. */
    val widgets: List<NowWidget> = emptyList(),
    val context: WidgetContext = WidgetContext(),
)

/** The widgets of the board while the user arranges them. Every change is stored at once: there is nothing to cancel. */
internal class EditNowViewModel(
    source: String,
    repository: NowRepository,
    private val layouts: NowLayoutStore,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.TODAY) {
    /** The order under the finger, until it is dropped. */
    private val dragged = MutableStateFlow<List<String>?>(null)
    private var changes = 0

    val state: StateFlow<EditNowState> = combine(repository.snapshots, layouts.layout, dragged) { snapshot, layout, order ->
        val widgets = snapshot.board.widgets(layout)
        EditNowState(
            isLoading = false,
            now = snapshot.board.data.now,
            widgets = if (order == null) widgets else widgets.sortedBy { order.indexOf(it.id) },
            context = WidgetContext(snapshot.board.data.accounts, limit = PREVIEW_ITEMS, isPreview = true),
        )
    }.stateIn(viewModelScope, whileShown, EditNowState())

    init {
        action(AnalyticsAction.NOW_EDIT_MODE_ENTERED, AnalyticsParameterKey.SOURCE to source.analytics)
    }

    fun drag(from: String, to: String) {
        val order = dragged.value ?: state.value.widgets.map { it.id }
        dragged.value = (order - from).toMutableList().apply { add(order.indexOf(to), from) }
    }

    fun drop() {
        val order = dragged.value ?: return
        viewModelScope.launch {
            var moved: Triple<NowWidgetKind, Int, Int>? = null
            layouts.update { layout ->
                val ids = layout.widgets.map { it.id }
                // One was taken from its place to another: the one that is farthest from where it was.
                val id = ids.maxByOrNull { kotlin.math.abs(order.indexOf(it) - ids.indexOf(it)) }
                if (id == null || order == ids) return@update layout
                moved = Triple(layout.widgets.first { it.id == id }.kind, ids.indexOf(id), order.indexOf(id))
                layout.move(id, order.indexOf(id))
            }
            dragged.value = null
            moved?.let { (kind, from, to) -> onMoved(kind, from, to) }
        }
    }

    fun move(widget: NowWidget, by: Int) {
        val from = state.value.widgets.indexOfFirst { it.id == widget.id }
        val to = (from + by).coerceIn(state.value.widgets.indices)
        if (from < 0 || from == to) return
        viewModelScope.launch { layouts.update { it.move(widget.id, to) } }
        onMoved(widget.kind, from, to)
    }

    private fun onMoved(kind: NowWidgetKind, from: Int, to: Int) {
        changes++
        action(
            AnalyticsAction.NOW_WIDGET_MOVED,
            AnalyticsParameterKey.KIND to kind.analyticsValue.analytics,
            AnalyticsParameterKey.FROM_INDEX to from.analytics,
            AnalyticsParameterKey.TO_INDEX to to.analytics,
        )
    }

    fun remove(widget: NowWidget) {
        changes++
        viewModelScope.launch { layouts.update { it.remove(widget.id) } }
        removal(AnalyticsAction.NOW_WIDGET_REMOVED, widget)
    }

    fun keep(widget: NowWidget) = removal(AnalyticsAction.NOW_WIDGET_REMOVE_CANCELLED, widget)

    private fun removal(action: AnalyticsAction, widget: NowWidget) = action(
        action,
        AnalyticsParameterKey.KIND to widget.kind.analyticsValue.analytics,
        AnalyticsParameterKey.SOURCE to "edit_mode".analytics,
    )

    override fun onCleared() = action(AnalyticsAction.NOW_EDIT_MODE_EXITED, AnalyticsParameterKey.CHANGES to changes.analytics)

    private fun action(action: AnalyticsAction, vararg details: Pair<String, AnalyticsValue>) =
        tracker.track(AnalyticsEvent.action(action, result = null, screen, details.toMap()))
}

/** In a preview, so that a widget is short enough to be moved. */
internal const val PREVIEW_ITEMS = 2
