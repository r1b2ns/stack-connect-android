package one.zerosixteen.stackconnect.feature.billing.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.billing.PushPlanOffer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.billing.StorePrice
import one.zerosixteen.stackconnect.core.billing.StoreSubscriptionProduct
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_billing_change_blocked
import one.zerosixteen.stackconnect.core.resources.android_billing_change_plan
import one.zerosixteen.stackconnect.core.resources.android_billing_change_plan_text
import one.zerosixteen.stackconnect.core.resources.android_billing_change_to_monthly
import one.zerosixteen.stackconnect.core.resources.android_billing_change_to_yearly
import one.zerosixteen.stackconnect.core.resources.android_billing_changed_to_monthly
import one.zerosixteen.stackconnect.core.resources.android_billing_changed_to_yearly
import one.zerosixteen.stackconnect.core.resources.android_billing_current_plan
import one.zerosixteen.stackconnect.core.resources.android_billing_loading_plans
import one.zerosixteen.stackconnect.core.resources.android_billing_plans_unavailable
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_pending
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_manage
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.feature.billing.common.plansText
import one.zerosixteen.stackconnect.feature.billing.common.priceOfPeriod
import one.zerosixteen.stackconnect.feature.billing.common.purchaseText
import one.zerosixteen.stackconnect.feature.billing.common.terms
import one.zerosixteen.stackconnect.feature.billing.common.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

internal class ChangePlanActions(
    val onBack: () -> Unit = {},
    val onChange: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onManage: () -> Unit = {},
)

@Composable
internal fun ChangePlan(navigator: Navigator) {
    val viewModel = koinViewModel<ChangePlanViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChangePlanScreen(state, ChangePlanActions(navigator::back, viewModel::onChange, viewModel::onRetry, viewModel::onManage))
}

@Composable
internal fun ChangePlanScreen(state: ChangePlanState, actions: ChangePlanActions, modifier: Modifier = Modifier) = StackScaffold(
    // Its column is narrower than a list.
    fillsWidth = true,
    topBar = { StackTopAppBar(stringResource(Res.string.android_billing_change_plan), onBack = actions.onBack, scrollBehavior = it) },
    modifier = modifier,
    bottomBar = { Buttons(state, actions) },
) { padding ->
    when (val change = state.change) {
        PlanChange.Loading -> {
            StackLoading(Modifier.padding(padding), stringResource(Res.string.android_billing_loading_plans))
        }

        is PlanChange.Unavailable -> {
            StackEmptyState(
                stringResource(Res.string.android_billing_plans_unavailable),
                Modifier.padding(padding),
                stringResource(change.error.plansText),
                StackIcons.CreditCardFilled,
                stringResource(Res.string.retry_9420),
                actions.onRetry,
            )
        }

        PlanChange.Blocked -> {
            StackEmptyState(
                stringResource(Res.string.android_billing_plans_unavailable),
                Modifier.padding(padding),
                stringResource(Res.string.android_billing_change_blocked),
                StackIcons.CreditCardFilled,
                stringResource(Res.string.push_settings_sub_manage),
                actions.onManage,
            )
        }

        is PlanChange.Done -> {
            StackEmptyState(
                stringResource(
                    if (change.plan == PushPlan.YEARLY) {
                        Res.string.android_billing_changed_to_yearly
                    } else {
                        Res.string.android_billing_changed_to_monthly
                    },
                ),
                Modifier.padding(padding).semantics { liveRegion = LiveRegionMode.Polite },
                icon = StackIcons.CheckCircleFilled,
            )
        }

        is PlanChange.Ready -> {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = Sizes.maxContentWidth)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = screenMargin(), vertical = Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) { Plans(state, change.offer) }
            }
        }
    }
}

@Composable
private fun Plans(state: ChangePlanState, offer: PushPlanOffer) {
    Text(
        stringResource(Res.string.android_billing_change_plan_text),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    state.current?.let {
        StackCard(
            title = stringResource(it.title),
            subtitle = stringResource(Res.string.android_billing_current_plan),
        ) {}
    }
    StackCard(title = stringResource(offer.plan.title), subtitle = offer.priceOfPeriod()) {
        val text = if (offer.plan == PushPlan.YEARLY) {
            stringResource(Res.string.android_billing_change_to_yearly, offer.price)
        } else {
            stringResource(Res.string.android_billing_change_to_monthly, offer.price)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
    val note = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (state.isPending) StackMessageCard(stringResource(Res.string.push_onb_paywall_pending), note, tone = StatusTone.INFO)
    state.error?.let { StackMessageCard(stringResource(it.purchaseText), note, tone = StatusTone.ERROR) }
    Text(
        offer.terms(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun Buttons(state: ChangePlanState, actions: ChangePlanActions) {
    when (state.change) {
        is PlanChange.Ready -> StackFlowActions(
            stringResource(Res.string.android_billing_change_plan),
            actions.onChange,
            isPrimaryBusy = state.isBuying,
        )

        is PlanChange.Done -> StackFlowActions(stringResource(Res.string.done), actions.onBack)

        PlanChange.Loading, PlanChange.Blocked, is PlanChange.Unavailable -> Unit
    }
}

private val previewOffer =
    PushPlanOffer(PushPlan.YEARLY, StoreSubscriptionProduct(PushPlan.YEARLY.productId, StorePrice("$9.99", 9_990_000, "USD"), ""))

@Composable
private fun PreviewChange(state: ChangePlanState) = PreviewTheme { ChangePlanScreen(state, ChangePlanActions()) }

@StackScreenPreview
@Composable
private fun ReadyPreview() = PreviewChange(ChangePlanState(PushPlan.MONTHLY, PlanChange.Ready(previewOffer)))

@StackScreenPreview
@Composable
private fun FailedPreview() =
    PreviewChange(ChangePlanState(PushPlan.MONTHLY, PlanChange.Ready(previewOffer), error = StoreError.NETWORK))

@StackScreenPreview
@Composable
private fun BlockedPreview() = PreviewChange(ChangePlanState(change = PlanChange.Blocked))

@StackScreenPreview
@Composable
private fun DonePreview() = PreviewChange(ChangePlanState(PushPlan.MONTHLY, PlanChange.Done(PushPlan.YEARLY)))
