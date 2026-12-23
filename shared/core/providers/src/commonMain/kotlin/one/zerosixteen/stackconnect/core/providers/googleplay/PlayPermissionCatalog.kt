package one.zerosixteen.stackconnect.core.providers.googleplay

import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.admin
import one.zerosixteen.stackconnect.core.resources.admin_all_permissions
import one.zerosixteen.stackconnect.core.resources.app_access_8699
import one.zerosixteen.stackconnect.core.resources.create_and_edit_draft_apps
import one.zerosixteen.stackconnect.core.resources.create_and_publish_private_apps
import one.zerosixteen.stackconnect.core.resources.custom
import one.zerosixteen.stackconnect.core.resources.edit_connected_apps
import one.zerosixteen.stackconnect.core.resources.edit_draft_app
import one.zerosixteen.stackconnect.core.resources.edit_play_games_projects
import one.zerosixteen.stackconnect.core.resources.finance
import one.zerosixteen.stackconnect.core.resources.manage_deep_links
import one.zerosixteen.stackconnect.core.resources.manage_orders_and_subscriptions
import one.zerosixteen.stackconnect.core.resources.manage_policy_declarations
import one.zerosixteen.stackconnect.core.resources.manage_store_presence
import one.zerosixteen.stackconnect.core.resources.manage_testing_tracks_and_testers
import one.zerosixteen.stackconnect.core.resources.manage_users_for_this_app
import one.zerosixteen.stackconnect.core.resources.monetization
import one.zerosixteen.stackconnect.core.resources.publish_play_games_projects
import one.zerosixteen.stackconnect.core.resources.release_manager
import one.zerosixteen.stackconnect.core.resources.release_to_production
import one.zerosixteen.stackconnect.core.resources.release_to_testing_tracks
import one.zerosixteen.stackconnect.core.resources.releases_1a6f
import one.zerosixteen.stackconnect.core.resources.reply_to_reviews
import one.zerosixteen.stackconnect.core.resources.store_presence
import one.zerosixteen.stackconnect.core.resources.support
import one.zerosixteen.stackconnect.core.resources.users_feedback
import one.zerosixteen.stackconnect.core.resources.view_app_information
import one.zerosixteen.stackconnect.core.resources.view_app_quality_vitals
import one.zerosixteen.stackconnect.core.resources.view_connected_apps
import one.zerosixteen.stackconnect.core.resources.view_financial_data

enum class PlayPermissionGroup {
    APP_ACCESS,
    RELEASES,
    STORE_PRESENCE,
    USERS_AND_FEEDBACK,
    MONETIZATION,
    ;

    val title: UiText
        get() = when (this) {
            APP_ACCESS -> UiText.of(Res.string.app_access_8699)
            RELEASES -> UiText.of(Res.string.releases_1a6f)
            STORE_PRESENCE -> UiText.of(Res.string.store_presence)
            USERS_AND_FEEDBACK -> UiText.of(Res.string.users_feedback)
            MONETIZATION -> UiText.of(Res.string.monetization)
        }
}

/** Google names a permission differently for the whole account and for one app. */
enum class PlayPermissionLevel { ACCOUNT, APP }

/** One switch of the permission editor. Google's value is `null` at a level that does not have it. */
data class PlayPermission(
    val id: String,
    val group: PlayPermissionGroup,
    val accountValue: String?,
    val appValue: String?,
    val accountName: UiText,
    val appName: UiText = accountName,
    /** Older values with the same meaning. */
    val legacyValues: Set<String> = emptySet(),
) {
    fun value(level: PlayPermissionLevel): String? = if (level == PlayPermissionLevel.ACCOUNT) accountValue else appValue

    fun name(level: PlayPermissionLevel): UiText = if (level == PlayPermissionLevel.ACCOUNT) accountName else appName
}

/** Whether a permission is given, or comes with another one and cannot be turned off by itself. */
enum class PlayPermissionState { OFF, ON, IMPLIED }

/** The permissions of Play Console and how they contain each other. */
@Suppress("TooManyFunctions")
object PlayPermissionCatalog {
    const val APP_ADMIN = "CAN_MANAGE_PERMISSIONS"

    val adminName: UiText get() = UiText.of(Res.string.admin_all_permissions)

    val viewAppInformation = PlayPermission(
        id = "viewAppInformation",
        group = PlayPermissionGroup.APP_ACCESS,
        accountValue = "CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL",
        appValue = "CAN_VIEW_NON_FINANCIAL_DATA",
        accountName = UiText.of(Res.string.view_app_information),
        legacyValues = setOf("CAN_SEE_ALL_APPS", "CAN_ACCESS_APP"),
    )

    /** Admin of one app. */
    val manageUsers = PlayPermission(
        id = "manageUsers",
        group = PlayPermissionGroup.USERS_AND_FEEDBACK,
        accountValue = null,
        appValue = APP_ADMIN,
        accountName = UiText.of(Res.string.manage_users_for_this_app),
    )

    val all: List<PlayPermission> = listOf(
        viewAppInformation,
        both("viewFinancialData", PlayPermissionGroup.APP_ACCESS, "CAN_VIEW_FINANCIAL_DATA", UiText.of(Res.string.view_financial_data)),
        both("viewAppQuality", PlayPermissionGroup.APP_ACCESS, "CAN_VIEW_APP_QUALITY", UiText.of(Res.string.view_app_quality_vitals)),
        accountOnly(
            "viewConnectedApps",
            PlayPermissionGroup.APP_ACCESS,
            "CAN_VIEW_CONNECTED_APPS",
            UiText.of(Res.string.view_connected_apps),
        ),
        accountOnly(
            "editConnectedApps",
            PlayPermissionGroup.APP_ACCESS,
            "CAN_EDIT_CONNECTED_APPS",
            UiText.of(Res.string.edit_connected_apps),
        ),
        both("releaseToProduction", PlayPermissionGroup.RELEASES, "CAN_MANAGE_PUBLIC_APKS", UiText.of(Res.string.release_to_production)),
        both("releaseToTesting", PlayPermissionGroup.RELEASES, "CAN_MANAGE_TRACK_APKS", UiText.of(Res.string.release_to_testing_tracks)),
        both(
            "manageTesters",
            PlayPermissionGroup.RELEASES,
            "CAN_MANAGE_TRACK_USERS",
            UiText.of(Res.string.manage_testing_tracks_and_testers),
        ),
        both("draftApps", PlayPermissionGroup.RELEASES, "CAN_MANAGE_DRAFT_APPS", UiText.of(Res.string.create_and_edit_draft_apps))
            .copy(appName = UiText.of(Res.string.edit_draft_app)),
        accountOnly(
            "privateApps",
            PlayPermissionGroup.RELEASES,
            "CAN_CREATE_MANAGED_PLAY_APPS",
            UiText.of(Res.string.create_and_publish_private_apps),
        ),
        accountOnly("editGames", PlayPermissionGroup.RELEASES, "CAN_EDIT_GAMES", UiText.of(Res.string.edit_play_games_projects)),
        accountOnly("publishGames", PlayPermissionGroup.RELEASES, "CAN_PUBLISH_GAMES", UiText.of(Res.string.publish_play_games_projects)),
        both("storePresence", PlayPermissionGroup.STORE_PRESENCE, "CAN_MANAGE_PUBLIC_LISTING", UiText.of(Res.string.manage_store_presence)),
        both(
            "policyDeclarations",
            PlayPermissionGroup.STORE_PRESENCE,
            "CAN_MANAGE_APP_CONTENT",
            UiText.of(Res.string.manage_policy_declarations),
        ),
        both("deepLinks", PlayPermissionGroup.STORE_PRESENCE, "CAN_MANAGE_DEEPLINKS", UiText.of(Res.string.manage_deep_links)),
        both("replyToReviews", PlayPermissionGroup.USERS_AND_FEEDBACK, "CAN_REPLY_TO_REVIEWS", UiText.of(Res.string.reply_to_reviews)),
        manageUsers,
        both("orders", PlayPermissionGroup.MONETIZATION, "CAN_MANAGE_ORDERS", UiText.of(Res.string.manage_orders_and_subscriptions)),
    )

    /** Shown first in the invitation, the rest behind "more". */
    val commonAccountPermissionIds: Set<String> =
        setOf("viewAppInformation", "viewFinancialData", "viewAppQuality", "replyToReviews", "orders", "draftApps")

    fun grouped(level: PlayPermissionLevel): Map<PlayPermissionGroup, List<PlayPermission>> =
        all.filter { it.value(level) != null }.groupBy { it.group }.toSortedMap()

    fun find(value: String): PlayPermission? =
        all.firstOrNull { it.accountValue == value || it.appValue == value || value in it.legacyValues }

    fun contains(permission: PlayPermission, values: List<String>, level: PlayPermissionLevel): Boolean {
        val value = permission.value(level) ?: return false
        return value in values || permission.legacyValues.any { it in values }
    }

    /** Permissions Google added later. They are shown and kept as they are. */
    fun unknownValues(values: List<String>): List<String> = values.filter { it != GOOGLE_PLAY_ADMIN_PERMISSION && find(it) == null }

    fun name(value: String, level: PlayPermissionLevel): UiText =
        if (value == GOOGLE_PLAY_ADMIN_PERMISSION) adminName else find(value)?.name(level) ?: UiText.Plain(readable(value))

    /** `CAN_DO_SOMETHING_GLOBAL` → "Do something". */
    internal fun readable(value: String): String = value
        .lowercase()
        .split('_')
        .filter(String::isNotEmpty)
        .let { if (it.firstOrNull() == "can") it.drop(1) else it }
        .let { if (it.lastOrNull() == "global") it.dropLast(1) else it }
        .joinToString(" ")
        .replaceFirstChar(Char::uppercase)

    fun set(permission: PlayPermission, isOn: Boolean, values: List<String>, level: PlayPermissionLevel): List<String> {
        val value = permission.value(level) ?: return values
        return values.filter { it != value && it !in permission.legacyValues } + listOfNotNull(value.takeIf { isOn })
    }

    /** Google adds "view app information" to anything else, so it is sent and compared with it. */
    fun normalized(values: List<String>, level: PlayPermissionLevel): List<String> {
        val unique = values.distinct()
        val view = viewAppInformation.value(level)
        return if (unique.isEmpty() || view == null || contains(viewAppInformation, unique, level)) unique else listOf(view) + unique
    }

    fun accountState(permission: PlayPermission, values: List<String>): PlayPermissionState = when {
        GOOGLE_PLAY_ADMIN_PERMISSION in values -> PlayPermissionState.IMPLIED
        permission == viewAppInformation && hasMoreThanView(values, PlayPermissionLevel.ACCOUNT) -> PlayPermissionState.IMPLIED
        contains(permission, values, PlayPermissionLevel.ACCOUNT) -> PlayPermissionState.ON
        else -> PlayPermissionState.OFF
    }

    /** A permission of the account also counts for each app. */
    fun appState(permission: PlayPermission, appValues: List<String>, accountValues: List<String>): PlayPermissionState {
        val comesWithAdmin = GOOGLE_PLAY_ADMIN_PERMISSION in accountValues || (permission != manageUsers && APP_ADMIN in appValues)
        val comesWithOthers = permission == viewAppInformation &&
            (hasMoreThanView(appValues, PlayPermissionLevel.APP) || hasMoreThanView(accountValues, PlayPermissionLevel.ACCOUNT))
        return when {
            comesWithAdmin || comesWithOthers -> PlayPermissionState.IMPLIED
            contains(permission, accountValues, PlayPermissionLevel.ACCOUNT) -> PlayPermissionState.IMPLIED
            contains(permission, appValues, PlayPermissionLevel.APP) -> PlayPermissionState.ON
            else -> PlayPermissionState.OFF
        }
    }

    private fun hasMoreThanView(values: List<String>, level: PlayPermissionLevel): Boolean =
        values.any { it != viewAppInformation.value(level) && it !in viewAppInformation.legacyValues }

    private fun both(id: String, group: PlayPermissionGroup, value: String, name: UiText) =
        PlayPermission(id, group, accountValue = value + GLOBAL, appValue = value, accountName = name)

    private fun accountOnly(id: String, group: PlayPermissionGroup, value: String, name: UiText) =
        PlayPermission(id, group, accountValue = value + GLOBAL, appValue = null, accountName = name)

    private const val GLOBAL = "_GLOBAL"
}

/** Ready-made sets for an invitation. */
enum class PlayPermissionPreset(val accountPermissions: List<String>?) {
    ADMIN(listOf(GOOGLE_PLAY_ADMIN_PERMISSION)),
    RELEASE_MANAGER(
        listOf(
            "CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL",
            "CAN_VIEW_APP_QUALITY_GLOBAL",
            "CAN_MANAGE_PUBLIC_APKS_GLOBAL",
            "CAN_MANAGE_TRACK_APKS_GLOBAL",
            "CAN_MANAGE_TRACK_USERS_GLOBAL",
        ),
    ),
    SUPPORT(listOf("CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL", "CAN_REPLY_TO_REVIEWS_GLOBAL")),
    FINANCE(listOf("CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL", "CAN_VIEW_FINANCIAL_DATA_GLOBAL", "CAN_MANAGE_ORDERS_GLOBAL")),

    /** The switches as set by hand. */
    CUSTOM(null),
    ;

    val title: UiText
        get() = when (this) {
            ADMIN -> UiText.of(Res.string.admin)
            RELEASE_MANAGER -> UiText.of(Res.string.release_manager)
            SUPPORT -> UiText.of(Res.string.support)
            FINANCE -> UiText.of(Res.string.finance)
            CUSTOM -> UiText.of(Res.string.custom)
        }

    companion object {
        fun matching(values: List<String>): PlayPermissionPreset {
            val set = comparable(values)
            return entries.firstOrNull { preset -> preset.accountPermissions?.let(::comparable) == set } ?: CUSTOM
        }

        private fun comparable(values: List<String>) = PlayPermissionCatalog.normalized(values, PlayPermissionLevel.ACCOUNT).toSet()
    }
}
