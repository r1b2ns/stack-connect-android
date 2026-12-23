package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.could_you_enable_this_api_in_our_google
import one.zerosixteen.stackconnect.core.resources.could_you_grant_access_to_our_firebase
import one.zerosixteen.stackconnect.core.resources.could_you_grant_viewer_access_to_our
import one.zerosixteen.stackconnect.core.resources.enable_api
import one.zerosixteen.stackconnect.core.resources.open_google_analytics
import one.zerosixteen.stackconnect.core.resources.open_google_cloud_iam
import one.zerosixteen.stackconnect.core.resources.this_needs_a_google_permission_you_didnt
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import java.net.URLEncoder

/** A part of Firebase with its own access and its own words for a refusal. */
enum class FirebaseArea { PROJECTS, REMOTE_CONFIG, MESSAGING, ANALYTICS }

/** A page of a Google console that solves a refusal, for the user or for somebody with more rights. */
@Immutable
data class ConsoleLink(val title: UiText, val url: String, val shareIntro: UiText, val button: AnalyticsButton) {
    companion object {
        fun enableApi(url: String) =
            ConsoleLink(
                UiText.of(Res.string.enable_api),
                url,
                UiText.of(Res.string.could_you_enable_this_api_in_our_google),
                AnalyticsButton.ENABLE_API,
            )

        fun iam(projectId: String) = ConsoleLink(
            UiText.of(Res.string.open_google_cloud_iam),
            iamPage(projectId),
            UiText.of(Res.string.could_you_grant_access_to_our_firebase),
            AnalyticsButton.OPEN_IAM,
        )

        val googleAnalytics = ConsoleLink(
            UiText.of(Res.string.open_google_analytics),
            ANALYTICS_PAGE,
            UiText.of(Res.string.could_you_grant_viewer_access_to_our),
            AnalyticsButton.OPEN_GOOGLE_ANALYTICS,
        )
    }
}

/** Why a screen of Firebase has nothing to show, and what the user can do about it. */
@Immutable
sealed interface FirebaseFailure {
    val category: AnalyticsErrorCategory

    /** The Google login has to sign in again. */
    data class SignIn(val message: UiText) : FirebaseFailure {
        override val category get() = AnalyticsErrorCategory.INVALID_CREDENTIALS
    }

    /** The Google login has to allow one more thing. */
    data class Grant(val area: FirebaseArea) : FirebaseFailure {
        override val category get() = AnalyticsErrorCategory.SCOPE_DENIED
    }

    /** The app does not ask a Google login for this access: only a key works. */
    data class KeyRequired(val message: UiText) : FirebaseFailure {
        override val category get() = AnalyticsErrorCategory.SCOPE_DENIED
    }

    /** @param request what to send to somebody who can give the access. */
    data class Refused(
        val message: UiText,
        override val category: AnalyticsErrorCategory,
        val detail: String? = null,
        val link: ConsoleLink? = null,
        /** The account that needs the access. */
        val email: String? = null,
        val request: AccessRequest? = null,
    ) : FirebaseFailure

    /** @param isDisconnected only connecting the account again helps. */
    data class Other(
        val message: UiText,
        override val category: AnalyticsErrorCategory,
        val detail: String? = null,
        val isDisconnected: Boolean = false,
    ) : FirebaseFailure
}

/** The failure in one line, for a snackbar or a dialog. */
val FirebaseFailure.text: UiText
    get() = when (this) {
        is FirebaseFailure.SignIn -> message
        is FirebaseFailure.Grant -> UiText.of(Res.string.this_needs_a_google_permission_you_didnt)
        is FirebaseFailure.KeyRequired -> message
        is FirebaseFailure.Refused -> message
        is FirebaseFailure.Other -> message
    }

val FirebaseFailure.details: String?
    get() = when (this) {
        is FirebaseFailure.Refused -> detail
        is FirebaseFailure.Other -> detail
        else -> null
    }

/** The change was sent and nobody knows whether it was made. */
val AppError.isUncertain: Boolean
    get() = isAmbiguous || this is AppError.InvalidResponse || (this is AppError.Refused && reason == Reason.RESULT_UNKNOWN)

internal fun iamPage(projectId: String) = "https://console.cloud.google.com/iam-admin/iam?project=${encoded(projectId)}"

internal const val ANALYTICS_PAGE = "https://analytics.google.com/analytics/web/"

internal fun encoded(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
