package one.zerosixteen.stackconnect.feature.billing.common

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.billing.PushPlanOffer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_billing_failed
import one.zerosixteen.stackconnect.core.resources.android_billing_offline
import one.zerosixteen.stackconnect.core.resources.android_billing_plans_no_store
import one.zerosixteen.stackconnect.core.resources.android_billing_plans_not_for_sale
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_slash_month
import one.zerosixteen.stackconnect.core.resources.push_onb_owned_slash_year
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_not_allowed
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_monthly
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_monthly_no_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_monthly_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_yearly
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_yearly_no_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_plan_yearly_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_renew_monthly
import one.zerosixteen.stackconnect.core.resources.push_onb_renew_monthly_trial
import one.zerosixteen.stackconnect.core.resources.push_onb_renew_rest_free
import one.zerosixteen.stackconnect.core.resources.push_onb_renew_yearly
import one.zerosixteen.stackconnect.core.resources.push_onb_renew_yearly_trial
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val PushPlan.title: StringResource
    get() = if (this == PushPlan.YEARLY) Res.string.push_onb_plan_yearly else Res.string.push_onb_plan_monthly

/** As analytics names it. */
internal val PushPlan.kind: String get() = if (this == PushPlan.YEARLY) "yearly" else "monthly"

/** "$9.99/year". */
@Composable
internal fun PushPlanOffer.priceOfPeriod(): String = stringResource(
    if (plan == PushPlan.YEARLY) Res.string.push_onb_owned_slash_year else Res.string.push_onb_owned_slash_month,
    price,
)

/** What there is to know next to the price: the free time, or how a year compares with a month. */
@Composable
internal fun PushPlanOffer.detail(): String? {
    val days = trialDays
    return when {
        days != null && plan == PushPlan.YEARLY -> stringResource(Res.string.push_onb_plan_yearly_trial, days, price)
        days != null -> stringResource(Res.string.push_onb_plan_monthly_trial, days, price)
        plan == PushPlan.YEARLY -> pricePerMonth()?.let { stringResource(Res.string.push_onb_plan_yearly_no_trial, it) }
        else -> stringResource(Res.string.push_onb_plan_monthly_no_trial)
    }
}

/** Price, period, free time and how to cancel: Google Play wants them where the offer is. */
@Composable
internal fun PushPlanOffer.terms(): String {
    val days = trialDays
    val terms = when {
        days != null && plan == PushPlan.YEARLY -> stringResource(Res.string.push_onb_renew_yearly_trial, price, days)
        days != null -> stringResource(Res.string.push_onb_renew_monthly_trial, price, days)
        plan == PushPlan.YEARLY -> stringResource(Res.string.push_onb_renew_yearly, price)
        else -> stringResource(Res.string.push_onb_renew_monthly, price)
    }
    return "$terms ${stringResource(Res.string.push_onb_renew_rest_free)}"
}

internal val StoreError.category: AnalyticsErrorCategory
    get() = when (this) {
        StoreError.NETWORK -> AnalyticsErrorCategory.NETWORK
        StoreError.NOT_ALLOWED -> AnalyticsErrorCategory.FORBIDDEN
        StoreError.ALREADY_OWNED -> AnalyticsErrorCategory.DUPLICATE
        StoreError.NOT_ON_SALE, StoreError.OTHER -> AnalyticsErrorCategory.UNKNOWN
    }

/** Why no plan can be shown. */
internal val StoreError.plansText: StringResource
    get() = when (this) {
        StoreError.NETWORK, StoreError.OTHER, StoreError.ALREADY_OWNED -> Res.string.android_billing_offline
        StoreError.NOT_ALLOWED -> Res.string.android_billing_plans_no_store
        StoreError.NOT_ON_SALE -> Res.string.android_billing_plans_not_for_sale
    }

/** Why a purchase of a plan did not work. */
internal val StoreError.purchaseText: StringResource
    get() = when (this) {
        StoreError.NETWORK -> Res.string.android_billing_offline
        StoreError.NOT_ALLOWED -> Res.string.push_onb_paywall_not_allowed
        StoreError.NOT_ON_SALE -> Res.string.android_billing_plans_not_for_sale
        StoreError.ALREADY_OWNED, StoreError.OTHER -> Res.string.android_billing_failed
    }

/** Nobody pays for push here, for sure. What is not known counts as paid: who pays is not asked for a tip. */
internal val PushEntitlement.isKnownToBeAbsent: Boolean
    get() = this == PushEntitlement.None || this == PushEntitlement.NotConfigured || this is PushEntitlement.Lapsed
