package one.zerosixteen.stackconnect.feature.shell.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_area_not_ready
import one.zerosixteen.stackconnect.core.resources.android_area_not_ready_message
import org.jetbrains.compose.resources.stringResource

/** The screens of the tab that shows. Tabs fade through, never sideways. */
@Composable
internal fun ShellNavHost(shell: ShellNavigator, features: List<FeatureEntry>, modifier: Modifier = Modifier) {
    val motion = screenMotion()
    val states = rememberSaveableStateHolder()
    AnimatedContent(shell.selected, modifier, transitionSpec = { motion.betweenTabs() }) { tab ->
        states.SaveableStateProvider(tab.name) { TabNavHost(tab, shell, features, motion) }
    }
}

@Composable
private fun TabNavHost(tab: TopLevelDestination, shell: ShellNavigator, features: List<FeatureEntry>, motion: ScreenMotion) {
    val navigator = remember(shell, tab) { shell.navigator(tab) }
    CompositionLocalProvider(LocalNavigator provides navigator) {
        NavHost(
            shell.controller(tab),
            startDestination = TabRoot,
            enterTransition = { motion.enter(isForward = true) },
            exitTransition = { motion.exit(isForward = true) },
            popEnterTransition = { motion.enter(isForward = false) },
            popExitTransition = { motion.exit(isForward = false) },
        ) {
            composable<TabRoot> { Root(tab, features, navigator) }
            composable<MissingScreen> { NotReady(title = "", onBack = navigator::back) }
            features.forEach { with(it) { screens(navigator) } }
        }
    }
    val link = shell.pending[tab]
    LaunchedEffect(link) { shell.openPending(tab) }
}

@Composable
private fun Root(tab: TopLevelDestination, features: List<FeatureEntry>, navigator: Navigator) {
    val root = features.firstNotNullOfOrNull { it.roots[tab] }
    if (root != null) root(navigator) else NotReady(tab.title(), onBack = null)
}

@Composable
private fun NotReady(title: String, onBack: (() -> Unit)?) {
    StackScaffold(
        topBar = {
            if (onBack ==
                null
            ) {
                StackLargeTopAppBar(title, scrollBehavior = it)
            } else {
                StackTopAppBar(title, onBack = onBack, scrollBehavior = it)
            }
        },
        kind = if (onBack == null) ScreenKind.TOP_LEVEL else ScreenKind.DETAIL,
    ) { padding ->
        StackEmptyState(
            title = stringResource(Res.string.android_area_not_ready),
            message = stringResource(Res.string.android_area_not_ready_message),
            modifier = Modifier.padding(padding),
        )
    }
}

/** A screen slides a little over the one before it. Nothing moves with animations turned off. */
private class ScreenMotion(
    private val isReduced: Boolean,
    private val offset: FiniteAnimationSpec<IntOffset>,
    private val fade: FiniteAnimationSpec<Float>,
) {
    fun betweenTabs(): ContentTransform =
        if (isReduced) EnterTransition.None togetherWith ExitTransition.None else fadeIn(fade) togetherWith fadeOut(fade)

    fun enter(isForward: Boolean): EnterTransition = if (isReduced) {
        EnterTransition.None
    } else {
        slideInHorizontally(offset) { if (isForward) it / SLIDE else -it / SLIDE } + fadeIn(fade)
    }

    fun exit(isForward: Boolean): ExitTransition = if (isReduced) {
        ExitTransition.None
    } else {
        slideOutHorizontally(offset) { if (isForward) -it / SLIDE else it / SLIDE } + fadeOut(fade)
    }

    private companion object {
        const val SLIDE = 10
    }
}

@Composable
private fun screenMotion(): ScreenMotion {
    val scheme = MaterialTheme.motionScheme
    return ScreenMotion(LocalReducedMotion.current, scheme.defaultSpatialSpec(), scheme.fastEffectsSpec())
}
