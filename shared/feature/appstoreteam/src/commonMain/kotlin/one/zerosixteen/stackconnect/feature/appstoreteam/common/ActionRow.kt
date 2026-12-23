package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.syncing
import org.jetbrains.compose.resources.stringResource

/**
 * A row with things to do: a menu at its end and on a long press, and the most common one as a swipe.
 *
 * @param swipe towards the start of the row, [startSwipe] towards its end. Offered only while they are among the [actions].
 */
@Composable
internal fun ActionRow(
    actions: List<StackAction>,
    action: RowAction,
    position: RowPosition,
    name: String,
    modifier: Modifier = Modifier,
    swipe: StackAction? = null,
    startSwipe: StackAction? = null,
    isBusy: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    StackSwipeRow(
        modifier,
        startAction = startSwipe?.takeIf { it in actions && it.isEnabled },
        endAction = swipe?.takeIf { it in actions },
    ) {
        Box {
            StackRow(
                action = action,
                position = position,
                leading = leading,
                trailing = when {
                    isBusy -> ({ StackProgress(stringResource(Res.string.syncing)) })
                    actions.isEmpty() -> null
                    else -> ({ StackOverflowMenu(listOf(actions)) })
                },
                supporting = supporting,
                onLongClick = if (actions.isEmpty()) null else ({ isMenuOpen = true }),
                onLongClickLabel = stringResource(Res.string.android_more_options),
                title = title,
                name = name,
            )
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(actions))
            }
        }
    }
}

/** Keeps the last row clear of the floating button. */
internal val FabSpace = 88.dp
