@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MenuDefaults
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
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
    TopAppBar(
        title = { Text(title, Modifier.semantics { heading() }) },
        subtitle = { if (subtitle != null) Text(subtitle) },
        modifier = modifier,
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
    MediumFlexibleTopAppBar(
        title = { Text(title, Modifier.semantics { heading() }) },
        modifier = modifier,
        subtitle = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        navigationIcon = { if (onBack != null) BackButton(onBack) },
        actions = { BarActions(actions, menu) },
        windowInsets = barInsets(),
        scrollBehavior = scrollBehavior,
    )
}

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
                BadgedBox(badge = { Badge(Modifier.clearAndSetSemantics { }) { Text(badgeText(action.badgeCount)) } }) { button() }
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

/** The actions of a detail screen, docked at the bottom. Never on a screen that shows the navigation bar. */
@Composable
fun StackActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    FlexibleBottomAppBar(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.End), content = content)
}
