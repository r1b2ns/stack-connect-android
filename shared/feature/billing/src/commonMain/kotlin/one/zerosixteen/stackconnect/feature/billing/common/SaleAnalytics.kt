package one.zerosixteen.stackconnect.feature.billing.common

import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.billing.PushSale

/** How analytics calls the end of a sale. */
internal val PushSale.result: AnalyticsResult
    get() = when (this) {
        PushSale.Active, PushSale.Unconfirmed -> AnalyticsResult.SUCCESS
        PushSale.Canceled -> AnalyticsResult.CANCELLED
        PushSale.Pending -> AnalyticsResult.PENDING
        PushSale.Nothing, is PushSale.Failed -> AnalyticsResult.FAILURE
    }

/** @param kind the plan, or that it was a restore */
internal fun PushSale.details(kind: String): Map<String, AnalyticsValue> = buildMap {
    put(AnalyticsParameterKey.KIND, kind.analytics)
    if (this@details is PushSale.Failed) put(AnalyticsParameterKey.ERROR_CATEGORY, error.category.value.analytics)
}
