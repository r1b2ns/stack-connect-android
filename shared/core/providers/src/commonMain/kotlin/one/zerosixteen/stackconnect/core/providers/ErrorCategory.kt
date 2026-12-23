package one.zerosixteen.stackconnect.core.providers

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason

/** What analytics learns about a failure: its kind, never its text. */
val AppError.errorCategory: AnalyticsErrorCategory
    get() = when (this) {
        is AppError.Offline, is AppError.Network -> AnalyticsErrorCategory.NETWORK
        is AppError.Unauthorized -> AnalyticsErrorCategory.INVALID_CREDENTIALS
        is AppError.Forbidden -> AnalyticsErrorCategory.FORBIDDEN
        is AppError.Server -> if (status in serverErrors) AnalyticsErrorCategory.SERVER else AnalyticsErrorCategory.UNKNOWN
        is AppError.InvalidResponse -> AnalyticsErrorCategory.SERVER
        is AppError.Refused -> reason.errorCategory
        is AppError.Validation -> AnalyticsErrorCategory.VALIDATION
        is AppError.Storage -> AnalyticsErrorCategory.STORAGE
        is AppError.NotFound, is AppError.RateLimited, is AppError.Unsupported, is AppError.Unknown -> AnalyticsErrorCategory.UNKNOWN
    }

private val serverErrors = 500..599

private val Reason.errorCategory: AnalyticsErrorCategory
    get() = when (this) {
        Reason.APPLE_SESSION_EXPIRED, Reason.GOOGLE_SESSION_EXPIRED, Reason.MISSING_CREDENTIALS -> {
            AnalyticsErrorCategory.INVALID_CREDENTIALS
        }

        Reason.PENDING_AGREEMENTS, Reason.ORGANIZATION_POLICY, Reason.NOT_ALLOWED_BY_ACCOUNT, Reason.FEATURE_OFF,
        Reason.SINGLE_SIGN_ON_REQUIRED, Reason.NOT_ADMIN, Reason.NOT_AN_APPROVER, Reason.SELF_APPROVAL_NOT_ALLOWED,
        -> {
            AnalyticsErrorCategory.FORBIDDEN
        }

        Reason.SCOPE_MISSING -> {
            AnalyticsErrorCategory.SCOPE_DENIED
        }

        Reason.API_DISABLED -> {
            AnalyticsErrorCategory.SERVER
        }

        else -> {
            AnalyticsErrorCategory.UNKNOWN
        }
    }
