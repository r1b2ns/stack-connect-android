package one.zerosixteen.stackconnect.feature.push.hub

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.activating_your_subscription
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.android_billing_change_plan
import one.zerosixteen.stackconnect.core.resources.android_push_paused_text
import one.zerosixteen.stackconnect.core.resources.android_push_subscription_paused
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_plan
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_renews_on
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_nothing_to_restore
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_pending
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_restore
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_monthly
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_yearly
import one.zerosixteen.stackconnect.core.resources.push_onb_see_plans
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_billing_retry
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_expires_on
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_grace
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_header
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_manage
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_payment_issue
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_unavailable
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.feature.push.common.GroupRow
import one.zerosixteen.stackconnect.feature.push.common.rowGroup
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The subscription in words. */
private class SubscriptionText(val label: StringResource, val value: UiText, val warning: UiText? = null)

private fun PushEntitlement.Active.text(): SubscriptionText = when (val end = end) {
    is PushEntitlement.End.Renews -> SubscriptionText(Res.string.push_onb_owned_renews_on, UiText.Plain(end.date.asDate()))

    is PushEntitlement.End.Expires -> SubscriptionText(Res.string.push_settings_sub_expires_on, UiText.Plain(end.date.asDate()))

    is PushEntitlement.End.Grace -> SubscriptionText(
        Res.string.status,
        UiText.of(Res.string.push_settings_sub_payment_issue),
        UiText.of(Res.string.push_settings_sub_grace, end.date.asDate()),
    )

    null -> SubscriptionText(Res.string.status, UiText.of(Res.string.active))
}

private fun PushEntitlement.Suspended.text() = if (isPaused) {
    SubscriptionText(
        Res.string.status,
        UiText.of(Res.string.android_push_subscription_paused),
        UiText.of(Res.string.android_push_paused_text),
    )
} else {
    SubscriptionText(
        Res.string.status,
        UiText.of(Res.string.push_settings_sub_payment_issue),
        UiText.of(Res.string.push_settings_sub_billing_retry),
    )
}

/** [onSeePlans] and [onChangePlan] are `null` where nothing is for sale. */
internal class SubscriptionActions(
    val onManage: () -> Unit,
    val onRestore: () -> Unit,
    val onSeePlans: (() -> Unit)?,
    val onChangePlan: (() -> Unit)?,
)

internal fun LazyListScope.subscriptionSection(state: SubscriptionState, actions: SubscriptionActions) {
    val onManage = actions.onManage
    val entitlement = state.entitlement
    if (entitlement == PushEntitlement.NotConfigured) return
    item(key = "subscription") { StackSectionHeader(stringResource(Res.string.push_settings_sub_header)) }
    val (rows, warning) = when (entitlement) {
        is PushEntitlement.Active -> ownedRows(
            entitlement.plan,
            entitlement.text(),
            onManage,
            // One that was canceled or was not paid is solved on Google Play first.
            actions.onChangePlan.takeIf { entitlement.end is PushEntitlement.End.Renews },
        ) to entitlement.text().warning

        is PushEntitlement.Suspended -> ownedRows(entitlement.plan, entitlement.text(), onManage) to entitlement.text().warning

        is PushEntitlement.Unreadable -> listOf(manageRow(onManage)) to UiText.of(Res.string.push_settings_sub_unavailable)

        PushEntitlement.Activating -> listOf(waitingRow(Res.string.activating_your_subscription)) to null

        PushEntitlement.Loading, PushEntitlement.NotConfigured -> listOf(waitingRow(Res.string.loading)) to null

        PushEntitlement.None, is PushEntitlement.Lapsed -> unownedRows(state, actions) to state.problem
    }
    if (state.isWaitingForPayment) {
        item(key = "subscription.pending") {
            StackMessageCard(
                stringResource(Res.string.push_onb_paywall_pending),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                tone = StatusTone.NEUTRAL,
            )
        }
    }
    if (warning != null) {
        item(key = "subscription.warning") {
            StackMessageCard(
                warning.asString(),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                tone = StatusTone.WARNING,
            )
        }
    }
    rowGroup(rows)
}

private fun ownedRows(
    plan: PushPlan?,
    text: SubscriptionText,
    onManage: () -> Unit,
    onChangePlan: (() -> Unit)? = null,
): List<GroupRow> = listOfNotNull(
    plan?.let {
        val name = if (it == PushPlan.YEARLY) Res.string.push_onb_plan_yearly else Res.string.push_onb_plan_monthly
        GroupRow("subscription.plan") { position ->
            StackListRow(stringResource(Res.string.push_onb_owned_plan), value = stringResource(name), position = position)
        }
    },
    GroupRow("subscription.status") { StackListRow(stringResource(text.label), value = text.value.asString(), position = it) },
    onChangePlan?.let(::changePlanRow),
    manageRow(onManage),
)

private fun unownedRows(state: SubscriptionState, actions: SubscriptionActions): List<GroupRow> = listOfNotNull(
    if (state.isPending) null else noneRow(),
    actions.onSeePlans?.let(::plansRow),
    restoreRow(state.isRestoring, actions.onRestore),
)

private fun plansRow(onSeePlans: () -> Unit) = GroupRow("subscription.plans") {
    StackListRow(
        stringResource(Res.string.push_onb_see_plans),
        leading = { StackIconTile(StackIcons.CreditCardFilled, TileColors.blue) },
        onClick = onSeePlans,
        position = it,
    )
}

private fun changePlanRow(onChangePlan: () -> Unit) = GroupRow("subscription.change") {
    StackListRow(
        stringResource(Res.string.android_billing_change_plan),
        leading = { StackIconTile(StackIcons.SwapVert, TileColors.blue) },
        onClick = onChangePlan,
        position = it,
    )
}

private fun manageRow(onManage: () -> Unit) = GroupRow("subscription.manage") {
    StackListRow(
        stringResource(Res.string.push_settings_sub_manage),
        leading = { StackIconTile(StackIcons.CreditCardFilled, TileColors.blue) },
        onClick = onManage,
        position = it,
    )
}

private fun waitingRow(label: StringResource) = GroupRow("subscription.wait") { position ->
    StackListRow(stringResource(label), trailing = { StackProgress(stringResource(label)) }, position = position)
}

private fun noneRow() = GroupRow("subscription.none") { position ->
    StackRow(position = position) {
        Text(stringResource(Res.string.push_onb_paywall_nothing_to_restore), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun restoreRow(isRestoring: Boolean, onRestore: () -> Unit) = GroupRow("subscription.restore") {
    RestoreRow(isRestoring, onRestore, it)
}

@Composable
private fun RestoreRow(isRestoring: Boolean, onRestore: () -> Unit, position: RowPosition) = StackRow(
    action = RowAction.Click(onClick = onRestore),
    enabled = !isRestoring,
    position = position,
    leading = { StackIconTile(StackIcons.Refresh, TileColors.blue) },
    trailing = if (isRestoring) ({ StackProgress(stringResource(Res.string.loading)) }) else null,
) { Text(stringResource(Res.string.push_onb_paywall_restore)) }
