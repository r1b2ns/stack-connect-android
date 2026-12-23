package one.zerosixteen.stackconnect.core.designsystem.analytics

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberIsChangingConfiguration(): () -> Boolean {
    val activity = LocalActivity.current
    return { activity?.isChangingConfigurations == true }
}
