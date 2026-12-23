package one.zerosixteen.stackconnect.feature.firebase.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiTile
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing

/**
 * As many tiles side by side as fit without breaking a number.
 *
 * @param tileWidth what a tile needs with text of the normal size
 */
@Composable
internal fun KpiGrid(items: List<Kpi>, tileWidth: Dp, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val columns = columnsFor(items.size, (maxWidth + Spacing.s) / (tileWidth * LocalDensity.current.fontScale + Spacing.s))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                row.forEach { StackKpiTile(it.title, it.value, Modifier.weight(1f).fillMaxHeight(), it.footnote, it.tone) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Never one tile alone under a full row, when two rows of the same length do. */
internal fun columnsFor(count: Int, fitting: Float): Int {
    val columns = fitting.toInt().coerceIn(1, count.coerceAtLeast(1))
    val leavesOne = columns > 1 && count % columns == 1
    return if (leavesOne && count % 2 == 0) count / 2 else columns
}
