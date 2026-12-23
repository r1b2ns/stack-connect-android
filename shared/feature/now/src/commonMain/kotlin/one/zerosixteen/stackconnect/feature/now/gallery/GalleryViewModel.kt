package one.zerosixteen.stackconnect.feature.now.gallery

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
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
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.NowBoard
import one.zerosixteen.stackconnect.core.now.NowLayouts.add
import one.zerosixteen.stackconnect.core.now.NowLayouts.remove
import one.zerosixteen.stackconnect.core.now.NowTargetOption
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.NowWidgetGroup
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import one.zerosixteen.stackconnect.core.now.pinsTarget
import one.zerosixteen.stackconnect.core.now.providers
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import one.zerosixteen.stackconnect.feature.now.edit.PREVIEW_ITEMS
import kotlin.time.Instant

/** One kind of widget in the gallery. */
@Immutable
internal data class GalleryEntry(
    val kind: NowWidgetKind,
    /** `null` until the account it needs is connected. */
    val preview: NowWidgetBody?,
    val status: Status,
    /** Of a kind that follows a project: those it can follow, and which of them are on the board. */
    val targets: List<GalleryTarget> = emptyList(),
    /** On the board, for the kinds that are there once. */
    val widgetId: String? = null,
) {
    enum class Status {
        /** No account of the kind it reads. */
        NEEDS_ACCOUNT,
        CAN_ADD,
        ON_NOW,
    }

    val isOnNow: Boolean get() = widgetId != null || targets.any { it.widgetId != null }
}

/** @param isGone a widget still follows it: it can only be removed */
@Immutable
internal data class GalleryTarget(val option: NowTargetOption, val widgetId: String?, val isGone: Boolean = false)

@Immutable
internal data class GalleryState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.DISTANT_PAST,
    val groups: List<Pair<NowWidgetGroup, List<GalleryEntry>>> = emptyList(),
    val context: WidgetContext = WidgetContext(),
)

/** Adds widgets to the board and takes them off, with a preview of each one. */
internal class GalleryViewModel(
    private val source: String,
    repository: NowRepository,
    private val layouts: NowLayoutStore,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.NOW_WIDGETS) {
    val state: StateFlow<GalleryState> = combine(repository.snapshots, layouts.layout) { snapshot, layout ->
        val board = snapshot.board
        val providers = board.data.accounts.values
            .mapTo(mutableSetOf()) { it.providerType }
        GalleryState(
            isLoading = false,
            now = board.data.now,
            groups = NowWidgetGroup.entries
                .filter { it != NowWidgetGroup.PROJECTS || board.data.projects.isNotEmpty() }
                .map { group -> group to group.kinds.map { entry(it, board, layout, providers) } },
            context = WidgetContext(board.data.accounts, limit = PREVIEW_ITEMS, isPreview = true),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, GalleryState())

    init {
        action(AnalyticsAction.NOW_WIDGETS_OPENED, AnalyticsParameterKey.SOURCE to source)
    }

    private fun entry(kind: NowWidgetKind, board: NowBoard, layout: NowWidgetLayout, providers: Set<ProviderType>): GalleryEntry {
        val known = board.targets(kind).map { option ->
            GalleryTarget(option, layout.widgets.firstOrNull { it.kind == kind && it.target == option.target }?.id)
        }
        val targets = known + layout.widgets.filter { it.kind == kind }.mapNotNull { widget ->
            val target = widget.target?.takeIf { target -> known.none { it.option.target == target } } ?: return@mapNotNull null
            GalleryTarget(NowTargetOption(target, target.lastKnownName), widget.id, isGone = true)
        }
        val widgetId = layout.widgets.firstOrNull { it.kind == kind && !kind.pinsTarget }?.id
        val needsAccount = kind.providers.isNotEmpty() && kind.providers.none(providers::contains)
        val canAdd = if (kind.pinsTarget) targets.isEmpty() || targets.any { it.widgetId == null } else widgetId == null
        return GalleryEntry(
            kind,
            board.preview(kind).takeIf { !needsAccount },
            when {
                needsAccount -> GalleryEntry.Status.NEEDS_ACCOUNT
                canAdd -> GalleryEntry.Status.CAN_ADD
                else -> GalleryEntry.Status.ON_NOW
            },
            targets,
            widgetId,
        )
    }

    fun add(kind: NowWidgetKind, target: NowWidgetTarget? = null) {
        viewModelScope.launch { layouts.update { it.add(kind, target) } }
        action(AnalyticsAction.NOW_WIDGET_ADDED, AnalyticsParameterKey.KIND to kind.analyticsValue, AnalyticsParameterKey.SOURCE to source)
    }

    fun remove(kind: NowWidgetKind, widgetId: String) {
        viewModelScope.launch { layouts.update { it.remove(widgetId) } }
        removal(AnalyticsAction.NOW_WIDGET_REMOVED, kind)
    }

    fun keep(kind: NowWidgetKind) = removal(AnalyticsAction.NOW_WIDGET_REMOVE_CANCELLED, kind)

    private fun removal(action: AnalyticsAction, kind: NowWidgetKind) =
        action(action, AnalyticsParameterKey.KIND to kind.analyticsValue, AnalyticsParameterKey.SOURCE to "gallery")

    private fun action(action: AnalyticsAction, vararg details: Pair<String, String>) =
        tracker.track(AnalyticsEvent.action(action, result = null, screen, details.associate { it.first to it.second.analytics }))
}

private val NowWidgetTarget.lastKnownName: String
    get() = when (this) {
        is NowWidgetTarget.FirebaseProject -> projectId
        is NowWidgetTarget.Project -> id
    }
