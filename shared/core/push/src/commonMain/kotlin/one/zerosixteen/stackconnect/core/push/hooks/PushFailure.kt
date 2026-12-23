package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_push_device_not_verified
import one.zerosixteen.stackconnect.core.resources.live_ci_runs_arent_available_for_this
import one.zerosixteen.stackconnect.core.resources.push_isnt_configured_in_this_build_of
import one.zerosixteen.stackconnect.core.resources.stackconnects_push_service_didnt_answer
import one.zerosixteen.stackconnect.core.resources.this_device_is_no_longer_set_up_for_live
import one.zerosixteen.stackconnect.core.resources.youre_offline_connect_to_the_internet

/** Why alerts could not be turned on or off, in words for the row it happened on. */
class PushFailure(
    val kind: Kind,
    val text: UiText,
    val category: AnalyticsErrorCategory,
    val isRetryable: Boolean = false,
    cause: Throwable? = null,
    /** The Google Cloud project somebody has to change. */
    val projectId: String? = null,
    /** The service account that needs it. Personal data: for the message to an administrator only. */
    val serviceAccount: String? = null,
) : Exception(category.value, cause) {
    /** What the screen can offer about it. */
    enum class Kind {
        OTHER,
        OFFLINE,

        /** The token, or the person, may not manage webhooks. */
        HOST_PERMISSION,

        /** Azure DevOps: the token is fine, the person needs the permission. */
        HOST_PROJECT_PERMISSION,

        /** It is off, and some webhooks stay on the host. */
        LEFT_ON_HOST,

        /** The key of App Store Connect may not manage webhooks. */
        APP_STORE_ROLE,

        /** Someone deleted the webhook in App Store Connect. */
        WEBHOOK_REMOVED,

        /** Google Cloud: a role, an API or a policy that only an administrator gives. */
        PUB_SUB_ROLE,
        PUB_SUB_API,
        PUB_SUB_POLICY,
    }

    override fun toString(): String = "PushFailure($kind, ${category.value})"

    companion object {
        fun of(error: RelayError): PushFailure = when (error) {
            is RelayError.Offline -> PushFailure(
                Kind.OFFLINE,
                UiText.of(Res.string.youre_offline_connect_to_the_internet),
                AnalyticsErrorCategory.NETWORK,
                isRetryable = true,
                error,
            )

            is RelayError.Unauthorized, is RelayError.NotRegistered -> PushFailure(
                Kind.OTHER,
                UiText.of(Res.string.this_device_is_no_longer_set_up_for_live),
                AnalyticsErrorCategory.INVALID_CREDENTIALS,
                cause = error,
            )

            else -> PushFailure(Kind.OTHER, UiText.of(error.textResource), error.hookCategory, error.isRetryable, error)
        }

        private val RelayError.textResource
            get() = when (this) {
                is RelayError.NotConfigured -> Res.string.push_isnt_configured_in_this_build_of
                is RelayError.AttestationFailed -> Res.string.android_push_device_not_verified
                is RelayError.NotSupported -> Res.string.live_ci_runs_arent_available_for_this
                else -> Res.string.stackconnects_push_service_didnt_answer
            }

        private val RelayError.hookCategory: AnalyticsErrorCategory
            get() = if (this is RelayError.Network) AnalyticsErrorCategory.NETWORK else AnalyticsErrorCategory.SERVER
    }
}
