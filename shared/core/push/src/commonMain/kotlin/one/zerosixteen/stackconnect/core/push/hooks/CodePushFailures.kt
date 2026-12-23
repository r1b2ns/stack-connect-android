package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure.Kind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.azure_devops_didnt_allow_service_hooks
import one.zerosixteen.stackconnect.core.resources.azure_devops_didnt_let_you_delete_some
import one.zerosixteen.stackconnect.core.resources.didnt_allow_a_webhook_here_check_that
import one.zerosixteen.stackconnect.core.resources.github_didnt_allow_a_webhook_here_you
import one.zerosixteen.stackconnect.core.resources.live_ci_runs_for_are_coming_soon
import one.zerosixteen.stackconnect.core.resources.refused_the_webhook_try_again_later
import one.zerosixteen.stackconnect.core.resources.this_accounts_token_is_missing_connect
import one.zerosixteen.stackconnect.core.resources.your_token_is_fine_but_you_cant_create

/** What a code host answered to a call about webhooks. */
internal fun codeHostFailure(error: AppError, host: CodeHostKind): PushFailure {
    val reason = (error as? AppError.Refused)?.reason
    return when {
        reason == Reason.MISSING_CREDENTIALS -> {
            val text = UiText.of(Res.string.this_accounts_token_is_missing_connect)
            PushFailure(Kind.OTHER, text, AnalyticsErrorCategory.INVALID_CREDENTIALS, cause = error)
        }

        reason == Reason.HOST_NOT_AVAILABLE -> {
            val text = UiText.of(Res.string.live_ci_runs_for_are_coming_soon, host.displayName)
            PushFailure(Kind.OTHER, text, AnalyticsErrorCategory.UNKNOWN, cause = error)
        }

        reason == Reason.NOT_ADMIN && host == CodeHostKind.AZURE_DEV_OPS -> {
            val text = UiText.of(Res.string.your_token_is_fine_but_you_cant_create)
            PushFailure(Kind.HOST_PROJECT_PERMISSION, text, AnalyticsErrorCategory.FORBIDDEN, cause = error)
        }

        // A host hides what the token may not see.
        error is AppError.Forbidden || error is AppError.NotFound || reason == Reason.SCOPE_MISSING || reason == Reason.NOT_ADMIN -> {
            PushFailure(Kind.HOST_PERMISSION, permissionText(host), AnalyticsErrorCategory.FORBIDDEN, cause = error)
        }

        reason == Reason.REJECTED -> {
            val text = UiText.of(Res.string.refused_the_webhook_try_again_later, host.displayName)
            PushFailure(Kind.OTHER, text, AnalyticsErrorCategory.UNKNOWN, cause = error)
        }

        else -> {
            val text = CodeHostErrors(host).text(error, CodeHostErrors.Operation.WEBHOOK).title
            val kind = if (error is AppError.Offline) Kind.OFFLINE else Kind.OTHER
            PushFailure(kind, text, error.errorCategory, isRetryable = error !is AppError.Unauthorized, error)
        }
    }
}

internal fun leftOnHost(host: CodeHostKind): PushFailure {
    val isAzure = host == CodeHostKind.AZURE_DEV_OPS
    val text = if (isAzure) UiText.of(Res.string.azure_devops_didnt_let_you_delete_some) else permissionText(host)
    return PushFailure(Kind.LEFT_ON_HOST, text, AnalyticsErrorCategory.FORBIDDEN)
}

private fun permissionText(host: CodeHostKind): UiText = when (host) {
    CodeHostKind.GITHUB -> UiText.of(Res.string.github_didnt_allow_a_webhook_here_you)
    CodeHostKind.AZURE_DEV_OPS -> UiText.of(Res.string.azure_devops_didnt_allow_service_hooks)
    CodeHostKind.GITLAB, CodeHostKind.UNKNOWN -> UiText.of(Res.string.didnt_allow_a_webhook_here_check_that, host.displayName)
}
