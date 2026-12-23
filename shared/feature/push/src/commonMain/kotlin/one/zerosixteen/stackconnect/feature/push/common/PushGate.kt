package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.keep_for_30_days
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.remove_the_webhooks_stackconnect_added
import one.zerosixteen.stackconnect.core.resources.remove_webhooks
import one.zerosixteen.stackconnect.core.resources.your_stackconnect_push_subscription
import one.zerosixteen.stackconnect.feature.push.flow.FlowSource
import one.zerosixteen.stackconnect.feature.push.flow.PushFlow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

/** Decides once for each visit whether the screen opens. */
class GateViewModel(private val access: PushAccess) : ViewModel() {
    private val current = MutableStateFlow(if (access.isOpenNow) GateDecision.OPEN else null)

    /** `null` while the push service is asked. */
    val decision: StateFlow<GateDecision?> = current

    init {
        if (current.value == null) viewModelScope.launch { current.value = access.gate() }
    }

    /** The pages ended with a subscription. */
    fun onSubscribed() {
        current.value = GateDecision.OPEN
    }

    /** "See plans" of a screen that is open without a subscription. */
    fun onSeePlans() {
        current.value = GateDecision.SELL
    }
}

/**
 * What push shows is behind the subscription: without one its pages open in the place of the [content], which shows when they
 * end with one.
 *
 * @param content gets how to open those pages
 */
@Composable
internal fun PushGate(onBack: () -> Unit, content: @Composable (onSeePlans: () -> Unit) -> Unit) {
    val gate = koinViewModel<GateViewModel>()
    val decision by gate.decision.collectAsStateWithLifecycle()
    when (decision) {
        null -> StackScaffold(
            topBar = { StackTopAppBar(stringResource(Res.string.push), onBack = onBack, scrollBehavior = it) },
        ) { StackLoading() }

        GateDecision.OPEN -> content(gate::onSeePlans)

        GateDecision.SELL -> PushFlow(FlowSource.PUSH_SETTINGS) { result ->
            if (result == OnboardingPushResult.SUBSCRIBED) gate.onSubscribed() else onBack()
        }
    }
}

class LapseViewModel(private val access: PushAccess) : ViewModel() {
    /** When the subscription ended, while its question waits for an answer. A device that is not registered has nothing on. */
    val lapse: StateFlow<Instant?> = combine(access.lapse, access.isRegistered) { at, isRegistered -> at.takeIf { isRegistered } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun onAnswer(onAnswered: () -> Unit = {}) {
        val at = lapse.value ?: return
        viewModelScope.launch {
            access.answerLapse(at)
            onAnswered()
        }
    }
}

/** Asks once for each end of the subscription what happens to the webhooks. */
@Composable
internal fun LapseQuestion(onRemove: () -> Unit) {
    val viewModel = koinViewModel<LapseViewModel>()
    val lapse by viewModel.lapse.collectAsStateWithLifecycle()
    if (lapse == null) return
    StackConfirmDialog(
        stringResource(Res.string.your_stackconnect_push_subscription),
        stringResource(Res.string.remove_the_webhooks_stackconnect_added),
        stringResource(Res.string.remove_webhooks),
        onConfirm = { viewModel.onAnswer(onRemove) },
        onDismiss = { viewModel.onAnswer() },
        isDestructive = true,
        dismissText = stringResource(Res.string.keep_for_30_days),
    )
}
