package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Composable

/** The desktop app has no push. */
@Composable
actual fun rememberNotificationQuestion(onAnswer: (Boolean) -> Unit): NotificationQuestion = NothingToAsk

private object NothingToAsk : NotificationQuestion {
    override val isNeeded = false

    override fun ask() = Unit
}
