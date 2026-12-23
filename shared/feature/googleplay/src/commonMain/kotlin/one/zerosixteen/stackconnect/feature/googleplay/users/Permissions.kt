package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.ChoiceError
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDisclosure
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermission
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionState
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_expires
import one.zerosixteen.stackconnect.core.resources.account_permissions_all_apps
import one.zerosixteen.stackconnect.core.resources.admin_grants_every_permission_for_every
import one.zerosixteen.stackconnect.core.resources.android_date_in_past
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.expiry_date
import one.zerosixteen.stackconnect.core.resources.more_permissions
import one.zerosixteen.stackconnect.core.resources.on_this_day_google_play_removes_the
import one.zerosixteen.stackconnect.core.resources.other
import one.zerosixteen.stackconnect.core.resources.permissions_stackconnect_doesnt_know_yet
import one.zerosixteen.stackconnect.core.resources.view_app_information_is_always_included
import org.jetbrains.compose.resources.stringResource
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

/** The switches of the whole account: Admin, the usual ones, and the rest behind a button. */
@Composable
internal fun AccountPermissions(
    values: List<String>,
    onChange: (List<String>) -> Unit,
    isEnabled: Boolean,
    /** The app itself signs in with this one: it stays an admin. */
    isAdminLocked: Boolean = false,
) = Column {
    var showsAll by rememberSaveable { mutableStateOf(false) }
    val permissions = PlayPermissionCatalog.all.filter { it.value(PlayPermissionLevel.ACCOUNT) != null }
    val (common, rare) = permissions.partition { it.id in PlayPermissionCatalog.commonAccountPermissionIds }
    val isAdmin = GOOGLE_PLAY_ADMIN_PERMISSION in values
    StackSectionHeader(stringResource(Res.string.account_permissions_all_apps))
    StackToggleRow(
        PlayPermissionCatalog.adminName.asString(),
        isAdmin,
        { onChange(if (it) values + GOOGLE_PLAY_ADMIN_PERMISSION else values - GOOGLE_PLAY_ADMIN_PERMISSION) },
        enabled = isEnabled && !(isAdminLocked && isAdmin),
        position = RowPosition(0, 1),
    )
    if (isAdmin) StackSectionFooter(stringResource(Res.string.admin_grants_every_permission_for_every))
    Spacer(Modifier.height(Spacing.s))
    val switch: @Composable (PlayPermission, RowPosition) -> Unit = { permission, position ->
        PermissionSwitch(
            permission,
            PlayPermissionLevel.ACCOUNT,
            PlayPermissionCatalog.accountState(permission, values),
            isEnabled,
            position,
        ) {
            onChange(PlayPermissionCatalog.set(permission, it, values, PlayPermissionLevel.ACCOUNT))
        }
    }
    common.forEachIndexed { index, permission -> switch(permission, RowPosition(index, common.size)) }
    StackDisclosure(stringResource(Res.string.more_permissions, rare.size), showsAll, { showsAll = !showsAll })
    if (showsAll) rare.forEachIndexed { index, permission -> switch(permission, RowPosition(index, rare.size)) }
    UnknownPermissions(values, PlayPermissionLevel.ACCOUNT)
}

/** The switches of one app, group by group. What the account gives for all apps is on and stays on. */
@Composable
internal fun AppPermissions(
    values: List<String>,
    accountValues: List<String>,
    onChange: (List<String>) -> Unit,
    isEnabled: Boolean,
) = Column {
    PlayPermissionCatalog.grouped(PlayPermissionLevel.APP).forEach { (group, permissions) ->
        StackSectionHeader(group.title.asString())
        permissions.forEachIndexed { index, permission ->
            PermissionSwitch(
                permission,
                PlayPermissionLevel.APP,
                PlayPermissionCatalog.appState(permission, values, accountValues),
                isEnabled,
                RowPosition(index, permissions.size),
            ) { onChange(PlayPermissionCatalog.set(permission, it, values, PlayPermissionLevel.APP)) }
        }
    }
    StackSectionFooter(stringResource(Res.string.view_app_information_is_always_included))
    UnknownPermissions(values, PlayPermissionLevel.APP)
}

@Composable
private fun PermissionSwitch(
    permission: PlayPermission,
    level: PlayPermissionLevel,
    state: PlayPermissionState,
    isEnabled: Boolean,
    position: RowPosition,
    onChange: (Boolean) -> Unit,
) = StackToggleRow(
    permission.name(level).asString(),
    state != PlayPermissionState.OFF,
    onChange,
    enabled = isEnabled && state != PlayPermissionState.IMPLIED,
    position = position,
)

/** Google added them after this version of the app: they stay as they are. */
@Composable
private fun UnknownPermissions(values: List<String>, level: PlayPermissionLevel) {
    val unknown = PlayPermissionCatalog.unknownValues(values)
    if (unknown.isEmpty()) return
    StackSectionHeader(stringResource(Res.string.other))
    unknown.forEachIndexed { index, value ->
        StackListRow(
            PlayPermissionCatalog.name(value, level).asString(),
            trailing = { StackIcon(StackIcons.Check, contentDescription = null) },
            position = RowPosition(index, unknown.size),
        )
    }
    StackSectionFooter(stringResource(Res.string.permissions_stackconnect_doesnt_know_yet))
}

/** Whether the access ends, and when. */
@Composable
internal fun ExpiryRows(expiration: Instant?, now: Instant, onChange: (Instant?) -> Unit, isEnabled: Boolean) = Column {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    var isPast by rememberSaveable { mutableStateOf(false) }
    val count = if (expiration == null) 1 else 2
    StackToggleRow(
        stringResource(Res.string.access_expires),
        expiration != null,
        {
            isPast = false
            onChange(if (it) firstExpiry(now) else null)
        },
        enabled = isEnabled,
        position = RowPosition(0, count),
    )
    if (expiration != null) {
        StackListRow(
            stringResource(Res.string.expiry_date),
            value = expiration.asDate(),
            onClick = { isPicking = true },
            enabled = isEnabled,
            position = RowPosition(1, count),
        )
        if (isPast) ChoiceError(UiText.of(Res.string.android_date_in_past))
    }
    StackSectionFooter(stringResource(Res.string.on_this_day_google_play_removes_the))
    if (isPicking) {
        TrackedScreen(AnalyticsScreen.GOOGLE_PLAY_ACCESS_EXPIRY) {
            StackDateDialog(
                expiration?.let(::pickerMillis),
                {
                    val day = startOfDay(it)
                    isPast = day <= now
                    if (!isPast) onChange(day)
                    isPicking = false
                },
                { isPicking = false },
            )
        }
    }
}

private const val MONTHS_AHEAD = 3L

internal fun firstExpiry(now: Instant, zone: ZoneId = ZoneId.systemDefault()): Instant = now
    .toJavaInstant()
    .atZone(zone)
    .toLocalDate()
    .plusMonths(MONTHS_AHEAD)
    .atStartOfDay(zone)
    .toInstant()
    .toKotlinInstant()

/** The date picker counts in UTC: the same day here. */
internal fun startOfDay(pickerMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Instant = java.time.Instant
    .ofEpochMilli(pickerMillis)
    .atZone(ZoneOffset.UTC)
    .toLocalDate()
    .atStartOfDay(zone)
    .toInstant()
    .toKotlinInstant()

internal fun pickerMillis(day: Instant, zone: ZoneId = ZoneId.systemDefault()): Long = day
    .toJavaInstant()
    .atZone(zone)
    .toLocalDate()
    .atStartOfDay(ZoneOffset.UTC)
    .toInstant()
    .toEpochMilli()

@StackScreenPreview
@Composable
private fun AccountPermissionsPreview() = PreviewTheme {
    StackFormColumn(PaddingValues()) {
        ExpiryRows(Instant.fromEpochSeconds(1_780_000_000), Instant.fromEpochSeconds(1_770_000_000), {}, isEnabled = true)
        AccountPermissions(listOf("CAN_REPLY_TO_REVIEWS_GLOBAL", "CAN_DO_NEW_THINGS_GLOBAL"), {}, isEnabled = true)
    }
}
