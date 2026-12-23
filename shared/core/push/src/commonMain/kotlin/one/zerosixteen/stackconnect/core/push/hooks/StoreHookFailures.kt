package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure.Kind
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.alerts_work_only_with_accounts_you_added
import one.zerosixteen.stackconnect.core.resources.app_store_connect_alerts_need_an_account
import one.zerosixteen.stackconnect.core.resources.app_store_connect_didnt_answer_try_again
import one.zerosixteen.stackconnect.core.resources.app_store_connect_is_limiting_requests
import one.zerosixteen.stackconnect.core.resources.app_store_connect_no_longer_finds_this
import one.zerosixteen.stackconnect.core.resources.app_store_connect_refused_the_webhook
import one.zerosixteen.stackconnect.core.resources.app_store_connect_refused_this_accounts
import one.zerosixteen.stackconnect.core.resources.google_cloud_didnt_answer_try_again_in_a
import one.zerosixteen.stackconnect.core.resources.google_cloud_refused_the_change_try
import one.zerosixteen.stackconnect.core.resources.google_refused_this_accounts_key_connect
import one.zerosixteen.stackconnect.core.resources.no_apps_yet_they_show_here_after_the
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_are_on_for_20_apps_the
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_need_a_google_play
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_work_only_with_accounts
import one.zerosixteen.stackconnect.core.resources.the_cloud_pub_sub_api_is_off_in_project
import one.zerosixteen.stackconnect.core.resources.the_service_account_cant_manage_pub_sub
import one.zerosixteen.stackconnect.core.resources.this_accounts_key_is_missing_connect_the
import one.zerosixteen.stackconnect.core.resources.this_accounts_key_names_no_google_cloud
import one.zerosixteen.stackconnect.core.resources.this_app_already_has_10_webhooks_the
import one.zerosixteen.stackconnect.core.resources.this_apps_webhook_is_turned_off_in_app
import one.zerosixteen.stackconnect.core.resources.this_key_cant_manage_webhooks_use_a_key
import one.zerosixteen.stackconnect.core.resources.this_webhook_was_deleted_in_app_store
import one.zerosixteen.stackconnect.core.resources.your_organizations_policy_domain
import one.zerosixteen.stackconnect.core.resources.youre_offline_connect_to_the_internet
import one.zerosixteen.stackconnect.core.resources.youre_offline_try_again_when_youre_back
import org.jetbrains.compose.resources.StringResource
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory as Category

private fun failure(
    text: StringResource,
    category: Category,
    kind: Kind = Kind.OTHER,
    isRetryable: Boolean = false,
    cause: Throwable? = null,
) = PushFailure(kind, UiText.of(text), category, isRetryable, cause)

/** What only the state of an account or an app decides, before any call. */
internal object StoreHookRefusals {
    fun importedAppStoreAccount() = failure(Res.string.alerts_work_only_with_accounts_you_added, Category.UNKNOWN)

    fun apiKeyRequired() = failure(Res.string.app_store_connect_alerts_need_an_account, Category.UNKNOWN)

    fun webhookOff() = failure(Res.string.this_apps_webhook_is_turned_off_in_app, Category.UNKNOWN)

    fun importedPlayAccount() = failure(Res.string.revenue_alerts_work_only_with_accounts, Category.VALIDATION)

    fun noApps() = failure(Res.string.no_apps_yet_they_show_here_after_the, Category.VALIDATION)

    fun serviceAccountRequired() = failure(Res.string.revenue_alerts_need_a_google_play, Category.VALIDATION)

    fun missingProject() = failure(Res.string.this_accounts_key_names_no_google_cloud, Category.VALIDATION)
}

/** @param isWebhookCall it named one webhook: "not found" then means that this webhook is gone, not the app. */
@Suppress("CyclomaticComplexMethod")
internal fun appStoreFailure(error: AppError, isWebhookCall: Boolean = false): PushFailure = when (error) {
    is AppError.Offline, is AppError.Network -> {
        failure(Res.string.youre_offline_try_again_when_youre_back, Category.NETWORK, Kind.OFFLINE, isRetryable = true, error)
    }

    is AppError.Unauthorized -> {
        failure(Res.string.app_store_connect_refused_this_accounts, Category.INVALID_CREDENTIALS, cause = error)
    }

    is AppError.Forbidden -> {
        failure(Res.string.this_key_cant_manage_webhooks_use_a_key, Category.FORBIDDEN, Kind.APP_STORE_ROLE, cause = error)
    }

    is AppError.NotFound -> {
        if (isWebhookCall) {
            failure(Res.string.this_webhook_was_deleted_in_app_store, Category.WEBHOOK_REMOVED, Kind.WEBHOOK_REMOVED, cause = error)
        } else {
            failure(Res.string.app_store_connect_no_longer_finds_this, Category.SERVER, cause = error)
        }
    }

    is AppError.RateLimited -> {
        failure(Res.string.app_store_connect_is_limiting_requests, Category.SERVER, isRetryable = true, cause = error)
    }

    is AppError.Refused -> {
        when (error.reason) {
            Reason.TOO_MANY_WEBHOOKS -> {
                failure(Res.string.this_app_already_has_10_webhooks_the, Category.VALIDATION, cause = error)
            }

            Reason.MISSING_CREDENTIALS -> {
                failure(Res.string.this_accounts_key_is_missing_connect_the, Category.INVALID_CREDENTIALS, cause = error)
            }

            else -> {
                failure(Res.string.app_store_connect_refused_the_webhook, Category.VALIDATION, cause = error)
            }
        }
    }

    is AppError.Validation -> {
        failure(Res.string.app_store_connect_refused_the_webhook, Category.VALIDATION, cause = error)
    }

    else -> {
        val isRefused = error is AppError.Server && !error.isServerError
        if (isRefused) {
            failure(Res.string.app_store_connect_refused_the_webhook, Category.VALIDATION, cause = error)
        } else {
            failure(Res.string.app_store_connect_didnt_answer_try_again, Category.SERVER, isRetryable = true, cause = error)
        }
    }
}

/** What Google Cloud answered while the notifications of [projectId] were set up. */
internal fun pubSubFailure(error: AppError, projectId: String, serviceAccount: String? = null): PushFailure = when (error) {
    is AppError.Offline, is AppError.Network -> {
        failure(Res.string.youre_offline_connect_to_the_internet, Category.NETWORK, Kind.OFFLINE, isRetryable = true, error)
    }

    is AppError.Unauthorized -> {
        failure(Res.string.google_refused_this_accounts_key_connect, Category.INVALID_CREDENTIALS, cause = error)
    }

    is AppError.Forbidden -> {
        val text = UiText.of(Res.string.the_service_account_cant_manage_pub_sub, projectId)
        PushFailure(Kind.PUB_SUB_ROLE, text, Category.FORBIDDEN, cause = error, projectId = projectId, serviceAccount = serviceAccount)
    }

    is AppError.Refused -> {
        when (error.reason) {
            Reason.API_DISABLED -> {
                val text = UiText.of(Res.string.the_cloud_pub_sub_api_is_off_in_project, projectId)
                PushFailure(Kind.PUB_SUB_API, text, Category.FORBIDDEN, cause = error, projectId = projectId)
            }

            Reason.ORGANIZATION_POLICY -> {
                val text = UiText.of(Res.string.your_organizations_policy_domain)
                PushFailure(Kind.PUB_SUB_POLICY, text, Category.FORBIDDEN, cause = error, projectId = projectId)
            }

            Reason.MISSING_CREDENTIALS -> {
                failure(Res.string.this_accounts_key_is_missing_connect_the, Category.VALIDATION, cause = error)
            }

            else -> {
                failure(Res.string.google_cloud_refused_the_change_try, Category.UNKNOWN, cause = error)
            }
        }
    }

    else -> {
        if (error.isUnanswered) {
            failure(Res.string.google_cloud_didnt_answer_try_again_in_a, Category.SERVER, isRetryable = true, cause = error)
        } else {
            failure(Res.string.google_cloud_refused_the_change_try, Category.UNKNOWN, cause = error)
        }
    }
}

/** The push service has a limit of revenue hooks for each owner. */
internal fun PushFailure.orTooManyRevenueHooks(): PushFailure {
    val status = (cause as? RelayError.Rejected)?.status
    if (status != CONFLICT) return this
    return failure(Res.string.revenue_alerts_are_on_for_20_apps_the, Category.SERVER, cause = cause)
}

private const val CONFLICT = 409
