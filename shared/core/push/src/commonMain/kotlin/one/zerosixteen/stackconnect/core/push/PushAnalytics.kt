package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.push.relay.RelayError

/** Without a screen: it can happen while none shows. */
internal fun AnalyticsTracker.trackReportFailure(error: RelayError) = track(
    AnalyticsEvent.action(
        AnalyticsAction.ENTITLEMENT_REPORT_FAILED,
        AnalyticsResult.FAILURE,
        screen = null,
        details = mapOf(AnalyticsParameterKey.ERROR_CATEGORY to error.reportCategory.value.analytics),
    ),
)

/** "Approve" and "Reject" run while no screen shows. */
internal fun AnalyticsTracker.trackReview(
    decision: CodeDeploymentDecision,
    source: AnalyticsDeploymentReviewSource,
    failure: AnalyticsErrorCategory?,
) = track(
    AnalyticsEvent.action(
        AnalyticsAction.REVIEW_DEPLOYMENT,
        if (failure == null) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
        screen = null,
        details = buildMap {
            put(AnalyticsParameterKey.VERDICT, decision.name.lowercase().analytics)
            put(AnalyticsParameterKey.SOURCE, source.value.analytics)
            failure?.let { put(AnalyticsParameterKey.ERROR_CATEGORY, it.value.analytics) }
        },
    ),
)

private val RelayError.reportCategory: AnalyticsErrorCategory
    get() = when (this) {
        is RelayError.Offline, is RelayError.Network -> AnalyticsErrorCategory.NETWORK

        is RelayError.Server, is RelayError.RateLimited -> AnalyticsErrorCategory.SERVER

        is RelayError.Rejected -> AnalyticsErrorCategory.VALIDATION

        is RelayError.Unauthorized, is RelayError.AttestationFailed -> AnalyticsErrorCategory.FORBIDDEN

        is RelayError.NotConfigured, is RelayError.NotRegistered, is RelayError.NotFound, is RelayError.NotSupported,
        is RelayError.InvalidResponse,
        -> AnalyticsErrorCategory.UNKNOWN
    }
