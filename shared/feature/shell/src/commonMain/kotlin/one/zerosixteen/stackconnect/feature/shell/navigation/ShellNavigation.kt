package one.zerosixteen.stackconnect.feature.shell.navigation

import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowSizeClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.widthClass
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.projects_04e2
import one.zerosixteen.stackconnect.core.resources.settings
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** A bar on a narrow or a low window, else a rail, which shows its labels beside the icons from the large width on. */
internal fun navigationType(window: WindowSizeClass): NavigationSuiteType {
    val isLow = !window.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    val width = window.widthClass()
    return when {
        width == WidthClass.COMPACT -> NavigationSuiteType.ShortNavigationBarCompact
        isLow -> NavigationSuiteType.ShortNavigationBarMedium
        width >= WidthClass.LARGE -> NavigationSuiteType.WideNavigationRailExpanded
        else -> NavigationSuiteType.WideNavigationRailCollapsed
    }
}

private val NavigationSuiteType.isBar: Boolean
    get() = this == NavigationSuiteType.ShortNavigationBarCompact || this == NavigationSuiteType.ShortNavigationBarMedium

/** @param isRoot the bar is for the first screens only: the others use the bottom for their own actions. A rail stays. */
@Composable
internal fun ShellNavigation(
    type: NavigationSuiteType,
    selected: TopLevelDestination,
    isRoot: Boolean,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberNavigationSuiteScaffoldState()
    val isVisible = isRoot || !type.isBar
    LaunchedEffect(isVisible) { if (isVisible) state.show() else state.hide() }
    NavigationSuiteScaffold(
        navigationItems = {
            TopLevelDestination.entries.forEach { tab ->
                val isSelected = tab == selected
                NavigationSuiteItem(
                    selected = isSelected,
                    onClick = { onSelect(tab) },
                    icon = { StackIcon(if (isSelected) tab.selectedIcon else tab.icon, contentDescription = null) },
                    label = { Text(tab.title()) },
                    navigationSuiteType = type,
                    enabled = isVisible,
                )
            }
        },
        modifier = modifier,
        navigationSuiteType = type,
        state = state,
        content = content,
    )
}

/** The name of the board, the same in every language. */
private const val NOW = "Now"

@Composable
internal fun TopLevelDestination.title(): String = when (this) {
    TopLevelDestination.NOW -> NOW
    TopLevelDestination.PROJECTS -> stringResource(Res.string.projects_04e2)
    TopLevelDestination.AUTHENTICATOR -> stringResource(Res.string.authenticator)
    TopLevelDestination.SETTINGS -> stringResource(Res.string.settings)
}

private val TopLevelDestination.icon: DrawableResource
    get() = when (this) {
        TopLevelDestination.NOW -> StackIcons.Sensors
        TopLevelDestination.PROJECTS -> StackIcons.Stacks
        TopLevelDestination.AUTHENTICATOR -> StackIcons.ShieldLock
        TopLevelDestination.SETTINGS -> StackIcons.Settings
    }

private val TopLevelDestination.selectedIcon: DrawableResource
    get() = when (this) {
        TopLevelDestination.NOW -> StackIcons.SensorsFilled
        TopLevelDestination.PROJECTS -> StackIcons.StacksFilled
        TopLevelDestination.AUTHENTICATOR -> StackIcons.ShieldLockFilled
        TopLevelDestination.SETTINGS -> StackIcons.SettingsFilled
    }
