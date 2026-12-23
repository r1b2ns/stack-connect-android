package one.zerosixteen.stackconnect.feature.push.restore

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.navigation.BackupFollowUp
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionRoute
import one.zerosixteen.stackconnect.core.push.hooks.PushReconnected
import one.zerosixteen.stackconnect.core.push.hooks.PushReconnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_restored_done
import one.zerosixteen.stackconnect.core.resources.android_push_restored_left
import one.zerosixteen.stackconnect.core.resources.android_push_restored_wait_permission
import one.zerosixteen.stackconnect.core.resources.android_push_restored_wait_service
import one.zerosixteen.stackconnect.core.resources.android_push_restored_wait_subscription
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.push_onb_permission_allow
import one.zerosixteen.stackconnect.core.resources.push_onb_see_plans
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.push.common.NotificationPermission
import one.zerosixteen.stackconnect.feature.push.common.rememberNotificationQuestion
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What is left to do for the alerts of a backup. A webhook belongs to one phone: all of them are made anew. */
sealed interface RestoredState {
    data object Working : RestoredState

    data class Ended(val result: PushReconnected) : RestoredState
}

class RestoredAlertsViewModel(private val reconnection: PushReconnection, private val permission: NotificationPermission) : ViewModel() {
    private val current = MutableStateFlow<RestoredState>(RestoredState.Working)
    val state: StateFlow<RestoredState> = current

    fun reconnect() {
        viewModelScope.launch {
            current.value = RestoredState.Working
            current.value = RestoredState.Ended(reconnection.reconnect())
        }
    }

    /** This phone goes on the push service once notifications are allowed; what is left waits for that. */
    fun onPermission(isAllowed: Boolean) {
        viewModelScope.launch {
            permission.onAnswer(isAllowed, AnalyticsScreen.SETTINGS)
            if (isAllowed) reconnect()
        }
    }

    fun onOpenSettings() = permission.openSettings()
}

/** The alerts at the end of an import. */
internal class RestoredAlerts : BackupFollowUp {
    @Composable
    override fun Content(hasPendingPush: Boolean) {
        if (!hasPendingPush) return
        val viewModel = koinViewModel<RestoredAlertsViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val navigator = LocalNavigator.current
        val question = rememberNotificationQuestion(viewModel::onPermission)
        LaunchedEffect(viewModel) { viewModel.reconnect() }
        RestoredAlertsRow(
            state,
            onAllow = { if (question.isNeeded) question.ask() else viewModel.onOpenSettings() },
            onSeePlans = { navigator.open(PushSubscriptionRoute) },
            onRetry = viewModel::reconnect,
        )
    }
}

@Composable
internal fun RestoredAlertsRow(state: RestoredState, onAllow: () -> Unit, onSeePlans: () -> Unit, onRetry: () -> Unit) = when (state) {
    RestoredState.Working -> StackListRow(
        stringResource(Res.string.push),
        leading = { StackIcon(StackIcons.NotificationsFilled, contentDescription = null) },
        trailing = { StackProgress(stringResource(Res.string.loading)) },
    )

    is RestoredState.Ended -> when (val result = state.result) {
        PushReconnected.NothingPending -> {
            Done()
        }

        PushReconnected.NeedsPermission -> {
            Waiting(
                stringResource(Res.string.android_push_restored_wait_permission),
                stringResource(Res.string.push_onb_permission_allow),
                onAllow,
            )
        }

        PushReconnected.NeedsSubscription -> {
            Waiting(
                stringResource(Res.string.android_push_restored_wait_subscription),
                stringResource(Res.string.push_onb_see_plans),
                onSeePlans,
            )
        }

        PushReconnected.NeedsService -> {
            Waiting(stringResource(Res.string.android_push_restored_wait_service), stringResource(Res.string.try_again), onRetry)
        }

        is PushReconnected.Done -> {
            if (result.remaining == 0) {
                Done()
            } else {
                val text = pluralStringResource(Res.plurals.android_push_restored_left, result.remaining, result.remaining)
                Waiting(text, stringResource(Res.string.try_again), onRetry)
            }
        }
    }
}

@Composable
private fun Done() =
    StackNoticeRow(stringResource(Res.string.android_push_restored_done), icon = StackIcons.CheckCircleFilled, tone = StatusTone.SUCCESS)

@Composable
private fun Waiting(text: String, button: String, onButton: () -> Unit) = StackMessageCard(
    text,
    tone = StatusTone.WARNING,
    icon = StackIcons.NotificationsOff,
    actions = { StackButton(button, onButton, emphasis = ButtonEmphasis.TEXT) },
)

@StackScreenPreview
@Composable
private fun RestoredAlertsPreview() = PreviewTheme {
    Surface {
        Column {
            listOf(
                PushReconnected.NeedsPermission,
                PushReconnected.NeedsSubscription,
                PushReconnected.NeedsService,
                PushReconnected.Done(2),
                PushReconnected.Done(0),
            ).forEach { RestoredAlertsRow(RestoredState.Ended(it), {}, {}, {}) }
        }
    }
}
