package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_e42c
import one.zerosixteen.stackconnect.core.resources.choose_the_viewer_role_and_click_add
import one.zerosixteen.stackconnect.core.resources.click_grant_access
import one.zerosixteen.stackconnect.core.resources.click_save
import one.zerosixteen.stackconnect.core.resources.click_then_add_users
import one.zerosixteen.stackconnect.core.resources.enter_the_email
import one.zerosixteen.stackconnect.core.resources.enter_the_email_of_the_account_that
import one.zerosixteen.stackconnect.core.resources.firebase_access_remote_config_greeting
import one.zerosixteen.stackconnect.core.resources.firebase_access_remote_config_role
import one.zerosixteen.stackconnect.core.resources.go_to_admin_property_access_management
import one.zerosixteen.stackconnect.core.resources.google_analytics_access_request
import one.zerosixteen.stackconnect.core.resources.google_cloud_access_request
import one.zerosixteen.stackconnect.core.resources.hi_could_you_give_an_account_access_to
import one.zerosixteen.stackconnect.core.resources.hi_could_you_give_an_account_access_to_ebea
import one.zerosixteen.stackconnect.core.resources.hi_could_you_give_an_account_viewer
import one.zerosixteen.stackconnect.core.resources.in_new_principals_enter
import one.zerosixteen.stackconnect.core.resources.in_new_principals_enter_the_email_of_the
import one.zerosixteen.stackconnect.core.resources.in_select_a_role_choose_firebase
import one.zerosixteen.stackconnect.core.resources.in_select_a_role_choose_firebase_cloud
import one.zerosixteen.stackconnect.core.resources.let_me_know_when_its_done_and_ill_try
import one.zerosixteen.stackconnect.core.resources.open_google_analytics_6613
import one.zerosixteen.stackconnect.core.resources.open_iam_for_the_project
import one.zerosixteen.stackconnect.core.resources.project_ca0d
import one.zerosixteen.stackconnect.core.resources.thanks
import org.jetbrains.compose.resources.getString

/** A message that asks for access: what is needed, for whom and how to give it. It names the project, never the app's user. */
@Immutable
data class AccessRequest(val kind: Kind, val projectId: String, val email: String?) {
    /** @param raw how the analytics calls it */
    enum class Kind(val raw: String) {
        REMOTE_CONFIG("firebase_remote_config_viewer"),
        MESSAGING("firebase_messaging_access"),
        ANALYTICS("firebase_analytics_viewer"),
        ANALYTICS_PROPERTY("analytics_property_viewer"),
    }

    /** What the analytics learns when it is sent, and nothing of the project. */
    val details: Map<String, AnalyticsValue>
        get() = mapOf(
            AnalyticsParameterKey.KIND to ProviderType.FIREBASE.raw.analytics,
            AnalyticsParameterKey.PERMISSION to kind.raw.analytics,
        )
}

internal class SharedText(val text: String, val subject: String)

internal suspend fun AccessRequest.compose(): SharedText {
    val isProperty = kind == AccessRequest.Kind.ANALYTICS_PROPERTY
    val steps = if (isProperty) propertySteps() else projectSteps()
    val subject = if (isProperty) Res.string.google_analytics_access_request else Res.string.google_cloud_access_request
    val text = listOf(
        getString(greeting),
        listOfNotNull(
            getString(Res.string.project_ca0d, projectId),
            email?.let { getString(Res.string.account_e42c, it) },
        ).joinToString("\n"),
        steps.mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n"),
        "${getString(Res.string.let_me_know_when_its_done_and_ill_try)}\n${getString(Res.string.thanks)}",
    )
    return SharedText(text.joinToString("\n\n"), getString(subject, projectId))
}

private val AccessRequest.greeting
    get() = when (kind) {
        AccessRequest.Kind.REMOTE_CONFIG -> Res.string.firebase_access_remote_config_greeting
        AccessRequest.Kind.MESSAGING -> Res.string.hi_could_you_give_an_account_access_to
        AccessRequest.Kind.ANALYTICS -> Res.string.hi_could_you_give_an_account_access_to_ebea
        AccessRequest.Kind.ANALYTICS_PROPERTY -> Res.string.hi_could_you_give_an_account_viewer
    }

private suspend fun AccessRequest.projectSteps(): List<String> {
    val role = when (kind) {
        AccessRequest.Kind.REMOTE_CONFIG -> Res.string.firebase_access_remote_config_role
        AccessRequest.Kind.MESSAGING -> Res.string.in_select_a_role_choose_firebase_cloud
        else -> Res.string.in_select_a_role_choose_firebase
    }
    return listOf(
        getString(Res.string.open_iam_for_the_project, iamPage(projectId)),
        getString(Res.string.click_grant_access),
        email?.let { getString(Res.string.in_new_principals_enter, it) } ?: getString(Res.string.in_new_principals_enter_the_email_of_the),
        getString(role),
        getString(Res.string.click_save),
    )
}

private suspend fun AccessRequest.propertySteps() = listOf(
    getString(Res.string.open_google_analytics_6613, ANALYTICS_PAGE),
    getString(Res.string.go_to_admin_property_access_management),
    getString(Res.string.click_then_add_users),
    email?.let { getString(Res.string.enter_the_email, it) } ?: getString(Res.string.enter_the_email_of_the_account_that),
    getString(Res.string.choose_the_viewer_role_and_click_add),
)
