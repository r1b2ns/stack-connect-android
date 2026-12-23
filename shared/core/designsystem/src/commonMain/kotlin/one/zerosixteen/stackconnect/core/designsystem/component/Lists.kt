@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing

/** Also offer "Refresh" in the menu of the screen: a pull is not possible with TalkBack or a keyboard. */
@Composable
fun StackPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(isRefreshing, onRefresh, modifier.fillMaxSize(), content = content)
}

/**
 * A [StackRow] that can be swiped, one action per direction. The same actions must be reachable without the gesture: the
 * row gives them to TalkBack, and the screen shows them in a [StackOverflowMenu] or in the detail.
 *
 * The row comes back after the swipe: a destructive action asks or offers Undo.
 */
@Composable
fun StackSwipeRow(
    modifier: Modifier = Modifier,
    startAction: StackAction? = null,
    endAction: StackAction? = null,
    content: @Composable () -> Unit,
) {
    // Not saved: a row that Undo brings back would still be swiped, and its action would run again.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    val scope = rememberCoroutineScope()
    val actions = listOfNotNull(startAction, endAction).filter { it.isEnabled }
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> startAction?.let { SwipeBackground(it, Arrangement.Start) }
                SwipeToDismissBoxValue.EndToStart -> endAction?.let { SwipeBackground(it, Arrangement.End) }
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        modifier = modifier,
        enableDismissFromStartToEnd = startAction?.isEnabled == true,
        enableDismissFromEndToStart = endAction?.isEnabled == true,
        onDismiss = { direction ->
            scope.launch { state.reset() }
            if (direction == SwipeToDismissBoxValue.StartToEnd) startAction?.onClick?.invoke() else endAction?.onClick?.invoke()
        },
    ) { CompositionLocalProvider(LocalSwipeActions provides actions, content = content) }
}

/**
 * The actions of the swipe around a row, for the row to give to TalkBack. They have to be on the element that gets the
 * focus, and the box that is swiped is not one: https://developer.android.com/develop/ui/compose/accessibility/semantics
 */
internal val LocalSwipeActions = compositionLocalOf { emptyList<StackAction>() }

internal fun Modifier.swipeActions(actions: List<StackAction>): Modifier = if (actions.isEmpty()) {
    this
} else {
    semantics {
        customActions = actions.map { action ->
            CustomAccessibilityAction(action.label) {
                action.onClick()
                true
            }
        }
    }
}

@Composable
private fun RowScope.SwipeBackground(action: StackAction, arrangement: Arrangement.Horizontal) {
    val scheme = MaterialTheme.colorScheme
    val container = if (action.isDestructive) scheme.errorContainer else scheme.secondaryContainer
    val content = if (action.isDestructive) scheme.onErrorContainer else scheme.onSecondaryContainer
    Row(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(container)
            .padding(horizontal = Spacing.xl)
            .clearAndSetSemantics { },
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (action.icon != null) StackIcon(action.icon, contentDescription = null, tint = content)
        Text(action.label, Modifier.padding(start = Spacing.s), style = MaterialTheme.typography.labelLarge, color = content)
    }
}
