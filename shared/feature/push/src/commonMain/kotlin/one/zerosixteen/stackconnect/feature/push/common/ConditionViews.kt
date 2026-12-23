package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.activating_your_subscription
import one.zerosixteen.stackconnect.core.resources.android_push_on_hold_text
import one.zerosixteen.stackconnect.core.resources.android_push_paused_text
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.notifications_are_off_for_stackconnect
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.push_alerts_and_live_activities_need
import one.zerosixteen.stackconnect.core.resources.push_onb_see_plans
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_manage
import one.zerosixteen.stackconnect.core.resources.try_again
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class ConditionActions(
    val onRetryStatus: () -> Unit = {},
    val onSeePlans: () -> Unit = {},
    val onManage: () -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
    val onOpenLiveSettings: () -> Unit = {},
    val onCategory: (PushAlertCategory, Boolean) -> Unit = { _, _ -> },
)

/** @param liveBlocked what to say when the live notifications of this provider are off */
fun LazyListScope.conditionCards(conditions: PushConditions, actions: ConditionActions, liveBlocked: StringResource? = null) {
    if (!conditions.areNotificationsAllowed) item(key = "notifications") { NotificationsOffCard(actions.onOpenNotificationSettings) }
    if (conditions.isLiveBlocked && liveBlocked != null) {
        item(key = "live") {
            ConditionCard(stringResource(liveBlocked), stringResource(Res.string.open_settings), actions.onOpenLiveSettings)
        }
    }
    if (conditions.status != PushStatus.Ready) item(key = "status") { StatusCard(conditions.status, actions) }
}

@Composable
fun NotificationsOffCard(onOpenSettings: () -> Unit) =
    ConditionCard(
        stringResource(Res.string.notifications_are_off_for_stackconnect),
        stringResource(Res.string.open_settings),
        onOpenSettings,
    )

@Composable
private fun StatusCard(status: PushStatus, actions: ConditionActions) = when (status) {
    PushStatus.Ready -> Unit

    PushStatus.Activating -> ConditionCard(
        stringResource(Res.string.activating_your_subscription),
        stringResource(Res.string.try_again),
        actions.onRetryStatus,
        StatusTone.INFO,
    )

    PushStatus.NeedsSubscription -> ConditionCard(
        stringResource(Res.string.push_alerts_and_live_activities_need),
        stringResource(Res.string.push_onb_see_plans),
        actions.onSeePlans,
        StatusTone.INFO,
    )

    is PushStatus.Suspended -> ConditionCard(
        stringResource(if (status.isPaused) Res.string.android_push_paused_text else Res.string.android_push_on_hold_text),
        stringResource(Res.string.push_settings_sub_manage),
        actions.onManage,
    )

    is PushStatus.Unavailable -> ConditionCard(
        status.text.asString(),
        stringResource(Res.string.try_again).takeIf { status.canRetry },
        actions.onRetryStatus,
    )
}

@Composable
fun ConditionCard(text: String, button: String?, onButton: () -> Unit, tone: StatusTone = StatusTone.WARNING) = StackMessageCard(
    text,
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    tone = tone,
    icon = if (tone == StatusTone.WARNING) StackIcons.Warning else StackIcons.Info,
    actions = button?.let { { StackButton(it, onButton, emphasis = ButtonEmphasis.TEXT) } },
)

/** The switches of the kinds of alerts. They hold for every account. */
fun categoryRows(categories: List<PushAlertCategory>, state: AlertSwitchesState, onChange: (PushAlertCategory, Boolean) -> Unit) =
    categories.mapNotNull { category ->
        val text = category.text ?: return@mapNotNull null
        GroupRow("category.${category.raw}") { position ->
            StackToggleRow(
                stringResource(text.title),
                state.isOn(category),
                { onChange(category, it) },
                subtitle = stringResource(text.subtitle),
                position = position,
                state = if (category in state.saving) SaveState.Saving(stringResource(Res.string.loading)) else SaveState.Idle,
            )
        }
    }

fun LazyListScope.switchProblem(state: AlertSwitchesState) {
    val problem = state.problem ?: return
    item(key = "category.problem") { ConditionCard(problem.asString(), button = null, onButton = {}) }
}
