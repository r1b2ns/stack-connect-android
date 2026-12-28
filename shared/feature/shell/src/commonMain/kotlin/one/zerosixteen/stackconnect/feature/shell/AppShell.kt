package one.zerosixteen.stackconnect.feature.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.widthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.component.LocalOpenWindows
import one.zerosixteen.stackconnect.core.designsystem.component.OpenWindows
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackOfflineBanner
import one.zerosixteen.stackconnect.core.designsystem.search.FindShortcuts
import one.zerosixteen.stackconnect.core.designsystem.search.LocalFindShortcuts
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.LocalTabReselections
import one.zerosixteen.stackconnect.core.navigation.NewProjectRoute
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.feature.shell.lock.AppLockGate
import one.zerosixteen.stackconnect.feature.shell.navigation.ShellNavHost
import one.zerosixteen.stackconnect.feature.shell.navigation.ShellNavigation
import one.zerosixteen.stackconnect.feature.shell.navigation.TabRoot
import one.zerosixteen.stackconnect.feature.shell.navigation.navigationType
import one.zerosixteen.stackconnect.feature.shell.navigation.rememberShellNavigator
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** The whole app: theme, navigation and what shows over every screen. Android and the desktop draw the same. */
@Composable
fun StackConnectApp() {
    val viewModel = koinViewModel<ShellViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val koin = getKoin()
    val features = remember { koin.getAll<FeatureEntry>() }
    val overlays = remember { koin.getAll<AppOverlay>() }
    val restarts by koinInject<AppRestart>().count.collectAsStateWithLifecycle()
    StackTheme(dynamicColor = state.usesDynamicColor) {
        CompositionLocalProvider(
            LocalAnalyticsTracker provides koinInject<AnalyticsTracker>(),
            LocalOpenWindows provides koinInject<OpenWindows>(),
            LocalHasPush provides koinInject<AppInfo>().hasPaidExtras,
        ) {
            AppLockGate(koinInject<AppLock>()) {
                // Another key is another navigator: every tab starts from its first screen.
                key(restarts) { AppShell(features, state.isOffline, viewModel::nextLink, viewModel::onEvent, overlays) }
            }
        }
    }
}

/** @param nextLink waits for a link and says where it leads. */
@Composable
internal fun AppShell(
    features: List<FeatureEntry>,
    isOffline: Boolean,
    nextLink: suspend () -> LinkTarget,
    onEvent: (ShellEvent) -> Unit,
    overlays: List<AppOverlay> = emptyList(),
) {
    val navigator = rememberShellNavigator()
    val reselections = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST) }
    val shortcuts = remember { FindShortcuts() }
    val window = currentWindowAdaptiveInfoV2().windowSizeClass
    val selected = navigator.selected
    val entry by navigator.controller(selected).currentBackStackEntryAsState()
    val isRoot = entry?.destination?.hasRoute<TabRoot>() ?: true
    val isCompact = window.widthClass() == WidthClass.COMPACT

    fun select(tab: TopLevelDestination, isCommand: Boolean) {
        if (tab == selected) {
            if (!navigator.popToRoot()) reselections.tryEmit(Unit)
        } else {
            onEvent(ShellEvent.TabChanged(tab, isCommand))
            navigator.select(tab)
        }
    }
    LaunchedEffect(isCompact) { onEvent(ShellEvent.LayoutChanged(isCompact)) }
    LaunchedEffect(navigator) { while (true) navigator.open(nextLink()) }

    // Before the tabs, so that a screen goes back first.
    StackBackHandler(isEnabled = isRoot && selected != TopLevelDestination.NOW) { navigator.select(TopLevelDestination.NOW) }

    CompositionLocalProvider(
        LocalTabReselections provides reselections,
        LocalFindShortcuts provides shortcuts,
    ) {
        Surface(
            Modifier.fillMaxSize().keepsFocus().onPreviewKeyEvent { event ->
                when (val command = shellCommand(event)) {
                    null -> {
                        false
                    }

                    ShellCommand.Find -> {
                        shortcuts.find().also { if (it) onEvent(ShellEvent.FindUsed) }
                    }

                    ShellCommand.Refresh -> {
                        onEvent(ShellEvent.RefreshAsked)
                        true
                    }

                    ShellCommand.NewProject -> {
                        navigator.open(LinkTarget(TopLevelDestination.PROJECTS, listOf(NewProjectRoute), keepsStack = true))
                        true
                    }

                    is ShellCommand.Go -> {
                        select(command.tab, isCommand = true)
                        true
                    }
                }
            },
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                StackOfflineBanner(isOffline)
                // The banner is under the status bar then, not the screen.
                val taken = if (isOffline) WindowInsets.safeDrawing.only(WindowInsetsSides.Top) else WindowInsets(0, 0, 0, 0)
                ShellNavigation(
                    navigationType(window),
                    selected,
                    isRoot,
                    onSelect = { select(it, isCommand = false) },
                    modifier = Modifier.consumeWindowInsets(taken),
                ) { ShellNavHost(navigator, features) }
            }
        }
        val current = remember(navigator, selected) { navigator.navigator(selected) }
        overlays.forEach { it.Content(current) }
    }
}

/**
 * Keys go to what has the focus. When that is gone, such as a button of the last screen, the app takes it: else the
 * shortcuts would stop working until the next click.
 */
@Composable
private fun Modifier.keepsFocus(): Modifier {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(hasFocus) { if (!hasFocus) requester.requestFocus() }
    return onFocusChanged { hasFocus = it.hasFocus }.focusRequester(requester).focusTarget()
}
