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
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.find
import one.zerosixteen.stackconnect.core.resources.new_project
import one.zerosixteen.stackconnect.core.resources.projects_04e2
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.settings

internal sealed interface ShellCommand {
    data object Find : ShellCommand

    data object Refresh : ShellCommand

    data object NewProject : ShellCommand

    data class Go(val tab: TopLevelDestination) : ShellCommand
}

/**
 * Ctrl+F, Ctrl+R for a sync of every account, Ctrl+N for a new project, Ctrl+1 to 4 for the tabs in their order, and
 * Ctrl+comma for Settings. On a Mac with Command.
 */
internal fun shellCommand(event: KeyEvent): ShellCommand? {
    val hasModifier = (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed && !event.isShiftPressed
    if (event.type != KeyEventType.KeyDown || !hasModifier) return null
    return when (event.key) {
        Key.F -> ShellCommand.Find
        Key.R -> ShellCommand.Refresh
        Key.N -> ShellCommand.NewProject
        Key.One -> ShellCommand.Go(TopLevelDestination.NOW)
        Key.Two -> ShellCommand.Go(TopLevelDestination.PROJECTS)
        Key.Three -> ShellCommand.Go(TopLevelDestination.AUTHENTICATOR)
        Key.Four, Key.Comma -> ShellCommand.Go(TopLevelDestination.SETTINGS)
        else -> null
    }
}

/** With Ctrl. */
data class KeyboardShortcut(val title: UiText, val key: Char)

/** What Android lists when the user asks for the keyboard shortcuts of the app: the same as [shellCommand]. */
val shellShortcuts: List<KeyboardShortcut> = listOf(
    KeyboardShortcut(UiText.of(Res.string.find), 'f'),
    KeyboardShortcut(UiText.of(Res.string.refresh), 'r'),
    KeyboardShortcut(UiText.of(Res.string.new_project), 'n'),
    KeyboardShortcut(UiText.Plain("Now"), '1'),
    KeyboardShortcut(UiText.of(Res.string.projects_04e2), '2'),
    KeyboardShortcut(UiText.of(Res.string.authenticator), '3'),
    KeyboardShortcut(UiText.of(Res.string.settings), '4'),
)
