package one.zerosixteen.stackconnect.core.designsystem.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalIsDarkTheme
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * The series of a chart, in this order and never again from the start: a seventh series is "Other" or another chart.
 * A series keeps its color when a filter hides the others. Checked on `surfaceContainerLow` of both brand schemes
 * for color blindness and 3:1. Statuses use their own colors, never one of these.
 */
object ChartColors {
    val light: List<Color> =
        listOf(Color(0xFF257DE0), Color(0xFFD9591A), Color(0xFF00917A), Color(0xFFA87400), Color(0xFFCF4F8A), Color(0xFF6A4CE2))
    val dark: List<Color> =
        listOf(Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05), Color(0xFFE24D8B), Color(0xFF9887EF))

    val current: List<Color>
        @Composable
        @ReadOnlyComposable
        get() = if (LocalIsDarkTheme.current) dark else light
}

/** @param color `null`: the color of its place in [ChartColors]. */
@Immutable
data class ChartSeries(val name: String, val values: List<Double>, val color: Color? = null)

/** A round number above [max], so that the grid lines have readable values. */
internal fun niceCeiling(max: Double): Double {
    if (max <= 0.0 || !max.isFinite()) return 1.0
    val magnitude = 10.0.pow(floor(log10(max)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * magnitude >= max * (1 - TOLERANCE) }
    return step * magnitude
}

private const val TOLERANCE = 1e-9
