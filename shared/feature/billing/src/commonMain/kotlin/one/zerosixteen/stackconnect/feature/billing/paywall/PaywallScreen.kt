package one.zerosixteen.stackconnect.feature.billing.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.billing.PushPlanOffer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.billing.StorePrice
import one.zerosixteen.stackconnect.core.billing.StoreSubscriptionProduct
import one.zerosixteen.stackconnect.core.billing.StoreTrial
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPriceCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_billing_later
import one.zerosixteen.stackconnect.core.resources.android_billing_loading_plans
import one.zerosixteen.stackconnect.core.resources.android_billing_paid_text
import one.zerosixteen.stackconnect.core.resources.android_billing_paid_title
import one.zerosixteen.stackconnect.core.resources.android_billing_perk_devices
import one.zerosixteen.stackconnect.core.resources.android_billing_plans_unavailable
import one.zerosixteen.stackconnect.core.resources.android_billing_separate_stores
import one.zerosixteen.stackconnect.core.resources.android_push_paused_text
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_not_now
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_nothing_to_restore
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_pending
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_perk_alerts
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_perk_live
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_perk_review
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_privacy
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_redeem
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_restore
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_restore_failed
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_start_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_subscribe
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_terms
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_title
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_save
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_billing_retry
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_manage
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.feature.billing.common.detail
import one.zerosixteen.stackconnect.feature.billing.common.plansText
import one.zerosixteen.stackconnect.feature.billing.common.priceOfPeriod
import one.zerosixteen.stackconnect.feature.billing.common.purchaseText
import one.zerosixteen.stackconnect.feature.billing.common.terms
import one.zerosixteen.stackconnect.feature.billing.common.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat

internal class PaywallActions(
    val onSelect: (PushPlan) -> Unit = {},
    val onBuy: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onManage: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onRedeem: () -> Unit = {},
    val onTerms: () -> Unit = {},
    val onPrivacy: () -> Unit = {},
    val onNotNow: () -> Unit = {},
)

/** One page of the push flow, which draws the bar above it. */
@Composable
internal fun PaywallScreen(state: PaywallState, actions: PaywallActions, modifier: Modifier = Modifier) = Column(modifier.fillMaxSize()) {
    val body = Modifier.weight(1f).fillMaxWidth()
    when (val offer = state.offer) {
        PaywallOffer.Loading -> StackLoading(body, stringResource(Res.string.android_billing_loading_plans))

        is PaywallOffer.Unavailable -> StackEmptyState(
            stringResource(Res.string.android_billing_plans_unavailable),
            body,
            stringResource(offer.error.plansText),
            StackIcons.NotificationsFilled,
        ) {
            state.note?.let { Note(it) }
            Links(state, actions)
        }

        is PaywallOffer.Plans, is PaywallOffer.Suspended, PaywallOffer.Paid -> Column(
            body.verticalScroll(rememberScrollState()).padding(horizontal = screenMargin(), vertical = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            StackIconTile(StackIcons.NotificationsFilled, TileColors.purple, size = Sizes.iconHero)
            StackStepHeader(stringResource(Res.string.push_onb_paywall_title))
            when (offer) {
                is PaywallOffer.Suspended -> StackMessageCard(
                    stringResource(if (offer.isPaused) Res.string.android_push_paused_text else Res.string.push_settings_sub_billing_retry),
                    tone = StatusTone.WARNING,
                )

                PaywallOffer.Paid -> StackMessageCard(
                    stringResource(Res.string.android_billing_paid_text),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    title = stringResource(Res.string.android_billing_paid_title),
                    tone = StatusTone.INFO,
                )

                else -> Plans(state, actions)
            }
        }
    }
    Buttons(state, actions)
}

@Composable
private fun Plans(state: PaywallState, actions: PaywallActions) {
    val plans = (state.offer as? PaywallOffer.Plans)?.plans ?: return
    Column {
        StackBulletRow(stringResource(Res.string.push_onb_paywall_perk_live))
        StackBulletRow(stringResource(Res.string.push_onb_paywall_perk_alerts))
        StackBulletRow(stringResource(Res.string.push_onb_paywall_perk_review))
        StackBulletRow(stringResource(Res.string.android_billing_perk_devices))
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        plans.forEach { offer ->
            val saved = state.saved?.takeIf { offer.plan == PushPlan.YEARLY }?.let {
                NumberFormat.getPercentInstance().format(
                    it / PERCENT,
                )
            }
            StackPriceCard(
                stringResource(offer.plan.title),
                offer.priceOfPeriod(),
                isSelected = offer == state.chosen,
                onClick = { actions.onSelect(offer.plan) },
                note = offer.detail(),
                tag = saved?.let { stringResource(Res.string.push_onb_plan_save, it) },
            )
        }
    }
    state.note?.let { Note(it) }
    state.chosen?.let { Small(it.terms()) }
    Small(stringResource(Res.string.android_billing_separate_stores))
    Links(state, actions)
}

@Composable
private fun Note(note: PaywallNote) {
    val (text, tone) = when (note) {
        PaywallNote.Pending -> Res.string.push_onb_paywall_pending to StatusTone.INFO
        is PaywallNote.PurchaseFailed -> note.error.purchaseText to StatusTone.ERROR
        PaywallNote.NothingFound -> Res.string.push_onb_paywall_nothing_to_restore to StatusTone.NEUTRAL
        PaywallNote.RestoreFailed -> Res.string.push_onb_paywall_restore_failed to StatusTone.ERROR
    }
    // The buttons stay in place while the rest scrolls: what they led to must not be out of sight.
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(note) { view.bringIntoView() }
    StackMessageCard(
        stringResource(text),
        Modifier.bringIntoViewRequester(view).semantics { liveRegion = LiveRegionMode.Polite },
        tone = tone,
    )
}

@Composable
private fun Small(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

/** Without anything on sale there is no code to enter and nothing to agree to. */
@Composable
private fun Links(state: PaywallState, actions: PaywallActions) {
    val isIdle = state.work == null
    val isForSale = state.offer is PaywallOffer.Plans
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally)) {
        Link(Res.string.push_onb_paywall_restore, actions.onRestore, isIdle, isBusy = state.work == PaywallWork.RESTORING)
        if (isForSale) {
            Link(Res.string.push_onb_paywall_redeem, actions.onRedeem, isIdle)
            Link(Res.string.push_onb_paywall_terms, actions.onTerms)
        }
        Link(Res.string.push_onb_paywall_privacy, actions.onPrivacy)
    }
}

@Composable
private fun Link(text: StringResource, onClick: () -> Unit, isEnabled: Boolean = true, isBusy: Boolean = false) =
    StackButton(stringResource(text), onClick, emphasis = ButtonEmphasis.TEXT, enabled = isEnabled, isBusy = isBusy)

@Composable
private fun Buttons(state: PaywallState, actions: PaywallActions) {
    val isPaid = state.offer == PaywallOffer.Paid
    val notNow = stringResource(if (isPaid) Res.string.android_billing_later else Res.string.push_onb_paywall_not_now)
    val days = state.chosen?.trialDays
    when (state.offer) {
        // Nothing to buy yet, and still a way out.
        PaywallOffer.Loading -> StackFlowActions(notNow, actions.onNotNow, primaryEmphasis = ButtonEmphasis.TEXT)

        is PaywallOffer.Plans -> StackFlowActions(
            if (days == null) {
                stringResource(Res.string.push_onb_paywall_subscribe)
            } else {
                stringResource(Res.string.push_onb_paywall_start_trial, days)
            },
            actions.onBuy,
            isPrimaryBusy = state.work == PaywallWork.BUYING,
            isPrimaryEnabled = state.work == null,
            secondaryText = notNow,
            onSecondary = actions.onNotNow,
        )

        is PaywallOffer.Suspended -> StackFlowActions(
            stringResource(Res.string.push_settings_sub_manage),
            actions.onManage,
            secondaryText = notNow,
            onSecondary = actions.onNotNow,
        )

        PaywallOffer.Paid, is PaywallOffer.Unavailable -> StackFlowActions(
            stringResource(Res.string.retry_9420),
            actions.onRetry,
            isPrimaryBusy = isPaid && state.work != null,
            isPrimaryEnabled = state.work == null,
            secondaryText = notNow,
            onSecondary = actions.onNotNow,
        )
    }
}

private const val PERCENT = 100.0

private val previewPlans = PaywallOffer.Plans(
    listOf(
        PushPlanOffer(
            PushPlan.YEARLY,
            StoreSubscriptionProduct(PushPlan.YEARLY.productId, StorePrice("$9.99", 9_990_000, "USD"), "", StoreTrial(14, "")),
        ),
        PushPlanOffer(
            PushPlan.MONTHLY,
            StoreSubscriptionProduct(PushPlan.MONTHLY.productId, StorePrice("$0.99", 990_000, "USD"), "", StoreTrial(14, "")),
        ),
    ),
)

@Composable
private fun PreviewPaywall(state: PaywallState) = PreviewTheme { PaywallScreen(state, PaywallActions()) }

@StackScreenPreview
@Composable
private fun PlansPreview() = PreviewPaywall(PaywallState(previewPlans))

@StackScreenPreview
@Composable
private fun PendingPreview() = PreviewPaywall(PaywallState(previewPlans, PushPlan.MONTHLY, note = PaywallNote.Pending))

@StackScreenPreview
@Composable
private fun BuyingPreview() = PreviewPaywall(PaywallState(previewPlans, work = PaywallWork.BUYING))

@StackScreenPreview
@Composable
private fun PaidPreview() = PreviewPaywall(PaywallState(PaywallOffer.Paid))

@StackScreenPreview
@Composable
private fun OnHoldPreview() = PreviewPaywall(PaywallState(PaywallOffer.Suspended(isPaused = false)))

@StackScreenPreview
@Composable
private fun NotForSalePreview() = PreviewPaywall(PaywallState(PaywallOffer.Unavailable(StoreError.NOT_ON_SALE)))

@StackScreenPreview
@Composable
private fun LoadingPreview() = PreviewPaywall(PaywallState())
