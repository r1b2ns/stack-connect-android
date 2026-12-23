package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

/** A dialog that can take the whole window and draws behind the system bars. Its content pads the insets. */
internal expect fun fullScreenDialogProperties(dismissOnBackPress: Boolean = true): DialogProperties

/** Inside a dialog that fills the window: the icons of the system bars follow the theme, not the dim behind it. */
@Composable
internal expect fun FullScreenDialogSystemBars()
