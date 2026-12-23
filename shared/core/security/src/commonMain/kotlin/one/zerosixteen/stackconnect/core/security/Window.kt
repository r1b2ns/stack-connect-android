package one.zerosixteen.stackconnect.core.security

import androidx.compose.runtime.Composable

/**
 * While it is on screen, the window cannot be captured, recorded or seen in the list of recent apps. Its dialogs and
 * sheets neither. For screens that show codes or passwords.
 */
@Composable
expect fun ProtectedWindow()

/** Puts the app in the background without closing it, `null` where a window does not do that. */
@Composable
expect fun rememberSendToBackground(): (() -> Unit)?
