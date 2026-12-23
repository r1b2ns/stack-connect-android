package one.zerosixteen.stackconnect.core.designsystem.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoData
import one.zerosixteen.stackconnect.core.designsystem.theme.LeftToRight
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.model.id
import kotlin.math.roundToInt

/**
 * A value over time. Touch or drag shows the values of one point above the chart; the arrow keys and TalkBack move
 * through the points, like a slider.
 *
 * @param labels one per point, for example the day.
 * @param format a value as the user reads it.
 * @param summary what the chart shows, in a sentence.
 */
@Composable
fun StackLineChart(
    series: List<ChartSeries>,
    labels: List<String>,
    format: (Double) -> String,
    summary: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    hasArea: Boolean = series.size == 1,
) {
    TimeChart(series, labels, format, summary, modifier, height) { colors, ceiling, selected ->
        val step = if (labels.size > 1) size.width / (labels.size - 1) else 0f

        fun at(index: Int, value: Double) =
            Offset(if (labels.size > 1) index * step else size.width / 2, size.height * (1 - (value / ceiling).toFloat()))
        series.forEachIndexed { slot, line ->
            if (line.values.isEmpty()) return@forEachIndexed
            val path = Path()
            line.values.forEachIndexed { index, value ->
                val point = at(index, value)
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            if (hasArea && line.values.size > 1) {
                val area = Path().apply {
                    addPath(path)
                    lineTo(at(line.values.lastIndex, 0.0).x, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(area, colors[slot].copy(alpha = AREA_ALPHA))
            }
            drawPath(path, colors[slot], style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (line.values.size == 1) drawCircle(colors[slot], 4.dp.toPx(), at(0, line.values[0]))
        }
        if (selected != null) {
            series.forEachIndexed { slot, line ->
                line.values.getOrNull(selected)?.let {
                    drawCircle(surface, 6.dp.toPx(), at(selected, it))
                    drawCircle(colors[slot], 4.dp.toPx(), at(selected, it))
                }
            }
        }
    }
}

/** An amount per day, week or version. Several series are stacked. */
@Composable
fun StackBarChart(
    series: List<ChartSeries>,
    labels: List<String>,
    format: (Double) -> String,
    summary: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
) {
    TimeChart(series, labels, format, summary, modifier, height, isStacked = true) { colors, ceiling, selected ->
        val slotWidth = size.width / labels.size.coerceAtLeast(1)
        val barWidth = (slotWidth - 2.dp.toPx()).coerceIn(1f, 24.dp.toPx())
        val gap = 2.dp.toPx()
        labels.indices.forEach { index ->
            val left = slotWidth * index + (slotWidth - barWidth) / 2
            var base = size.height
            val visible = series.indices.filter { (series[it].values.getOrNull(index) ?: 0.0) > 0 }
            visible.forEach { slot ->
                val full = size.height * (series[slot].values[index] / ceiling).toFloat()
                val isTop = slot == visible.last()
                val bar = (if (isTop) full else full - gap).coerceAtLeast(1f)
                val radius = if (isTop) CornerRadius(minOf(4.dp.toPx(), barWidth / 2)) else CornerRadius.Zero
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(left, base - bar, left + barWidth, base, topLeftCornerRadius = radius, topRightCornerRadius = radius),
                    )
                }
                drawPath(path, colors[slot], alpha = if (selected == null || selected == index) 1f else DIMMED)
                base -= full
            }
        }
    }
}

private class ChartScope(private val scope: DrawScope, val surface: Color) : DrawScope by scope

/** The parts all time charts share: values of the picked point, grid, axis labels, legend, touch and TalkBack. */
@Composable
private fun TimeChart(
    series: List<ChartSeries>,
    labels: List<String>,
    format: (Double) -> String,
    summary: String,
    modifier: Modifier,
    height: Dp,
    isStacked: Boolean = false,
    draw: ChartScope.(colors: List<Color>, ceiling: Double, selected: Int?) -> Unit,
) {
    require(series.size <= MAX_SERIES) { "At most $MAX_SERIES series: put the rest in one called Other" }
    if (labels.isEmpty() || series.all { it.values.isEmpty() }) {
        StackNoData(modifier, height = height)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val palette = ChartColors.current
    val colors = series.mapIndexed { index, line -> line.color ?: palette[index] }
    val ceiling = remember(series, isStacked) {
        val max = if (isStacked) {
            labels.indices.maxOf { index -> series.sumOf { it.values.getOrNull(index) ?: 0.0 } }
        } else {
            series.maxOf { it.values.maxOrNull() ?: 0.0 }
        }
        niceCeiling(max)
    }
    var selected by remember(labels) { mutableStateOf<Int?>(null) }
    val picked = selected?.let { index -> pickedText(index, series, labels, format) }
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()

    fun onKey(event: KeyEvent): Boolean {
        val step = when (event.key) {
            Key.DirectionLeft -> -1
            Key.DirectionRight -> 1
            else -> return false
        }
        if (event.type == KeyEventType.KeyDown) selected = ((selected ?: labels.lastIndex) + step).coerceIn(labels.indices)
        return true
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // The line is always there, so the chart does not move when a point is picked.
        Text(
            picked ?: labels.last().let { pickedText(labels.lastIndex, series, labels, format) },
            Modifier.clearAndSetSemantics { },
            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            color = if (picked == null) scheme.onSurfaceVariant else scheme.onSurface,
        )
        LeftToRight {
            Row(Modifier.height(height)) {
                val grid = scheme.outlineVariant
                val surface = scheme.surfaceContainerLow
                Canvas(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .chartTouch(labels.size, isStacked) { selected = it }
                        .then(if (isFocused) Modifier.border(FOCUS_LINE, scheme.secondary, MaterialTheme.shapes.extraSmall) else Modifier)
                        .onKeyEvent(::onKey)
                        .focusable(interactionSource = interaction)
                        .semantics {
                            contentDescription = summary
                            stateDescription = pickedText(selected ?: labels.lastIndex, series, labels, format)
                            progressBarRangeInfo = ProgressBarRangeInfo(
                                (selected ?: labels.lastIndex).toFloat(),
                                0f..labels.lastIndex.coerceAtLeast(1).toFloat(),
                                (labels.size - 2).coerceAtLeast(0),
                            )
                            setProgress { value ->
                                selected = value.roundToInt().coerceIn(labels.indices)
                                true
                            }
                        },
                ) {
                    for (line in 0..GRID_LINES) {
                        val y = size.height * line / GRID_LINES
                        drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    }
                    selected?.takeUnless { isStacked }?.let { index ->
                        val x = if (labels.size > 1) size.width * index / (labels.size - 1) else size.width / 2
                        drawLine(scheme.outline, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    }
                    ChartScope(this, surface).draw(colors, ceiling, selected)
                }
                Column(
                    Modifier.fillMaxHeight().padding(start = Spacing.s).clearAndSetSemantics { },
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    AxisText(format(ceiling))
                    AxisText(format(ceiling / 2))
                    AxisText(format(0.0))
                }
            }
        }
        LeftToRight {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
                AxisText(labels.first())
                if (labels.size > 1) AxisText(labels.last())
            }
        }
        if (series.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                series.forEachIndexed { index, line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(colors[index], CircleShape))
                        Text(line.name, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun pickedText(index: Int, series: List<ChartSeries>, labels: List<String>, format: (Double) -> String): String {
    val values = series.mapNotNull { line ->
        line.values.getOrNull(index)?.let { if (series.size == 1) format(it) else "${line.name} ${format(it)}" }
    }
    return "${labels[index]} · ${values.joinToString(" · ")}"
}

@Composable
private fun AxisText(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.tabularNumbers(), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A tap picks a point, a sideways drag moves through them. A vertical one still scrolls the screen. */
private fun Modifier.chartTouch(count: Int, isBars: Boolean, onSelect: (Int) -> Unit): Modifier = pointerInput(count, isBars) {
    fun pick(x: Float) {
        val fraction = (x / size.width).coerceIn(0f, 1f)
        val index = if (isBars) (fraction * count).toInt() else (fraction * (count - 1)).roundToInt()
        onSelect(index.coerceIn(0, count - 1))
    }
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = down.position.x
        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
            change.consume()
            pick(change.position.x)
        }
        if (drag != null) {
            horizontalDrag(drag.id) {
                it.consume()
                pick(it.position.x)
            }
        } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
            pick(start)
        }
    }
}

/** The direction of a number, beside it. It has no axis: the number and its change say the values. */
@Composable
fun StackSparkline(values: List<Double>, modifier: Modifier = Modifier, color: Color = ChartColors.current.first()) {
    Canvas(modifier.size(width = 72.dp, height = 24.dp).clearAndSetSemantics { }) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val range = (values.max() - min).takeIf { it > 0 } ?: 1.0
        val inset = 2.dp.toPx()
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = inset + (size.width - 2 * inset) * index / (values.size - 1)
            val y = size.height - inset - (size.height - 2 * inset) * ((value - min) / range).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A bar for each value, side by side, in a card that opens the chart itself. [label] says the numbers in words. */
@Composable
fun StackMiniBars(values: List<Double>, label: String, modifier: Modifier = Modifier, color: Color = ChartColors.current.first()) {
    val empty = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(48.dp).clearAndSetSemantics { contentDescription = label }) {
        val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val gap = 2.dp.toPx()
        val width = (size.width - gap * (values.size - 1)) / values.size.coerceAtLeast(1)
        values.forEachIndexed { index, value ->
            // A minute without anyone keeps its place.
            val height = (size.height * (value / max).toFloat()).coerceAtLeast(gap)
            drawRoundRect(
                if (value > 0) color else empty,
                topLeft = Offset(index * (width + gap), size.height - height),
                size = Size(width.coerceAtLeast(1f), height),
                cornerRadius = CornerRadius(gap),
            )
        }
    }
}

private const val MAX_SERIES = 6
private const val GRID_LINES = 2
private val FOCUS_LINE = 2.dp
private const val AREA_ALPHA = 0.12f
private const val DIMMED = 0.45f

@StackPreview
@Composable
private fun TimeChartsPreview() = PreviewTheme {
    val days = List(14) { "Dec ${it + 1}" }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        StackLineChart(
            listOf(ChartSeries("Users", List(14) { 900.0 + 60 * ((it * 7) % 5) })),
            days,
            { it.toInt().toString() },
            "Active users of the last 14 days",
        )
        StackBarChart(
            listOf(ChartSeries("App Store", List(14) { 20.0 + it }), ChartSeries("Google Play", List(14) { 30.0 - it })),
            days,
            { it.toInt().toString() },
            "Downloads per day and store",
        )
        StackSparkline(listOf(1.0, 4.0, 2.0, 6.0))
    }
}
