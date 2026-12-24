package one.zerosixteen.stackconnect.core.fakedata

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Whether a point belongs to a drawing. The middle is 0, and the icon goes from -1 to 1. */
private typealias Glyph = (x: Double, y: Double) -> Boolean

/** Own shapes for the symbols the demo apps are named after: the ones of the seeds belong to Apple. */
internal object FakeGlyphs {
    private val dot: Glyph = { x, y -> hypot(x, y) < 0.42 }

    private val mountains: Glyph = { x, y ->
        val peak = y - 1.15 * abs(x - 0.14) > -0.46
        val hill = y - 1.15 * abs(x + 0.34) > -0.1
        y < 0.38 && (peak || hill)
    }

    private val pie: Glyph = { x, y ->
        val isSlice = x > 0.02 && y < -0.02
        if (isSlice) x > 0.08 && y < -0.08 && hypot(x - 0.08, y + 0.08) < 0.44 else hypot(x, y) < 0.46
    }

    private val grid: Glyph = { x, y -> box(abs(x) - 0.25, abs(y) - 0.25, 0.19, 0.19, 0.06) }

    private val television: Glyph = { x, y ->
        val star = sqrt(abs(x)) + sqrt(abs(y + 0.08)) < 0.5
        (box(x, y + 0.08, 0.52, 0.34, 0.08) && !star) || box(x, y - 0.4, 0.24, 0.04, 0.03)
    }

    private val timer: Glyph = { x, y ->
        val center = y - 0.05
        val isHand = x <= 0.03 && center <= 0.03 && x > -0.24 && abs(x - center) < 0.07
        hypot(x, center) in 0.36..0.46 || isHand || box(x, y + 0.52, 0.12, 0.045, 0.03)
    }

    private val tram: Glyph = { x, y ->
        val isWindow = box(x, y + 0.14, 0.2, 0.14, 0.03)
        val isLight = hypot(abs(x) - 0.15, y - 0.2) < 0.055
        (box(x, y, 0.31, 0.42, 0.12) && !isWindow && !isLight) || box(x, y - 0.5, 0.26, 0.035, 0.03)
    }

    private val waves: Glyph = { x, y ->
        abs(x) < 0.5 && listOf(-0.26, 0.0, 0.26).any { abs(y - it - 0.07 * sin(x * 12)) < 0.055 }
    }

    private val leaf: Glyph = { x, y ->
        // Along the leaf and across it.
        val along = (x - y) / sqrt(2.0)
        val across = (x + y) / sqrt(2.0)
        val isBlade = hypot(along, abs(across) + 0.32) < 0.6
        (isBlade && !(abs(across) < 0.025 && along < 0.3)) || (abs(across) < 0.03 && along in -0.72..-0.5)
    }

    private val bolt: Glyph = { x, y ->
        val isUpper = y in -0.5..0.08 && x > -0.3 - (y + 0.02) * 0.55 - 0.02 && x < 0.18 - (y + 0.5) * 0.3
        val isLower = y in -0.08..0.5 && x < 0.3 - (y + 0.06) * 0.75 && x > -0.16 + (0.5 - y) * 0.12 - 0.04 && x > -0.06 - (y - 0.0) * 0.2
        isUpper || isLower
    }

    private val all = mapOf(
        "mountain.2.fill" to mountains,
        "chart.pie.fill" to pie,
        "square.grid.2x2.fill" to grid,
        "sparkles.tv.fill" to television,
        "timer" to timer,
        "tram.fill" to tram,
        "water.waves" to waves,
        "leaf.fill" to leaf,
        "bolt.car.fill" to bolt,
    )

    /** How much of the pixel at [x], [y] is drawn, in percent, on an icon with [size] pixels a side. */
    fun coverage(symbol: String?, x: Int, y: Int, size: Int): Int {
        val glyph = all[symbol] ?: dot
        val hits = (0 until SAMPLES * SAMPLES).count { sample ->
            glyph(place(x, sample % SAMPLES, size), place(y, sample / SAMPLES, size))
        }
        return hits * 100 / (SAMPLES * SAMPLES)
    }

    private fun place(pixel: Int, sample: Int, size: Int) = (pixel + (sample + 0.5) / SAMPLES) * 2 / size - 1

    /** A box with round corners around the middle: half of its [width] and [height], and the [radius] of a corner. */
    private fun box(x: Double, y: Double, width: Double, height: Double, radius: Double): Boolean {
        val outX = maxOf(abs(x) - width + radius, 0.0)
        val outY = maxOf(abs(y) - height + radius, 0.0)
        return hypot(outX, outY) <= radius
    }

    private const val SAMPLES = 4
}
