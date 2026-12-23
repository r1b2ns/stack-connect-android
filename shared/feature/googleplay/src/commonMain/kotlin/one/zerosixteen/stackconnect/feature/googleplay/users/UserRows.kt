package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayUserAccessState
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.hasAllAppsAccess
import one.zerosixteen.stackconnect.core.model.isAdmin
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.model.isServiceAccount
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.admins
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.all_apps
import one.zerosixteen.stackconnect.core.resources.android_play_two
import one.zerosixteen.stackconnect.core.resources.android_play_two_and_more
import one.zerosixteen.stackconnect.core.resources.apps_402a
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.expires_3f79
import one.zerosixteen.stackconnect.core.resources.invited
import one.zerosixteen.stackconnect.core.resources.no_permissions
import one.zerosixteen.stackconnect.core.resources.service_account
import one.zerosixteen.stackconnect.core.resources.service_accounts
import org.jetbrains.compose.resources.StringResource

/** A person or a service account of the developer account, in words. */
@Immutable
internal data class UserRow(
    val user: GooglePlayUserModel,
    /** What they may do, one part after the other. */
    val access: List<UiText>,
    val badge: StatusLabel? = null,
    val canResend: Boolean = false,
    val canRemove: Boolean = false,
    /** A change of this person is on its way. */
    val isBusy: Boolean = false,
) {
    val email: String get() = user.email
}

internal enum class UserFilter(val title: StringResource) {
    ALL(Res.string.all),
    ADMINS(Res.string.admins),
    INVITED(Res.string.invited),
    EXPIRED(Res.string.expired),
    SERVICE_ACCOUNTS(Res.string.service_accounts),
    ;

    fun shows(user: GooglePlayUserModel): Boolean = when (this) {
        ALL -> true
        ADMINS -> user.isAdmin
        INVITED -> user.accessState == GooglePlayUserAccessState.INVITED
        EXPIRED -> user.accessState.isExpired
        SERVICE_ACCOUNTS -> user.isServiceAccount
    }
}

/** People with access, invited, expired, then the service accounts, by name in each. */
internal fun List<GooglePlayUserModel>.inOrder(): List<GooglePlayUserModel> = sortedWith(
    compareBy<GooglePlayUserModel> { user ->
        when {
            user.isServiceAccount -> 3
            user.accessState.isExpired -> 2
            user.accessState == GooglePlayUserAccessState.INVITED -> 1
            else -> 0
        }
    }.thenBy { it.displayName.lowercase() },
)

internal fun GooglePlayUserModel.toRow(access: PlayUsersAccess, busyEmail: String? = null) = UserRow(
    this,
    accessWords(),
    badge = when {
        accessState == GooglePlayUserAccessState.INVITED -> StatusLabel(UiText.of(Res.string.invited), StatusTone.WARNING)
        accessState.isExpired -> StatusLabel(UiText.of(Res.string.expired), StatusTone.ERROR)
        hasAllAppsAccess -> StatusLabel(UiText.of(Res.string.all_apps), StatusTone.INFO)
        grants.isNotEmpty() -> StatusLabel(appCount(grants.size), StatusTone.NEUTRAL)
        else -> null
    },
    canResend = accessState == GooglePlayUserAccessState.INVITATION_EXPIRED && access.canInvite && access.canDelete,
    canRemove = access.canDelete,
    isBusy = busyEmail != null && matches(busyEmail),
)

private fun GooglePlayUserModel.accessWords(): List<UiText> = listOfNotNull(
    UiText.of(Res.string.service_account).takeIf { isServiceAccount },
    permissionWords(developerAccountPermissions, PlayPermissionLevel.ACCOUNT),
    appCount(grants.size).takeIf { grants.isNotEmpty() && !isAdmin },
    expirationTime?.let { UiText.of(Res.string.expires_3f79, it.asDate()) },
).ifEmpty { listOf(UiText.of(Res.string.no_permissions)) }

internal fun appCount(count: Int): UiText = UiText.of(Res.plurals.apps_402a, count)

/** The one permission, or the groups they are in: "Releases, Store presence +1". `null` without any. */
internal fun permissionWords(values: List<String>, level: PlayPermissionLevel): UiText? {
    if (GOOGLE_PLAY_ADMIN_PERMISSION in values) return PlayPermissionCatalog.adminName
    val view = PlayPermissionCatalog.viewAppInformation
    // It comes with every other one and says nothing next to them.
    val told = values.filter { PlayPermissionCatalog.find(it) != view }.ifEmpty { values }
    return when (told.size) {
        0 -> {
            null
        }

        1 -> {
            PlayPermissionCatalog.name(told.single(), level)
        }

        else -> {
            val groups = told
                .mapNotNull { PlayPermissionCatalog.find(it)?.group }
                .distinct()
                .sorted()
                .map { it.title }
            when (groups.size) {
                0 -> PlayPermissionCatalog.name(told.first(), level)
                1 -> groups.single()
                2 -> UiText.of(Res.string.android_play_two, groups[0], groups[1])
                else -> UiText.of(Res.string.android_play_two_and_more, groups[0], groups[1], groups.size - 2)
            }
        }
    }
}
