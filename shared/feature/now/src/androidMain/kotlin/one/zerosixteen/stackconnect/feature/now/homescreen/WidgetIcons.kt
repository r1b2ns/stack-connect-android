package one.zerosixteen.stackconnect.feature.now.homescreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap

/** The icons of the apps, small and round: a widget has room for little, and its pictures count against a limit. */
internal class WidgetIcons(private val context: Context) {
    /** From what is on the device only. */
    suspend fun cached(apps: List<HomeScreenApp>): Map<HomeScreenApp, Bitmap> =
        apps.mapNotNull { app -> app.iconUrl?.let { read(it, CachePolicy.DISABLED) }?.let { app to it } }.toMap()

    /** For a launcher, which cuts its own shape out of it: around the icon its edge goes on. */
    suspend fun launcherIcon(app: HomeScreenApp): IconCompat? {
        val icon = app.iconUrl?.let { bitmap(it, CachePolicy.DISABLED, LAUNCHER_DP) } ?: return null
        val margin = icon.width / 4f
        val full = createBitmap((icon.width + 2 * margin).toInt(), (icon.height + 2 * margin).toInt())
        val edge = BitmapShader(icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        edge.setLocalMatrix(Matrix().apply { setTranslate(margin, margin) })
        Canvas(full).drawPaint(Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = edge })
        return IconCompat.createWithAdaptiveBitmap(full)
    }

    suspend fun load(apps: List<HomeScreenApp>) = apps.mapNotNull { it.iconUrl }.distinct().forEach { url ->
        val _ = read(url, CachePolicy.ENABLED)
    }

    private suspend fun read(url: String, network: CachePolicy): Bitmap? = bitmap(url, network, SIZE_DP)?.rounded()

    private suspend fun bitmap(url: String, network: CachePolicy, sizeDp: Int): Bitmap? {
        val size = (sizeDp * context.resources.displayMetrics.density).toInt()
        val request = ImageRequest
            .Builder(context)
            .data(url)
            .size(size)
            .networkCachePolicy(network)
            // Another process draws it.
            .allowHardware(false)
            .build()
        return SingletonImageLoader
            .get(context)
            .execute(request)
            .image
            ?.toBitmap(size, size)
    }

    private fun Bitmap.rounded(): Bitmap {
        val source = this
        val target = createBitmap(width, height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val radius = width * CORNER
        Canvas(target).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
        return target
    }

    private companion object {
        const val SIZE_DP = 36

        /** What is never cut of the 108 dp of an adaptive icon. */
        const val LAUNCHER_DP = 72
        const val CORNER = 0.22f
    }
}
