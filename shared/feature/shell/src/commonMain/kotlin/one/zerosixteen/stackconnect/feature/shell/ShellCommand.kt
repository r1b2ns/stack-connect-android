package one.zerosixteen.stackconnect.feature.shell

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination

internal sealed interface ShellCommand {
    data object Find : ShellCommand

    data class Go(val tab: TopLevelDestination) : ShellCommand
}

/** Ctrl+F, Ctrl+1 to 4 for the tabs in their order, and Ctrl+comma for Settings. On a Mac with Command. */
internal fun shellCommand(event: KeyEvent): ShellCommand? {
    val hasModifier = (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed && !event.isShiftPressed
    if (event.type != KeyEventType.KeyDown || !hasModifier) return null
    return when (event.key) {
        Key.F -> ShellCommand.Find
        Key.One -> ShellCommand.Go(TopLevelDestination.NOW)
        Key.Two -> ShellCommand.Go(TopLevelDestination.PROJECTS)
        Key.Three -> ShellCommand.Go(TopLevelDestination.AUTHENTICATOR)
        Key.Four, Key.Comma -> ShellCommand.Go(TopLevelDestination.SETTINGS)
        else -> null
    }
}
