package one.zerosixteen.stackconnect.core.designsystem.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers

/** @param share of the largest item, 0 to 1. */
@Immutable
data class RankedItem(val name: String, val value: String, val share: Float)

/** Names, values and a bar for each, in the order given. */
@Composable
fun StackRankedBars(items: List<RankedItem>, modifier: Modifier = Modifier, color: Color = ChartColors.current.first()) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        items.forEach { item ->
            Column(Modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(item.value, style = MaterialTheme.typography.bodyMedium.tabularNumbers())
                }
                Box(Modifier.fillMaxWidth(item.share.coerceIn(MIN_BAR, 1f)).height(6.dp).background(color, CircleShape))
            }
        }
    }
}

private const val MIN_BAR = 0.01f

/** @param shares of the people still there per period, `null` for a period that has not come yet. */
@Immutable
data class Cohort(val label: String, val size: String, val shares: List<Float?>)

/** Who comes back: a row per cohort, a column per period. The number is in every cell, the shade only helps. */
@Composable
fun StackCohortGrid(columns: List<String>, cohorts: List<Cohort>, format: (Float) -> String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val labelWidth = 88.dp.scaledWithText()
    val cellWidth = 52.dp.scaledWithText()
    Column(modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Spacer(Modifier.width(labelWidth))
            columns.forEach {
                Text(
                    it,
                    Modifier.width(cellWidth),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        cohorts.forEach { cohort ->
            Row(
                Modifier.height(IntrinsicSize.Min).semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Column(Modifier.width(labelWidth)) {
                    Text(cohort.label, style = MaterialTheme.typography.labelMedium)
                    Text(cohort.size, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                cohort.shares.forEach { share ->
                    // From the empty surface to the container of the primary color: one text color fits all shades.
                    val shade = lerp(scheme.surfaceContainerLow, scheme.primaryContainer, (share ?: 0f).coerceIn(0f, 1f))
                    Box(
                        Modifier
                            .width(cellWidth)
                            .fillMaxHeight()
                            .heightIn(min = 32.dp)
                            .background(if (share == null) Color.Transparent else shade, MaterialTheme.shapes.extraSmall),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (share !=
                            null
                        ) {
                            Text(format(share), style = MaterialTheme.typography.labelSmall.tabularNumbers(), color = scheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@StackPreview
@Composable
private fun RankedChartsPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        StackRankedBars(listOf(RankedItem("Brazil", "1,204", 1f), RankedItem("Portugal", "610", 0.5f), RankedItem("Japan", "31", 0.03f)))
        StackCohortGrid(
            listOf("Week 0", "Week 1", "Week 2"),
            listOf(
                Cohort("Nov 30", "1,020", listOf(1f, 0.42f, 0.31f)),
                Cohort("Dec 7", "980", listOf(1f, 0.38f, null)),
            ),
            { "${(it * 100).toInt()}%" },
        )
    }
}
