@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalWideMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import org.jetbrains.compose.resources.DrawableResource

/**
 * One screen: its bar, its content edge to edge and its snackbars.
 *
 * Give the padding to the content: as `contentPadding` of a lazy list, so that rows scroll behind the bars.
 *
 * @param topBar gets the scroll behavior its kind of bar needs, see [ScreenKind].
 * @param syncLabel what is syncing, `null` when nothing is: a thin line under the bar.
 * @param fillsWidth for content that uses a wide window: columns, panes, code. A list keeps to [Sizes.maxListWidth].
 */
@Composable
fun StackScaffold(
    topBar: @Composable (TopAppBarScrollBehavior) -> Unit,
    modifier: Modifier = Modifier,
    kind: ScreenKind = ScreenKind.DETAIL,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
    syncLabel: String? = null,
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    fillsWidth: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = when (kind) {
        ScreenKind.TOP_LEVEL -> TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        ScreenKind.DETAIL -> TopAppBarDefaults.pinnedScrollBehavior()
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column {
                topBar(scrollBehavior)
                // The line keeps its height, so the content does not jump when a sync starts.
                Box(Modifier.fillMaxWidth().height(SYNC_LINE)) {
                    if (syncLabel != null) {
                        // The indicator would tell TalkBack it is taller than it is, over the buttons of the bar.
                        Box(
                            Modifier.clearAndSetSemantics {
                                contentDescription = syncLabel
                                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                            },
                        ) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    }
                }
            }
        },
        bottomBar = { BottomBarSlot(MaterialTheme.colorScheme.surface, WindowInsets.safeDrawing, bottomBar) },
        snackbarHost = { SnackbarHost(snackbar.host) },
        floatingActionButton = floatingActionButton,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        BoxWithConstraints(propagateMinConstraints = true) {
            val direction = LocalLayoutDirection.current
            val width = maxWidth - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction)
            val margin = (width - Sizes.maxListWidth) / 2
            CompositionLocalProvider(LocalWideMargin provides margin.takeIf { !fillsWidth && it > Spacing.xl }) { content(padding) }
        }
    }
}

/**
 * The bar at the end of a screen, opaque because the content scrolls behind it. A bar that shows nothing leaves the room
 * of [insets]: Material takes any bar for one that has it, and puts the button and the snackbar under the system bar.
 */
@Composable
internal fun BottomBarSlot(color: Color, insets: WindowInsets, bar: @Composable () -> Unit) = Layout(
    content = { Surface(color = color, content = bar) },
) { measurables, constraints ->
    val placeable = measurables.single().measure(constraints)
    val height = if (placeable.height == 0) insets.getBottom(this) else placeable.height
    layout(placeable.width, height) { placeable.place(0, 0) }
}

private val SYNC_LINE = 4.dp

/** A top-level screen or a hub has a large title that gets small. Everything else has a small one that stays. */
enum class ScreenKind { TOP_LEVEL, DETAIL }

/** Padding of a list in a [StackScaffold], with more room at the end for a floating button. */
fun PaddingValues.withExtra(top: Dp = 0.dp, bottom: Dp = 0.dp): PaddingValues = object : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = this@withExtra.calculateLeftPadding(layoutDirection)

    override fun calculateRightPadding(layoutDirection: LayoutDirection) = this@withExtra.calculateRightPadding(layoutDirection)

    override fun calculateTopPadding() = this@withExtra.calculateTopPadding() + top

    override fun calculateBottomPadding() = this@withExtra.calculateBottomPadding() + bottom
}

/** The snackbars of one screen, one at a time: a new one replaces the one on screen. */
@Stable
class StackSnackbarState internal constructor(internal val host: SnackbarHostState) {
    /** A result. It leaves on its own. */
    suspend fun show(message: String) {
        host.currentSnackbarData?.dismiss()
        host.showSnackbar(message)
    }

    /** With something to do about it: stays until the user acts. Returns whether they did. */
    suspend fun show(message: String, actionText: String): Boolean {
        host.currentSnackbarData?.dismiss()
        val result = host.showSnackbar(message, actionText, withDismissAction = true, SnackbarDuration.Indefinite)
        return result == SnackbarResult.ActionPerformed
    }
}

@Composable
fun rememberStackSnackbarState(): StackSnackbarState = remember { StackSnackbarState(SnackbarHostState()) }

/** For a bottom sheet: the snackbars of the screen are behind it. */
@Composable
fun StackSnackbarHost(state: StackSnackbarState, modifier: Modifier = Modifier) = SnackbarHost(state.host, modifier)

/**
 * The one creation action of a screen. Not for a screen whose main action is in a bar. With large text on a phone its
 * name would cover half of a row: only the plus stays, see https://m3.material.io/components/extended-fab/guidelines
 */
@Composable
fun StackFab(text: String, icon: DrawableResource, onClick: () -> Unit, modifier: Modifier = Modifier, isExtended: Boolean = true) {
    ExtendedFloatingActionButton(
        text = { Text(text) },
        // Material hides the text from TalkBack, also while it shows: the icon has to say it.
        icon = { StackIcon(icon, contentDescription = text) },
        onClick = onClick,
        modifier = modifier,
        expanded = isExtended && !(isLargeText && currentWidthClass() == WidthClass.COMPACT),
    )
}

/** The content of a form or a text: not wider than a line can be read, above the keyboard. */
@Composable
fun StackFormColumn(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .consumeWindowInsets(padding)
            .imePadding()
            .verticalScroll(scroll)
            .padding(padding)
            .padding(horizontal = screenMargin(), vertical = Spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
            Column(
                Modifier.widthIn(max = Sizes.maxContentWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields),
                content = content,
            )
        }
    }
}

/** Does something before the screen closes, with the back gesture included. */
@Composable
fun StackBackHandler(isEnabled: Boolean = true, onBack: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isEnabled, onBackCompleted = onBack)
}
