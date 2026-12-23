package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons

/**
 * Dragging the rows of a lazy list by a handle. The rows need keys.
 *
 * ```
 * val reorder = rememberStackReorderState(list, canMove = { from, to -> … }, onMove = …, onDrop = …)
 * StackRow(Modifier.stackReorderItem(reorder, key), trailing = { StackReorderHandle(reorder, key, label, actions) })
 * ```
 */
@Stable
class StackReorderState internal constructor(
    internal val list: LazyListState,
    private val canMove: (from: Any, to: Any) -> Boolean,
    private val onMove: (from: Any, to: Any) -> Unit,
    private val onDrop: () -> Unit,
) {
    internal var dragged by mutableStateOf<Any?>(null)
        private set
    internal var offset by mutableFloatStateOf(0f)
        private set

    private fun item(key: Any?): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    internal fun start(key: Any) {
        dragged = key
        offset = 0f
    }

    internal fun drag(distance: Float) {
        val key = dragged ?: return
        offset += distance
        val moving = item(key) ?: return
        val center = moving.offset + offset + moving.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != key && center >= it.offset && center <= it.offset + it.size && canMove(key, it.key)
        } ?: return
        // A taller row must not jump back at once: move only when the center passed the middle of the other one.
        val middle = target.offset + target.size / 2f
        if (if (target.index > moving.index) center < middle else center > middle) return
        onMove(key, target.key)
        // The row takes the place of the other one: keep it under the finger.
        offset -=
            if (target.index > moving.index) (target.size + target.offset - moving.size - moving.offset) else target.offset - moving.offset
    }

    internal fun drop() {
        if (dragged == null) return
        dragged = null
        offset = 0f
        onDrop()
    }

    /** How far a row at the edge of the list pulls it, in pixels for one step. */
    internal fun pull(): Float {
        val moving = item(dragged) ?: return 0f
        val start = moving.offset + offset - list.layoutInfo.viewportStartOffset
        val end = moving.offset + offset + moving.size - list.layoutInfo.viewportEndOffset
        return if (start < 0) start.coerceAtLeast(-MAX_PULL) else end.coerceIn(0f, MAX_PULL)
    }

    private companion object {
        const val MAX_PULL = 24f
    }
}

@Composable
fun rememberStackReorderState(
    list: LazyListState,
    canMove: (from: Any, to: Any) -> Boolean,
    onMove: (from: Any, to: Any) -> Unit,
    onDrop: () -> Unit,
): StackReorderState {
    val currentCanMove by rememberUpdatedState(canMove)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val state = remember(list) {
        StackReorderState(list, { from, to -> currentCanMove(from, to) }, { from, to -> currentOnMove(from, to) }, { currentOnDrop() })
    }
    LaunchedEffect(state, state.dragged) {
        while (state.dragged != null) {
            val moved = list.scrollBy(state.pull())
            if (moved != 0f) state.drag(moved)
            delay(FRAME_MILLIS)
        }
    }
    return state
}

private const val FRAME_MILLIS = 16L

/** The row under the finger is drawn above the others. */
fun Modifier.stackReorderItem(state: StackReorderState, key: Any): Modifier {
    val isDragged = state.dragged == key
    return zIndex(if (isDragged) 1f else 0f).graphicsLayer { translationY = if (isDragged) state.offset else 0f }
}

/** Drag it, or tap it for the menu that does the same step by step. [actions] are "Move up" and "Move down". */
@Composable
fun StackReorderHandle(
    state: StackReorderState,
    key: Any,
    label: String,
    actions: List<StackAction>,
    modifier: Modifier = Modifier,
) {
    var isOpen by remember { mutableStateOf(false) }
    Box(
        modifier.pointerInput(state, key) {
            detectDragGestures(
                onDragStart = { state.start(key) },
                onDragEnd = state::drop,
                onDragCancel = state::drop,
            ) { change, distance ->
                change.consume()
                state.drag(distance.y)
            }
        },
    ) {
        StackIconButton(StackIcons.DragHandle, label, onClick = { isOpen = true })
        StackMenu(isOpen, onDismiss = { isOpen = false }, listOf(actions))
    }
}
