package one.zerosixteen.stackconnect.feature.accounts.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allAccountPermissions
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_status
import one.zerosixteen.stackconnect.core.resources.action_needed
import one.zerosixteen.stackconnect.core.resources.add
import one.zerosixteen.stackconnect.core.resources.admin
import one.zerosixteen.stackconnect.core.resources.analytics
import one.zerosixteen.stackconnect.core.resources.android_sign_in_expired
import one.zerosixteen.stackconnect.core.resources.api_key
import one.zerosixteen.stackconnect.core.resources.app_manager
import one.zerosixteen.stackconnect.core.resources.app_store_connect_has_agreements_waiting
import one.zerosixteen.stackconnect.core.resources.apple_id
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.certificates_identifiers_devices
import one.zerosixteen.stackconnect.core.resources.code_new_release_compare_with_none
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.customer_support
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.developer
import one.zerosixteen.stackconnect.core.resources.disconnected
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.finance
import one.zerosixteen.stackconnect.core.resources.google_account
import one.zerosixteen.stackconnect.core.resources.imported
import one.zerosixteen.stackconnect.core.resources.manage_app_listing_metadata_and_pricing
import one.zerosixteen.stackconnect.core.resources.manage_app_versions_builds_and_releases
import one.zerosixteen.stackconnect.core.resources.manage_beta_groups_testers_and_builds
import one.zerosixteen.stackconnect.core.resources.manage_certificates_identifiers_devices
import one.zerosixteen.stackconnect.core.resources.manage_team_members_roles_and_access
import one.zerosixteen.stackconnect.core.resources.manager_and_reply_users_app_review
import one.zerosixteen.stackconnect.core.resources.marketing
import one.zerosixteen.stackconnect.core.resources.personal_access_token
import one.zerosixteen.stackconnect.core.resources.reconnecting
import one.zerosixteen.stackconnect.core.resources.review_and_rating
import one.zerosixteen.stackconnect.core.resources.sales_8de4
import one.zerosixteen.stackconnect.core.resources.service_account_key
import one.zerosixteen.stackconnect.core.resources.testflight
import one.zerosixteen.stackconnect.core.resources.the_credentials_of_this_account_are
import one.zerosixteen.stackconnect.core.resources.the_sign_in_of_this_account_expired
import one.zerosixteen.stackconnect.core.resources.this_shared_account_expired_re_import
import one.zerosixteen.stackconnect.core.resources.this_shared_account_expires_within_24
import one.zerosixteen.stackconnect.core.resources.unspecified
import one.zerosixteen.stackconnect.core.resources.users
import one.zerosixteen.stackconnect.core.resources.versions_f89e
import one.zerosixteen.stackconnect.core.resources.view
import one.zerosixteen.stackconnect.core.resources.view_app_analytics_trends_and_metrics
import one.zerosixteen.stackconnect.core.resources.view_release_status_tracks_and_releases
import one.zerosixteen.stackconnect.core.resources.view_the_developer_accounts_users_invite
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.text.DateFormat
import java.util.Date
import kotlin.time.Instant

/** How the account signs in, in the words of the lists. */
internal val AccountModel.connection: UiText
    get() = UiText.of(
        when (authMethod) {
            AccountAuthMethod.GOOGLE_SIGN_IN -> Res.string.google_account
            AccountAuthMethod.APPLE_ID_SIGN_IN -> Res.string.apple_id
            AccountAuthMethod.ACCESS_TOKEN -> Res.string.personal_access_token
            AccountAuthMethod.KEY_FILE -> if (providerType == ProviderType.APPLE) Res.string.api_key else Res.string.service_account_key
        },
    )

internal val AccountRole.title: UiText
    get() = UiText.of(
        when (this) {
            AccountRole.UNSPECIFIED -> Res.string.unspecified
            AccountRole.ADMIN -> Res.string.admin
            AccountRole.APP_MANAGER -> Res.string.app_manager
            AccountRole.DEVELOPER -> Res.string.developer
            AccountRole.MARKETING -> Res.string.marketing
            AccountRole.SALES -> Res.string.sales_8de4
            AccountRole.FINANCE -> Res.string.finance
            AccountRole.CUSTOMER_SUPPORT -> Res.string.customer_support
        },
    )

/** The services whose accounts carry a role: it is only a label. */
internal val ProviderType.hasRole: Boolean get() = this == ProviderType.APPLE || this == ProviderType.FIREBASE

internal val AccountOrigin.title: UiText
    get() = UiText.of(if (this == AccountOrigin.IMPORTED) Res.string.imported else Res.string.created)

internal fun AccountRuleResource.title(): UiText = UiText.of(
    when (this) {
        AccountRuleResource.APPS -> Res.string.apps_89dd
        AccountRuleResource.VERSION -> Res.string.versions_f89e
        AccountRuleResource.USERS -> Res.string.users
        AccountRuleResource.REVIEW -> Res.string.review_and_rating
        AccountRuleResource.TEST_FLIGHT -> Res.string.testflight
        AccountRuleResource.ANALYTICS -> Res.string.analytics
        AccountRuleResource.PROVISIONING -> Res.string.certificates_identifiers_devices
    },
)

/** What the permissions of a resource let someone do. */
internal fun AccountRuleResource.explanation(provider: ProviderType): UiText {
    val isPlay = provider == ProviderType.GOOGLE_PLAY
    return UiText.of(
        when (this) {
            AccountRuleResource.APPS -> {
                Res.string.manage_app_listing_metadata_and_pricing
            }

            AccountRuleResource.VERSION -> {
                if (isPlay) Res.string.view_release_status_tracks_and_releases else Res.string.manage_app_versions_builds_and_releases
            }

            AccountRuleResource.USERS -> {
                if (isPlay) Res.string.view_the_developer_accounts_users_invite else Res.string.manage_team_members_roles_and_access
            }

            AccountRuleResource.REVIEW -> {
                Res.string.manager_and_reply_users_app_review
            }

            AccountRuleResource.TEST_FLIGHT -> {
                Res.string.manage_beta_groups_testers_and_builds
            }

            AccountRuleResource.ANALYTICS -> {
                Res.string.view_app_analytics_trends_and_metrics
            }

            AccountRuleResource.PROVISIONING -> {
                Res.string.manage_certificates_identifiers_devices
            }
        },
    )
}

internal val AccountPermission.title: UiText
    get() = when (this) {
        AccountPermission.VIEW -> UiText.of(Res.string.view)
        AccountPermission.EDIT -> UiText.of(Res.string.edit)
        AccountPermission.DELETE -> UiText.of(Res.string.delete)
        AccountPermission.ADD -> UiText.of(Res.string.add)
        AccountPermission.UNKNOWN -> UiText.Plain("")
    }

/** In a fixed order, or "None". */
@Composable
internal fun List<AccountPermission>.summary(): String {
    val names = allAccountPermissions.filter { it in this }.map { it.title.asString() }
    return names.joinToString(", ").ifEmpty { stringResource(Res.string.code_new_release_compare_with_none) }
}

/** @param tone of the badge */
internal enum class StatusLevel(val title: StringResource, val tone: StatusTone, val icon: DrawableResource) {
    DISCONNECTED(Res.string.disconnected, StatusTone.ERROR, StackIcons.BoltFilled),
    RECONNECTING(Res.string.reconnecting, StatusTone.INFO, StackIcons.Sync),
    ACTION_NEEDED(Res.string.action_needed, StatusTone.WARNING, StackIcons.WarningFilled),
}

internal val AccountIssue.level: StatusLevel
    get() = when {
        this == AccountIssue.RECONNECTING -> StatusLevel.RECONNECTING
        isDisconnected -> StatusLevel.DISCONNECTED
        else -> StatusLevel.ACTION_NEEDED
    }

internal val AccountIssue.message: UiText
    get() = UiText.of(
        when (this) {
            AccountIssue.SIGN_IN_EXPIRED -> Res.string.android_sign_in_expired
            AccountIssue.RECONNECTING -> Res.string.the_sign_in_of_this_account_expired
            AccountIssue.SHARE_EXPIRED -> Res.string.this_shared_account_expired_re_import
            AccountIssue.MISSING_CREDENTIALS -> Res.string.the_credentials_of_this_account_are
            AccountIssue.PENDING_AGREEMENTS -> Res.string.app_store_connect_has_agreements_waiting
            AccountIssue.SHARE_EXPIRES_SOON -> Res.string.this_shared_account_expires_within_24
        },
    )

/** The state in one word, never by color alone. TalkBack also hears everything that is wrong. */
@Composable
internal fun AccountStatusBadge(issues: List<AccountIssue>, modifier: Modifier = Modifier) {
    val level = issues.firstOrNull()?.level ?: return
    val title = stringResource(level.title)
    val spoken = stringResource(Res.string.account_status, title, issues.map { it.message.asString() }.joinToString(" "))
    StackStatusLabel(title, level.tone, modifier.clearAndSetSemantics { contentDescription = spoken }, level.icon)
}

/** In the format of the device. */
internal fun Instant.asDate(): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(toEpochMilliseconds()))

internal fun Instant.asDateAndTime(): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(toEpochMilliseconds()))
