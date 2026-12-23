package one.zerosixteen.stackconnect.core.designsystem.code

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.model.id

/** What a way of merging does to the history. */
enum class MergeMethod { MERGE_COMMIT, SQUASH, REBASE, SEMI_LINEAR, FAST_FORWARD }

/** A commit of the drawing. [appearsAt] and [fadesAt] are seconds after the start, `null` for never. */
internal data class MergeNode(
    val id: String,
    val x: Float,
    val isOnTarget: Boolean,
    val isFromSource: Boolean,
    val isMerge: Boolean = false,
    val appearsAt: Float? = null,
    val fadesAt: Float? = null,
)

internal data class MergeEdge(
    val from: String,
    val to: String,
    val isFromSource: Boolean,
    val appearsAt: Float? = null,
    val fadesAt: Float? = null,
)

internal data class MergeScene(val nodes: List<MergeNode>, val edges: List<MergeEdge>) {
    fun node(id: String): MergeNode = nodes.first { it.id == id }

    /** When everything is in its last place. */
    val duration: Float
        get() = (nodes.flatMap { listOfNotNull(it.appearsAt, it.fadesAt) } + edges.flatMap { listOfNotNull(it.appearsAt, it.fadesAt) })
            .maxOrNull()
            .let { (it ?: 0f) + STEP }

    companion object {
        const val WIDTH = 340f
        const val STEP = 0.35f
    }
}

private fun target(id: String, x: Float) = MergeNode(id, x, isOnTarget = true, isFromSource = false)

private fun source(id: String, x: Float, fadesAt: Float? = null) =
    MergeNode(id, x, isOnTarget = false, isFromSource = true, fadesAt = fadesAt)

private fun added(id: String, x: Float, at: Float, isOnTarget: Boolean = true, isMerge: Boolean = false) =
    MergeNode(id, x, isOnTarget, isFromSource = true, isMerge = isMerge, appearsAt = at)

private fun edge(from: String, to: String, isFromSource: Boolean, at: Float? = null, fadesAt: Float? = null) =
    MergeEdge(from, to, isFromSource, at, fadesAt)

private const val FADE = 0.1f

internal val MergeMethod.scene: MergeScene
    get() = when (this) {
        MergeMethod.MERGE_COMMIT -> MergeScene(
            listOf(target("A", 96f), target("B", 150f), source("C", 176f), source("D", 230f), added("M", 296f, 1f, isMerge = true)),
            listOf(
                edge("A", "B", false),
                edge("A", "C", true),
                edge("C", "D", true),
                edge("B", "M", false, 0.2f),
                edge("D", "M", true, 0.5f),
            ),
        )

        MergeMethod.SQUASH -> MergeScene(
            listOf(target("A", 96f), target("B", 150f), source("C", 176f, FADE), source("D", 230f, FADE), added("S", 250f, 0.7f)),
            listOf(edge("A", "B", false), edge("A", "C", true, null, FADE), edge("C", "D", true, null, FADE), edge("B", "S", true, 0.35f)),
        )

        MergeMethod.REBASE -> MergeScene(
            listOf(
                target("A", 96f),
                target("B", 150f),
                source("C", 176f, FADE),
                source("D", 230f, FADE),
                added("C'", 214f, 0.6f),
                added("D'", 278f, 1f),
            ),
            listOf(
                edge("A", "B", false),
                edge("A", "C", true, null, FADE),
                edge("C", "D", true, null, FADE),
                edge("B", "C'", true, 0.3f),
                edge("C'", "D'", true, 0.7f),
            ),
        )

        MergeMethod.SEMI_LINEAR -> MergeScene(
            listOf(
                target("A", 90f),
                target("B", 130f),
                target("E", 170f),
                source("C", 140f, FADE),
                source("D", 190f, FADE),
                added("C'", 220f, 0.7f, isOnTarget = false),
                added("D'", 262f, 1f, isOnTarget = false),
                added("M", 310f, 1.5f, isMerge = true),
            ),
            listOf(
                edge("A", "B", false),
                edge("B", "E", false),
                edge("A", "C", true, null, FADE),
                edge("C", "D", true, null, FADE),
                edge("E", "C'", true, 0.4f),
                edge("C'", "D'", true, 0.8f),
                edge("E", "M", false, 0.6f),
                edge("D'", "M", true, 1.2f),
            ),
        )

        MergeMethod.FAST_FORWARD -> MergeScene(
            listOf(
                target("A", 96f),
                target("B", 150f),
                source("C", 200f, FADE),
                source("D", 254f, FADE),
                added("C'", 200f, 0.6f),
                added("D'", 254f, 1f),
            ),
            listOf(
                edge("A", "B", false),
                edge("B", "C", true, null, FADE),
                edge("C", "D", true, null, FADE),
                edge("B", "C'", true, 0.3f),
                edge("C'", "D'", true, 0.7f),
            ),
        )
    }

/** The history before and after a merge. [label] says the same in words. Without animations only the result shows. */
@Composable
fun StackMergeDiagram(method: MergeMethod, targetBranch: String, sourceBranch: String, label: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val scene = remember(method) { method.scene }
    val isStill = LocalReducedMotion.current || LocalInspectionMode.current
    val time = remember(method) { Animatable(if (isStill) scene.duration else 0f) }
    LaunchedEffect(method, isStill) {
        if (isStill) {
            time.snapTo(scene.duration)
        } else {
            delay(HOLD_MILLIS)
            time.animateTo(scene.duration, tween((scene.duration * 1000).toInt(), easing = LinearEasing))
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    Canvas(modifier.fillMaxWidth().height(112.dp.scaledWithText()).clearAndSetSemantics { contentDescription = label }) {
        val unit = size.width / MergeScene.WIDTH
        val now = time.value

        fun shown(appearsAt: Float?) = if (appearsAt == null) 1f else ((now - appearsAt) / MergeScene.STEP).coerceIn(0f, 1f)

        fun opacity(fadesAt: Float?) = if (fadesAt == null) 1f else 1f - (1f - REPLACED) * shown(fadesAt)

        fun place(node: MergeNode) = Offset(node.x * unit, size.height * if (node.isOnTarget) TARGET_LANE else SOURCE_LANE)

        fun colorOf(isFromSource: Boolean) = if (isFromSource) scheme.primary else scheme.onSurfaceVariant
        scene.edges.forEach { edge ->
            val from = place(scene.node(edge.from))
            val to = place(scene.node(edge.to))
            val part = shown(edge.appearsAt)
            if (part > 0f) {
                drawLine(
                    colorOf(edge.isFromSource),
                    from,
                    from + (to - from) * part,
                    2.dp.toPx(),
                    StrokeCap.Round,
                    alpha = opacity(edge.fadesAt),
                )
            }
        }
        val radius = 6.dp.toPx()
        scene.nodes.forEach { node ->
            val part = shown(node.appearsAt)
            if (part > 0f) {
                val color = colorOf(node.isFromSource && !node.isMerge)
                drawCircle(scheme.surfaceContainerLow, radius * part + 2.dp.toPx(), place(node))
                if (node.isMerge) {
                    drawCircle(color, radius * part, place(node), style = Stroke(2.dp.toPx()))
                } else {
                    drawCircle(color, radius * part, place(node), alpha = opacity(node.fadesAt))
                }
            }
        }
        val limit = Constraints(maxWidth = (size.width).toInt())
        val top = measurer.measure(targetBranch, labelStyle, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = limit)
        val bottom = measurer.measure(sourceBranch, labelStyle, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = limit)
        drawText(top, scheme.onSurfaceVariant, Offset.Zero)
        drawText(bottom, scheme.primary, Offset(0f, size.height - bottom.size.height))
    }
}

private const val HOLD_MILLIS = 500L
private const val REPLACED = 0.22f
private const val TARGET_LANE = 0.36f
private const val SOURCE_LANE = 0.68f

@StackPreview
@Composable
private fun MergeDiagramPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l)) { MergeMethod.entries.forEach { StackMergeDiagram(it, "main", "feature/login", it.name) } }
}
