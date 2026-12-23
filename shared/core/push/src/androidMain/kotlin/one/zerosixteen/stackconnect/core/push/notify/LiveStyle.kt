package one.zerosixteen.stackconnect.core.push.notify

import android.app.Notification
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import one.zerosixteen.stackconnect.core.push.R
import one.zerosixteen.stackconnect.core.push.live.LiveIcon
import one.zerosixteen.stackconnect.core.push.live.LiveNotification
import one.zerosixteen.stackconnect.core.push.live.LiveTone
import one.zerosixteen.stackconnect.core.resources.resolve
import kotlin.math.roundToInt

/**
 * How something followed looks. From Android 16 it is a Live Update: a bar with a part for each stage, in the status bar and
 * on the lock screen too. Before that it is an ongoing notification with a plain bar.
 */
internal class LiveStyle(private val context: Context) {
    suspend fun apply(builder: NotificationCompat.Builder, live: LiveNotification) {
        val status = live.status.resolve()
        builder
            .setSmallIcon(live.icon.drawable)
            .setColor(live.tone.color)
            .setContentText(withPlace(status, live.subText.resolve()))
            .setOngoing(!live.isFinal)
            .setCategory(if (live.isFinal) Notification.CATEGORY_STATUS else Notification.CATEGORY_PROGRESS)
        val since = live.since
        if (since == null) {
            builder.setShowWhen(live.isFinal)
        } else {
            builder.setWhen(since.toEpochMilliseconds()).setShowWhen(true).setUsesChronometer(true)
        }
        live.timeout?.let { builder.setTimeoutAfter(it.inWholeMilliseconds) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setStyle(progressStyle(live))
            // Only what goes on belongs in the status bar.
            builder.setRequestPromotedOngoing(!live.isFinal)
            // With a clock, the time that passes says more than the word.
            if (since == null) builder.setShortCriticalText(live.chip.resolve())
        } else {
            // No summary: with a progress bar it is on the line of the title when small, and cuts it.
            val lines = listOf(status) + live.details.map { it.resolve() } + live.subText.resolve()
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(lines.filter { it.isNotEmpty() }.joinToString("\n")))
            if (!live.isFinal) builder.setProgress(MAX, ((live.progress ?: 0.0) * MAX).roundToInt(), live.progress == null)
        }
    }

    private fun progressStyle(live: LiveNotification): NotificationCompat.ProgressStyle {
        val style = NotificationCompat.ProgressStyle().setStyledByProgress(true)
        live.segments.forEach { style.addProgressSegment(NotificationCompat.ProgressStyle.Segment(MAX).setColor(it.tone.color)) }
        val progress = live.progress
        if (progress == null) {
            style.setProgressIndeterminate(true)
        } else {
            style.setProgress((progress * live.segments.size * MAX).roundToInt())
        }
        return style
    }

    private val LiveTone.color: Int
        get() = ContextCompat.getColor(
            context,
            when (this) {
                LiveTone.DONE -> R.color.push_done
                LiveTone.RUNNING -> R.color.push_running
                LiveTone.FAILED -> R.color.push_failed
                LiveTone.ATTENTION -> R.color.push_attention
                LiveTone.PENDING -> R.color.push_pending
            },
        )

    private val LiveIcon.drawable: Int
        get() = when (this) {
            LiveIcon.QUEUED -> R.drawable.push_ic_queued
            LiveIcon.RUNNING -> R.drawable.push_ic_running
            LiveIcon.WAITING -> R.drawable.push_ic_waiting
            LiveIcon.PASSED -> R.drawable.push_ic_passed
            LiveIcon.FAILED -> R.drawable.push_ic_failed
            LiveIcon.STOPPED -> R.drawable.push_ic_stopped
            LiveIcon.IN_REVIEW -> R.drawable.push_ic_in_review
        }

    private companion object {
        /** The length of one segment. */
        const val MAX = 100
    }
}
