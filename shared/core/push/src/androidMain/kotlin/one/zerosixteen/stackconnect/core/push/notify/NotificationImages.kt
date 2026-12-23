package one.zerosixteen.stackconnect.core.push.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.push.R

/** The icons of the apps already on this device: a notification never waits for the network. The app binds it. */
fun interface AppIcons {
    suspend fun bitmap(accountId: String, appId: String): Bitmap?
}

internal class NotificationImages(private val context: Context, private val icons: AppIcons?) {
    suspend fun bitmap(image: NotificationImage?): Bitmap? = when (image) {
        is NotificationImage.App -> icons?.bitmap(image.accountId, image.appId)
        is NotificationImage.Host -> letters(CodeHostKind.fromRaw(image.name))
        null -> null
    }

    /** The app shows letters instead of the logos of the hosts, here too. */
    private fun letters(host: CodeHostKind): Bitmap? {
        val text = when (host) {
            CodeHostKind.GITHUB -> "GH"
            CodeHostKind.GITLAB -> "GL"
            CodeHostKind.AZURE_DEV_OPS -> "AZ"
            CodeHostKind.UNKNOWN -> return null
        }
        val size = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)
        val bitmap = createBitmap(size, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val canvas = Canvas(bitmap)
        paint.color = ContextCompat.getColor(context, R.color.push_brand)
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = ContextCompat.getColor(context, R.color.push_on_brand)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = size * TEXT_SHARE
        canvas.drawText(text, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        return bitmap
    }

    private companion object {
        const val TEXT_SHARE = 0.42f
    }
}
