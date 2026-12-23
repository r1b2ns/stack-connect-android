@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.close
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** An action of an app bar or of a menu. */
@Immutable
data class StackAction(
    val label: String,
    val icon: DrawableResource? = null,
    val isEnabled: Boolean = true,
    val isDestructive: Boolean = false,
    /** Set for a choice: the menu shows a check. */
    val isChecked: Boolean? = null,
    /** What waits behind an icon of the app bar. The label says it in words too. */
    val badgeCount: Int = 0,
    val onClick: () -> Unit,
)

/**
 * The bar of a detail or a form. It stays while the content scrolls and fills with color.
 *
 * @param onBack `null` when there is nothing to go back to: a detail pane beside its list.
 * @param actions one, two at most. The rest goes in [menu], for rare actions only.
 * @param isClose the arrow becomes a cross: the first step of a flow that covers the app.
 */
@Composable
fun StackTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: List<StackAction> = emptyList(),
    menu: List<List<StackAction>> = emptyList(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
    isClose: Boolean = false,
) {
    val hasOneLine = subtitle != null || isLargeText
    TopAppBar(
        title = { BarTitle(title, maxLines = if (hasOneLine) 1 else 2) },
        subtitle = { if (subtitle != null) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier.namesPane(title),
        navigationIcon = {
            if (onBack != null) {
                if (isClose) {
                    CloseButton(onBack)
                } else {
                    BackButton(onBack)
                }
            }
        },
        actions = { BarActions(actions, menu) },
        expandedHeight = smallBarHeight(subtitle != null),
        windowInsets = barInsets(),
        scrollBehavior = scrollBehavior,
    )
}

/** The bar of a top-level screen or a hub: its large title gets small as the content scrolls. */
@Composable
fun StackLargeTopAppBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: List<StackAction> = emptyList(),
    menu: List<List<StackAction>> = emptyList(),
) {
    val collapsedHeight = smallBarHeight(subtitle != null)
    MediumFlexibleTopAppBar(
        title = { BarTitle(title, maxLines = 1) },
        modifier = modifier.namesPane(title),
        subtitle = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        navigationIcon = { if (onBack != null) BackButton(onBack) },
        actions = { BarActions(actions, menu) },
        collapsedHeight = collapsedHeight,
        expandedHeight = collapsedHeight + largeTitleHeight(subtitle != null),
        windowInsets = barInsets(),
        scrollBehavior = scrollBehavior,
    )
}

/** On its last line it gets smaller before it is cut: a word at twice the size may not fit beside the buttons. */
@Composable
internal fun BarTitle(title: String, maxLines: Int) {
    val size = LocalTextStyle.current.fontSize
    Text(
        title,
        Modifier.semantics { heading() },
        autoSize = if (maxLines == 1) TextAutoSize.StepBased(MIN_TITLE_SIZE, maxOf(size, MIN_TITLE_SIZE, compareBy { it.value })) else null,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}

private val MIN_TITLE_SIZE = 16.sp

/** The bars of Material have a fixed height, which cuts the second line of large text. */
@Composable
internal fun smallBarHeight(hasSubtitle: Boolean): Dp {
    val lines = MaterialTheme.typography.run { listOfNotNull(titleLarge, labelMedium.takeIf { hasSubtitle }) }
    return maxOf(TopAppBarDefaults.MediumAppBarCollapsedHeight, heightOf(lines) + Spacing.s)
}

@Composable
private fun largeTitleHeight(hasSubtitle: Boolean): Dp {
    val default = TopAppBarDefaults.run {
        val expanded = if (hasSubtitle) {
            MediumFlexibleAppBarWithSubtitleExpandedHeight
        } else {
            MediumFlexibleAppBarWithoutSubtitleExpandedHeight
        }
        expanded - MediumAppBarCollapsedHeight
    }
    return maxOf(
        default,
        heightOf(MaterialTheme.typography.run { listOfNotNull(headlineMedium, labelLarge.takeIf { hasSubtitle }) }) + Spacing.s,
    )
}

@Composable
private fun heightOf(
    lines: List<TextStyle>,
): Dp = with(LocalDensity.current) { lines.fold(0.dp) { sum, line -> sum + line.lineHeight.toDp() } }

/** Replaces the app bar while items are selected. Back leaves the selection first: see [StackBackHandler]. */
@Composable
fun StackSelectionTopAppBar(
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: List<StackAction> = emptyList(),
    menu: List<List<StackAction>> = emptyList(),
) {
    TopAppBar(
        title = { Text(count.toString(), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) },
        modifier = modifier,
        navigationIcon = { CloseButton(onClose) },
        actions = { BarActions(actions, menu) },
        windowInsets = barInsets(),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    )
}

/** A screen is a part of one window: without this TalkBack says nothing when another one takes its place. */
internal fun Modifier.namesPane(title: String): Modifier = semantics { paneTitle = title }

/** On a wide window the content has a wider margin: the bar moves in as much, so the title stays above it. */
@Composable
private fun barInsets(): WindowInsets {
    val extra = screenMargin() - Spacing.l
    return TopAppBarDefaults.windowInsets.add(WindowInsets(left = extra, right = extra))
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    StackIconButton(StackIcons.ArrowBack, stringResource(Res.string.back), onBack)
}

@Composable
private fun CloseButton(onClose: () -> Unit) = StackIconButton(StackIcons.Close, stringResource(Res.string.close), onClose)

private fun badgeText(count: Int): String = if (count > MAX_BADGE) "$MAX_BADGE+" else "$count"

private const val MAX_BADGE = 99

internal const val BADGE_TAG = "badge"

@Composable
private fun BarActions(actions: List<StackAction>, menu: List<List<StackAction>>) {
    actions.forEach { action ->
        if (action.icon == null) {
            StackButton(action.label, action.onClick, emphasis = ButtonEmphasis.TEXT, enabled = action.isEnabled)
        } else {
            val button = @Composable { StackIconButton(action.icon, action.label, action.onClick, enabled = action.isEnabled) }
            if (action.badgeCount == 0) {
                button()
            } else {
                Box(contentAlignment = Alignment.Center) {
                    button()
                    // The badge belongs to the icon. On the target around it, it would leave the bar at large text.
                    BadgedBox({ Badge(Modifier.clearAndSetSemantics { testTag = BADGE_TAG }) { Text(badgeText(action.badgeCount)) } }) {
                        Spacer(Modifier.size(Sizes.icon))
                    }
                }
            }
        }
    }
    if (menu.any { it.isNotEmpty() }) StackOverflowMenu(menu)
}

/** The three dots with the actions that have no room, or the same actions as a swipe or a long press. */
@Composable
fun StackOverflowMenu(groups: List<List<StackAction>>, modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        StackMoreButton(onClick = { isOpen = true })
        StackMenu(isOpen, onDismiss = { isOpen = false }, groups)
    }
}

/** Unavailable actions stay in place, turned off. Groups are separated by a line. */
@Composable
fun StackMenu(isOpen: Boolean, onDismiss: () -> Unit, groups: List<List<StackAction>>, modifier: Modifier = Modifier) {
    DropdownMenu(isOpen, onDismiss, modifier) {
        groups.filter { it.isNotEmpty() }.forEachIndexed { index, group ->
            if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.s))
            group.forEach { action ->
                MenuItem(action) {
                    onDismiss()
                    action.onClick()
                }
            }
        }
    }
}

@Composable
private fun MenuItem(action: StackAction, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = { Text(action.label) },
        onClick = onClick,
        modifier = if (action.isChecked == null) Modifier else Modifier.semantics { selected = action.isChecked },
        leadingIcon = action.icon?.let { { StackIcon(it, contentDescription = null) } },
        trailingIcon = if (action.isChecked == true) ({ StackIcon(StackIcons.Check, contentDescription = null) }) else null,
        enabled = action.isEnabled,
        colors = if (action.isDestructive) {
            MenuDefaults.itemColors(textColor = scheme.error, leadingIconColor = scheme.error)
        } else {
            MenuDefaults.itemColors()
        },
    )
}

/**
 * The actions of a detail screen, docked at the bottom. Never on a screen that shows the navigation bar. On a wide
 * window they stay together at the end: a button as wide as the window is hard to tell from a bar.
 *
 * A docked toolbar of Material, except that it grows: `FlexibleBottomAppBar` has a fixed height and cuts large text and a
 * second line of buttons.
 */
@Composable
fun StackActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(modifier, color = BottomAppBarDefaults.containerColor) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(BottomAppBarDefaults.windowInsets)
                .wrapContentWidth(Alignment.End)
                .widthIn(max = Sizes.maxActionBarWidth)
                .fillMaxWidth()
                .heightIn(min = BottomAppBarDefaults.FlexibleBottomAppBarHeight)
                .padding(BottomAppBarDefaults.FlexibleContentPadding)
                .padding(vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
