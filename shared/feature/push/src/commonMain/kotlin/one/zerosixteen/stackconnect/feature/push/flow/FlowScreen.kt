package one.zerosixteen.stackconnect.feature.push.flow

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.push_onb_permission_allow
import one.zerosixteen.stackconnect.core.resources.push_onb_progress
import one.zerosixteen.stackconnect.core.resources.push_onb_see_plans
import org.jetbrains.compose.resources.stringResource

class FlowActions(
    val onContinue: () -> Unit = {},
    val onAsk: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** What the flow does not draw itself. */
class FlowSlots(
    /** The offer; `null` when nothing sells the subscription. */
    val offer: (@Composable () -> Unit)? = null,
    val configure: @Composable () -> Unit = {},
    val isConfigured: Boolean = true,
)

/** One screen whose content changes with the step: a slim bar, the step, and its buttons. */
@Composable
internal fun FlowScreen(
    state: FlowState,
    actions: FlowActions,
    slots: FlowSlots,
    modifier: Modifier = Modifier,
) = Surface(modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowBar(state, actions)
        AnimatedContent(
            state.step,
            Modifier.weight(1f).widthIn(max = Sizes.maxContentWidth).fillMaxWidth(),
            transitionSpec = {
                val direction = if (initialState <= targetState) 1 else -1
                (fadeIn() + slideInHorizontally { it * direction / SLIDE }) togetherWith
                    (fadeOut() + slideOutHorizontally { -it * direction / SLIDE })
            },
            label = "step",
        ) { step ->
            Box(Modifier.fillMaxSize()) { StepContent(step, state, actions, slots) }
        }
        FlowButtons(state, actions, hasOffer = slots.offer != null && slots.isConfigured)
    }
}

@Composable
private fun StepContent(step: FlowStep, state: FlowState, actions: FlowActions, slots: FlowSlots) {
    val entitlement = state.entitlement
    when (step) {
        FlowStep.LIVE -> LivePage(state.audience)

        FlowStep.ALERTS -> AlertsPage(state.audience)

        FlowStep.PRIVACY -> PrivacyPage()

        FlowStep.PERMISSION -> PermissionPage(state.isDenied, actions.onOpenSettings)

        FlowStep.OFFER -> when {
            state.wasSubscribed == null -> StackLoading()
            state.wasSubscribed && entitlement is PushEntitlement.Active -> OwnedPage(entitlement)
            slots.offer != null && slots.isConfigured -> slots.offer()
            else -> NotForSalePage(slots.isConfigured)
        }

        FlowStep.CONFIGURE -> slots.configure()
    }
}

@Composable
private fun FlowBar(state: FlowState, actions: FlowActions) = Row(
    Modifier.fillMaxWidth().heightIn(min = BAR).padding(horizontal = Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    if (state.step.previous != null) {
        StackIconButton(StackIcons.ArrowBack, stringResource(Res.string.back), actions.onBack, enabled = !state.isAsking)
    } else {
        Spacer(Modifier.width(Sizes.minTarget))
    }
    val progress = state.step.progress
    if (progress == null) {
        Spacer(Modifier.weight(1f))
    } else {
        val total = FlowStep.PROGRESS_STEPS
        StackStepProgress(progress, total, stringResource(Res.string.push_onb_progress, progress, total), Modifier.weight(1f))
    }
    if (state.canClose) {
        StackIconButton(StackIcons.Close, stringResource(Res.string.close), actions.onClose, enabled = !state.isAsking)
    } else {
        Spacer(Modifier.width(Sizes.minTarget))
    }
}

@Composable
private fun FlowButtons(state: FlowState, actions: FlowActions, hasOffer: Boolean) {
    // The offer has its own buttons.
    if (state.step == FlowStep.OFFER && state.wasSubscribed != true && hasOffer) return
    val isAsking = state.step == FlowStep.PERMISSION && !state.isDenied
    val opensOffer = state.step == FlowStep.PRIVACY || state.step == FlowStep.PERMISSION
    StackFlowActions(
        when {
            isAsking -> stringResource(Res.string.push_onb_permission_allow)
            state.step == FlowStep.CONFIGURE -> stringResource(Res.string.done)
            state.step == FlowStep.OFFER && !state.isSubscribed && state.source != FlowSource.ONBOARDING -> stringResource(Res.string.close)
            opensOffer && state.isDenied && !state.isSubscribed && hasOffer -> stringResource(Res.string.push_onb_see_plans)
            else -> stringResource(Res.string.continue_text)
        },
        if (isAsking) actions.onAsk else actions.onContinue,
        isPrimaryBusy = state.isAsking,
    )
}

private const val SLIDE = 6
private val BAR = 56.dp

@Composable
private fun PreviewFlow(state: FlowState, slots: FlowSlots = FlowSlots()) = PreviewTheme { FlowScreen(state, FlowActions(), slots) }

@StackScreenPreview
@Composable
private fun LivePagePreview() = PreviewFlow(FlowState(audience = FlowAudience.DEVELOPER))

@StackScreenPreview
@Composable
private fun AlertsPagePreview() = PreviewFlow(FlowState(FlowStep.ALERTS, audience = FlowAudience.MANAGER))

@StackScreenPreview
@Composable
private fun PrivacyPagePreview() = PreviewFlow(FlowState(FlowStep.PRIVACY))

@StackScreenPreview
@Composable
private fun PermissionPagePreview() = PreviewFlow(FlowState(FlowStep.PERMISSION))

@StackScreenPreview
@Composable
private fun DeniedPagePreview() = PreviewFlow(FlowState(FlowStep.PERMISSION, isDenied = true))

@StackScreenPreview
@Composable
private fun NotForSalePreview() = PreviewFlow(FlowState(FlowStep.OFFER, wasSubscribed = false))
