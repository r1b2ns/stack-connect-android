package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import kotlin.uuid.Uuid

/** The rules of the board: every kind once, or once for each project it follows. Every change answers a new layout. */
object NowLayouts {
    const val VERSION = 1

    /** Its ids do not change, so that the board does not either when it is read again. */
    val default = NowWidgetLayout(VERSION, NowSection.entries.map { NowWidgetConfiguration(id = "default.${it.kind.raw}", kind = it.kind) })

    /** What is stored, without what this version cannot show. */
    fun sanitized(layout: NowWidgetLayout): NowWidgetLayout {
        val widgets = layout.widgets
            .filter { it.kind != NowWidgetKind.UNKNOWN && hasRightTarget(it.kind, it.target) }
            .distinctBy { it.id }
            .distinctBy { it.kind to it.target }
        return NowWidgetLayout(VERSION, widgets)
    }

    private fun hasRightTarget(kind: NowWidgetKind, target: NowWidgetTarget?) =
        if (kind.pinsTarget) target != null && kind.targetClass.isInstance(target) else target == null

    fun NowWidgetLayout.contains(kind: NowWidgetKind, target: NowWidgetTarget? = null): Boolean =
        widgets.any { it.kind == kind && (target == null || it.target == target) }

    /** At the end. The same layout when it is already there. */
    fun NowWidgetLayout.add(kind: NowWidgetKind, target: NowWidgetTarget? = null): NowWidgetLayout =
        sanitized(copy(widgets = widgets + NowWidgetConfiguration(Uuid.random().toString(), kind, target)))

    fun NowWidgetLayout.remove(id: String): NowWidgetLayout = copy(widgets = widgets.filterNot { it.id == id })

    fun NowWidgetLayout.move(id: String, toIndex: Int): NowWidgetLayout {
        val widget = widgets.firstOrNull { it.id == id } ?: return this
        val others = widgets - widget
        val index = toIndex.coerceIn(0, others.size)
        return copy(widgets = others.take(index) + widget + others.drop(index))
    }
}
