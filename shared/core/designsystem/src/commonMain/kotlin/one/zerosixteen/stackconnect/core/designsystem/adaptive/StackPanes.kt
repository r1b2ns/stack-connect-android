@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package one.zerosixteen.stackconnect.core.designsystem.adaptive

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffold
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.ThreePaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigation.rememberSupportingPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected

/**
 * A list beside the item picked in it, or one at a time when the window is narrow. The picked item survives a
 * resize: when the window shrinks, the detail stays.
 *
 * Material's `NavigableListDetailPaneScaffold` only exists on Android: this adds the same back handling.
 *
 * @param list gets the picked key, to show its row as selected when both panes are visible, and opens another.
 * @param detail gets `onBack` only when it covers the list: with both panes there is no back arrow.
 */
@Composable
fun StackListDetail(
    list: @Composable (selectedKey: String?, onOpen: (String) -> Unit) -> Unit,
    detail: @Composable (key: String, onBack: (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit = { StackNothingSelected() },
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>(scaffoldDirective = paneDirective())
    val scope = rememberCoroutineScope()
    val key = navigator.currentDestination?.contentKey
    val isListVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] != PaneAdaptedValue.Hidden
    val isDetailVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] != PaneAdaptedValue.Hidden
    PaneBackHandler(navigator)
    ListDetailPaneScaffold(
        directive = navigator.scaffoldDirective,
        scaffoldState = navigator.scaffoldState,
        modifier = modifier,
        listPane = {
            AnimatedPane {
                list(key.takeIf { isDetailVisible }) { scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, it) } }
            }
        },
        detailPane = {
            AnimatedPane {
                if (key == null) {
                    placeholder()
                } else {
                    detail(key, if (isListVisible) null else ({ scope.launch { navigator.navigateBack() } }))
                }
            }
        },
    )
}

/**
 * A main pane with something that explains it at its side. On a narrow window the main pane is alone and
 * `onShowSupporting` opens the other one over it.
 */
@Composable
fun StackSupportingPane(
    main: @Composable (onShowSupporting: (() -> Unit)?) -> Unit,
    supporting: @Composable (onBack: (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigator = rememberSupportingPaneScaffoldNavigator<String>(scaffoldDirective = paneDirective())
    val scope = rememberCoroutineScope()
    val isMainVisible = navigator.scaffoldValue[SupportingPaneScaffoldRole.Main] != PaneAdaptedValue.Hidden
    val isSupportingVisible = navigator.scaffoldValue[SupportingPaneScaffoldRole.Supporting] != PaneAdaptedValue.Hidden
    PaneBackHandler(navigator)
    SupportingPaneScaffold(
        directive = navigator.scaffoldDirective,
        scaffoldState = navigator.scaffoldState,
        modifier = modifier,
        mainPane = {
            AnimatedPane {
                main(
                    if (isSupportingVisible) {
                        null
                    } else {
                        ({ scope.launch { navigator.navigateTo(SupportingPaneScaffoldRole.Supporting) } })
                    },
                )
            }
        },
        supportingPane = {
            AnimatedPane { supporting(if (isMainVisible) null else ({ scope.launch { navigator.navigateBack() } })) }
        },
    )
}

/** The fixed pane is 360 dp wide, 412 dp from the large width on, with 24 dp between the panes. */
@Composable
private fun paneDirective(): PaneScaffoldDirective {
    val info = currentWindowAdaptiveInfoV2()
    return calculatePaneScaffoldDirective(info).copy(
        horizontalPartitionSpacerSize = 24.dp,
        defaultPanePreferredWidth = if (info.windowSizeClass.widthClass() >= WidthClass.LARGE) 412.dp else 360.dp,
    )
}

@Composable
private fun PaneBackHandler(navigator: ThreePaneScaffoldNavigator<String>) {
    val scope = rememberCoroutineScope()
    val state = rememberNavigationEventState(NavigationEventInfo.None)
    val isEnabled = navigator.canNavigateBack()
    NavigationBackHandler(
        state = state,
        isBackEnabled = isEnabled,
        onBackCancelled = { scope.launch { navigator.seekBack(fraction = 0f) } },
        onBackCompleted = { scope.launch { navigator.navigateBack() } },
    )
    if (isEnabled) {
        LaunchedEffect(navigator, state) {
            snapshotFlow { state.transitionState }.collect { transition ->
                if (transition is NavigationEventTransitionState.InProgress) {
                    navigator.seekBack(fraction = transition.latestEvent.progress)
                }
            }
        }
    }
}
