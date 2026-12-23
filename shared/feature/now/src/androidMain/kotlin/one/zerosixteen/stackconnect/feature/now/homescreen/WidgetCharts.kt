package one.zerosixteen.stackconnect.feature.now.homescreen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap

/** Widgets have no canvas: a chart is a picture in white, which the widget tints for the light and for the dark theme. */
internal object WidgetCharts {
    /** One bar for each value, from the bottom. One of zero is a line, so that a quiet minute is not a missing one. */
    fun bars(values: List<Long>, width: Int, height: Int): Bitmap = draw(width, height) { paint ->
        val largest = values.max().coerceAtLeast(1).toFloat()
        val step = width.toFloat() / values.size
        val gap = step * GAP
        values.forEachIndexed { index, value ->
            val top = height - (value / largest * height).coerceAtLeast(height * MIN_BAR)
            val left = index * step + gap / 2
            drawRoundRect(left, top, left + step - gap, height.toFloat(), step / 4, step / 4, paint)
        }
    }

    /** From the smallest value to the largest: a change matters more here than the distance to zero. */
    fun line(values: List<Long>, width: Int, height: Int, stroke: Float): Bitmap = draw(width, height) { paint ->
        val low = values.min()
        val range = (values.max() - low).coerceAtLeast(1).toFloat()
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = stroke + index * (width - 2 * stroke) / (values.size - 1)
            val y = height - stroke - (value - low) / range * (height - 2 * stroke)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        drawPath(path, paint)
    }

    private fun draw(width: Int, height: Int, content: Canvas.(Paint) -> Unit): Bitmap {
        val bitmap = createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
        Canvas(bitmap).content(Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        return bitmap
    }

    private const val GAP = 0.3f
    private const val MIN_BAR = 0.04f
}
