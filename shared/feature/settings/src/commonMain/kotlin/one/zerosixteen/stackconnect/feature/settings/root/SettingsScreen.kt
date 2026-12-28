package one.zerosixteen.stackconnect.feature.settings.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNewBadge
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.about
import one.zerosixteen.stackconnect.core.resources.accounts
import one.zerosixteen.stackconnect.core.resources.accounts_8a7c
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.after_15_minutes
import one.zerosixteen.stackconnect.core.resources.after_1_hour
import one.zerosixteen.stackconnect.core.resources.after_1_minute
import one.zerosixteen.stackconnect.core.resources.after_5_minutes
import one.zerosixteen.stackconnect.core.resources.android_appearance
import one.zerosixteen.stackconnect.core.resources.android_dynamic_color
import one.zerosixteen.stackconnect.core.resources.android_dynamic_color_note
import one.zerosixteen.stackconnect.core.resources.android_open_inspector
import one.zerosixteen.stackconnect.core.resources.android_open_inspector_note
import one.zerosixteen.stackconnect.core.resources.android_open_source_licenses
import one.zerosixteen.stackconnect.core.resources.android_require_screen_lock
import one.zerosixteen.stackconnect.core.resources.android_set_screen_lock_message
import one.zerosixteen.stackconnect.core.resources.android_set_screen_lock_title
import one.zerosixteen.stackconnect.core.resources.app
import one.zerosixteen.stackconnect.core.resources.app_permissions
import one.zerosixteen.stackconnect.core.resources.audit
import one.zerosixteen.stackconnect.core.resources.authenticator_codes_are_deleted_too_make
import one.zerosixteen.stackconnect.core.resources.authenticator_settings
import one.zerosixteen.stackconnect.core.resources.backup_export_title
import one.zerosixteen.stackconnect.core.resources.backup_import_title
import one.zerosixteen.stackconnect.core.resources.check_list_pre_review
import one.zerosixteen.stackconnect.core.resources.data_cec3
import one.zerosixteen.stackconnect.core.resources.delete_all
import one.zerosixteen.stackconnect.core.resources.delete_all_accounts
import one.zerosixteen.stackconnect.core.resources.developer_tools
import one.zerosixteen.stackconnect.core.resources.enabled
import one.zerosixteen.stackconnect.core.resources.features
import one.zerosixteen.stackconnect.core.resources.follow_your_ci_runs_live_on_the_lock
import one.zerosixteen.stackconnect.core.resources.github
import one.zerosixteen.stackconnect.core.resources.hidden_codes_and_grouping
import one.zerosixteen.stackconnect.core.resources.immediately
import one.zerosixteen.stackconnect.core.resources.language
import one.zerosixteen.stackconnect.core.resources.license
import one.zerosixteen.stackconnect.core.resources.lock_after
import one.zerosixteen.stackconnect.core.resources.lock_stackconnect_when_you_leave_it
import one.zerosixteen.stackconnect.core.resources.need_attention
import one.zerosixteen.stackconnect.core.resources.no_accounts
import one.zerosixteen.stackconnect.core.resources.notifications
import one.zerosixteen.stackconnect.core.resources.only_screens_visited_and_buttons_tapped
import one.zerosixteen.stackconnect.core.resources.only_screens_visited_and_buttons_tapped_3d06
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.removes_every_account_its_credentials
import one.zerosixteen.stackconnect.core.resources.security_privacy
import one.zerosixteen.stackconnect.core.resources.see_everything_the_app_sends_and
import one.zerosixteen.stackconnect.core.resources.sends_anonymous_usage_data_to_help
import one.zerosixteen.stackconnect.core.resources.settings
import one.zerosixteen.stackconnect.core.resources.settings_backup_export_subtitle
import one.zerosixteen.stackconnect.core.resources.settings_backup_footer
import one.zerosixteen.stackconnect.core.resources.settings_backup_header
import one.zerosixteen.stackconnect.core.resources.settings_backup_import_subtitle
import one.zerosixteen.stackconnect.core.resources.settings_backup_last_backup
import one.zerosixteen.stackconnect.core.resources.share_usage_analytics
import one.zerosixteen.stackconnect.core.resources.shows_a_checklist_before_submitting_for
import one.zerosixteen.stackconnect.core.resources.stackconnect_v
import one.zerosixteen.stackconnect.core.resources.support_the_project
import one.zerosixteen.stackconnect.core.resources.system
import one.zerosixteen.stackconnect.core.resources.this_deletes_every_account_its_saved
import one.zerosixteen.stackconnect.core.security.AppLockInterval
import one.zerosixteen.stackconnect.core.security.AppLockStatus
import one.zerosixteen.stackconnect.feature.settings.common.asDateAndTime
import one.zerosixteen.stackconnect.feature.settings.platform.SystemPages
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Where a row leads. [button] is counted, `null` for the one that is not. */
internal enum class SettingsPlace(val button: AnalyticsButton?) {
    ACCOUNTS(AnalyticsButton.ACCOUNTS),
    PUSH(AnalyticsButton.PUSH_SETTINGS),
    AUTHENTICATOR(null),
    AUDIT(AnalyticsButton.NETWORK_AUDIT),
    EXPORT_BACKUP(AnalyticsButton.EXPORT_BACKUP),
    IMPORT_BACKUP(AnalyticsButton.IMPORT_BACKUP),
    TIP_JAR(AnalyticsButton.SUPPORT_PROJECT),
    GITHUB(AnalyticsButton.GITHUB),
    LICENSE(AnalyticsButton.LICENSE),
    OPEN_SOURCE(null),
}

internal class SettingsActions(
    val onOpen: (SettingsPlace) -> Unit = {},
    val onAsksBeforeReview: (Boolean) -> Unit = {},
    val onLock: (Boolean) -> Unit = {},
    val onLockInterval: (AppLockInterval) -> Unit = {},
    val onOpenScreenLock: () -> Unit = {},
    val onShareAnalytics: () -> Unit = {},
    /** Turning it off explains itself first. */
    val onStopAnalytics: () -> Unit = {},
    val onDynamicColor: (Boolean) -> Unit = {},
    val onSystemPage: () -> Unit = {},
    val onAskDeleteAll: () -> Unit = {},
    val onDeleteAll: () -> Unit = {},
    val onCloseDialog: () -> Unit = {},
    val onOpenInspector: () -> Unit = {},
)

/** @param canUseDynamicColor whether the device has colors of its own to offer */
@Composable
internal fun SettingsScreen(
    state: SettingsState,
    app: AppInfo,
    system: SystemPages,
    canUseDynamicColor: Boolean,
    actions: SettingsActions,
) {
    val scroll = rememberScrollState()
    OnTabReselected { scroll.animateScrollTo(0) }
    StackScaffold(
        topBar = { StackLargeTopAppBar(stringResource(Res.string.settings), it) },
        kind = ScreenKind.TOP_LEVEL,
    ) { padding ->
        StackFormColumn(padding, scroll = scroll) {
            AccountsRow(state.accounts) { actions.onOpen(SettingsPlace.ACCOUNTS) }
            Features(state, app.hasPaidExtras, actions)
            Privacy(state, actions)
            if (state.hasBackup) Backup(state.lastBackup, actions)
            if (canUseDynamicColor) Appearance(state, actions)
            SystemSection(system, actions)
            About(state.hasTipJar && app.hasPaidExtras, actions)
            Data(actions.onAskDeleteAll)
            state.inspectorName?.let { DeveloperTools(it, actions.onOpenInspector) }
            Text(
                stringResource(Res.string.stackconnect_v, app.versionName, app.versionCode.toString()),
                Modifier.fillMaxWidth().padding(vertical = Spacing.l),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    SettingsDialogs(state.dialog, actions)
}

@Composable
private fun SettingsDialogs(dialog: SettingsDialog?, actions: SettingsActions) = when (dialog) {
    null -> {
        Unit
    }

    SettingsDialog.SetScreenLock -> {
        StackConfirmDialog(
            stringResource(Res.string.android_set_screen_lock_title),
            stringResource(Res.string.android_set_screen_lock_message),
            stringResource(Res.string.open_settings),
            actions.onOpenScreenLock,
            actions.onCloseDialog,
        )
    }

    is SettingsDialog.DeleteAll -> {
        val codes = if (dialog.codeCount > 0) {
            "\n\n" +
                pluralStringResource(Res.plurals.authenticator_codes_are_deleted_too_make, dialog.codeCount, dialog.codeCount)
        } else {
            ""
        }
        StackConfirmDialog(
            stringResource(Res.string.delete_all_accounts),
            stringResource(Res.string.this_deletes_every_account_its_saved) + codes,
            stringResource(Res.string.delete_all),
            actions.onDeleteAll,
            actions.onCloseDialog,
            isDestructive = true,
        )
    }
}

@Composable
private fun AccountsRow(summary: AccountsSummary?, onOpen: () -> Unit) = StackRow(
    action = RowAction.Click(onClick = onOpen),
    position = RowPosition(0, 1),
    leading = { StackIconTile(StackIcons.Group, TileColors.blue) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            // The height of the row does not change when the accounts were read.
            Text(
                when {
                    summary == null -> ""
                    summary.count == 0 -> stringResource(Res.string.no_accounts)
                    else -> pluralStringResource(Res.plurals.accounts, summary.count, summary.count)
                },
            )
            if (summary != null && summary.attentionCount > 0) {
                StackStatusLine(
                    pluralStringResource(Res.plurals.need_attention, summary.attentionCount, summary.attentionCount),
                    StatusTone.WARNING,
                    icon = StackIcons.WarningFilled,
                )
            }
            if (summary != null && summary.providers.isNotEmpty()) Providers(summary.providers)
        }
    },
) { Text(stringResource(Res.string.accounts_8a7c)) }

@Composable
private fun Providers(providers: List<Pair<ProviderType, Int>>) {
    val label = providers.joinToString { (provider, count) -> "${provider.style.name}: $count" }
    FlowRow(
        Modifier.padding(top = Spacing.xs).clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        providers.forEach { (provider, count) ->
            StackCountLabel(count, provider.style.name) { StackProviderTile(provider, size = Sizes.iconSmall) }
        }
    }
}

@Composable
private fun Features(state: SettingsState, hasPush: Boolean, actions: SettingsActions) = Section(Res.string.features) {
    val count = if (hasPush) 3 else 2
    StackToggleRow(
        stringResource(Res.string.check_list_pre_review),
        state.asksBeforeReview,
        actions.onAsksBeforeReview,
        subtitle = stringResource(Res.string.shows_a_checklist_before_submitting_for),
        leading = { StackIconTile(StackIcons.DoneAll, TileColors.blue) },
        position = RowPosition(0, count),
    )
    if (hasPush) {
        PlaceRow(
            Res.string.push,
            StackIcons.NotificationsFilled,
            TileColors.red,
            RowPosition(1, count),
            subtitle = Res.string.follow_your_ci_runs_live_on_the_lock,
        ) { actions.onOpen(SettingsPlace.PUSH) }
    }
    PlaceRow(
        Res.string.authenticator_settings,
        StackIcons.ShieldLockFilled,
        TileColors.indigo,
        RowPosition(count - 1, count),
        subtitle = Res.string.hidden_codes_and_grouping,
    ) { actions.onOpen(SettingsPlace.AUTHENTICATOR) }
}

@Composable
private fun Privacy(state: SettingsState, actions: SettingsActions) = Section(Res.string.security_privacy) {
    var picksInterval by rememberSaveable { mutableStateOf(false) }
    val isLockOn = state.lock.isEnabled
    val count = 2 + (if (isLockOn) 1 else 0) + (if (state.hasAudit) 1 else 0)
    StackToggleRow(
        stringResource(Res.string.android_require_screen_lock),
        isLockOn,
        actions.onLock,
        subtitle = stringResource(Res.string.lock_stackconnect_when_you_leave_it),
        leading = { StackIconTile(StackIcons.Fingerprint, TileColors.green) },
        enabled = state.lock.isLoaded,
        position = RowPosition(0, count),
    )
    if (isLockOn) {
        StackListRow(
            stringResource(Res.string.lock_after),
            subtitle = stringResource(state.lock.interval.title),
            leading = { StackIconTile(StackIcons.ScheduleFilled, TileColors.green) },
            onClick = { picksInterval = true },
            position = RowPosition(1, count),
        )
    }
    StackToggleRow(
        stringResource(Res.string.share_usage_analytics),
        state.sharesAnalytics,
        { if (it) actions.onShareAnalytics() else actions.onStopAnalytics() },
        subtitle = stringResource(Res.string.sends_anonymous_usage_data_to_help),
        leading = { StackIconTile(StackIcons.BarChartFilled, TileColors.orange) },
        position = RowPosition(if (isLockOn) 2 else 1, count),
    )
    if (state.hasAudit) {
        PlaceRow(
            Res.string.audit,
            StackIcons.ListAlt,
            TileColors.green,
            RowPosition(count - 1, count),
            subtitle = Res.string.see_everything_the_app_sends_and,
            trailing = { StackNewBadge() },
        ) { actions.onOpen(SettingsPlace.AUDIT) }
    }
    StackSectionFooter(
        stringResource(
            if (state.hasAudit) {
                Res.string.only_screens_visited_and_buttons_tapped_3d06
            } else {
                Res.string.only_screens_visited_and_buttons_tapped
            },
        ),
    )
    if (picksInterval) {
        IntervalSheet(
            state.lock.interval,
            onPick = {
                picksInterval = false
                actions.onLockInterval(it)
            },
            onDismiss = { picksInterval = false },
        )
    }
}

@Composable
private fun IntervalSheet(selected: AppLockInterval, onPick: (AppLockInterval) -> Unit, onDismiss: () -> Unit) =
    StackBottomSheet(onDismiss, title = stringResource(Res.string.lock_after)) {
        Column(Modifier.selectableGroup()) {
            AppLockInterval.entries.forEach { StackRadioRow(stringResource(it.title), it == selected, { onPick(it) }) }
        }
    }

private val AppLockInterval.title: StringResource
    get() = when (this) {
        AppLockInterval.IMMEDIATELY -> Res.string.immediately
        AppLockInterval.ONE_MINUTE -> Res.string.after_1_minute
        AppLockInterval.FIVE_MINUTES -> Res.string.after_5_minutes
        AppLockInterval.FIFTEEN_MINUTES -> Res.string.after_15_minutes
        AppLockInterval.ONE_HOUR -> Res.string.after_1_hour
    }

@Composable
private fun Backup(lastBackup: Instant?, actions: SettingsActions) = Section(Res.string.settings_backup_header) {
    PlaceRow(
        Res.string.backup_export_title,
        StackIcons.UploadFile,
        TileColors.blue,
        RowPosition(0, 2),
        subtitle = Res.string.settings_backup_export_subtitle,
    ) { actions.onOpen(SettingsPlace.EXPORT_BACKUP) }
    PlaceRow(
        Res.string.backup_import_title,
        StackIcons.Download,
        TileColors.green,
        RowPosition(1, 2),
        subtitle = Res.string.settings_backup_import_subtitle,
    ) { actions.onOpen(SettingsPlace.IMPORT_BACKUP) }
    val last = lastBackup?.let { "\n" + stringResource(Res.string.settings_backup_last_backup, it.asDateAndTime()) }
    StackSectionFooter(stringResource(Res.string.settings_backup_footer) + last.orEmpty())
}

@Composable
private fun Appearance(state: SettingsState, actions: SettingsActions) = Section(Res.string.android_appearance) {
    StackToggleRow(
        stringResource(Res.string.android_dynamic_color),
        state.usesDynamicColor,
        actions.onDynamicColor,
        subtitle = stringResource(Res.string.android_dynamic_color_note),
        leading = { StackIconTile(StackIcons.PaletteFilled, TileColors.purple) },
        position = RowPosition(0, 1),
    )
}

@Composable
private fun SystemSection(system: SystemPages, actions: SettingsActions) {
    val rows = listOfNotNull(
        system.openLanguage?.let { Triple(Res.string.language, StackIcons.Language, it) },
        system.openNotifications?.let { Triple(Res.string.notifications, StackIcons.NotificationsFilled, it) },
        system.openPermissions?.let { Triple(Res.string.app_permissions, StackIcons.SettingsFilled, it) },
    )
    if (rows.isEmpty()) return
    Section(Res.string.system) {
        rows.forEachIndexed { index, (title, icon, open) ->
            PlaceRow(title, icon, TileColors.gray, RowPosition(index, rows.size), isExternal = true) {
                actions.onSystemPage()
                open()
            }
        }
    }
}

@Composable
private fun About(hasTipJar: Boolean, actions: SettingsActions) = Section(Res.string.about) {
    val first = if (hasTipJar) 1 else 0
    val count = first + 3
    if (hasTipJar) {
        PlaceRow(Res.string.support_the_project, StackIcons.FavoriteFilled, TileColors.pink, RowPosition(0, count)) {
            actions.onOpen(SettingsPlace.TIP_JAR)
        }
    }
    PlaceRow(Res.string.github, StackIcons.Code, TileColors.purple, RowPosition(first, count), isExternal = true) {
        actions.onOpen(SettingsPlace.GITHUB)
    }
    PlaceRow(Res.string.license, StackIcons.DescriptionFilled, TileColors.gray, RowPosition(first + 1, count)) {
        actions.onOpen(SettingsPlace.LICENSE)
    }
    PlaceRow(Res.string.android_open_source_licenses, StackIcons.MenuBookFilled, TileColors.gray, RowPosition(first + 2, count)) {
        actions.onOpen(SettingsPlace.OPEN_SOURCE)
    }
}

@Composable
private fun Data(onDeleteAll: () -> Unit) = Section(Res.string.data_cec3) {
    StackRow(
        action = RowAction.Click(onClick = onDeleteAll),
        position = RowPosition(0, 1),
        leading = { StackIconTile(StackIcons.Delete, TileColors.red) },
    ) { Text(stringResource(Res.string.delete_all_accounts), color = MaterialTheme.colorScheme.error) }
    StackSectionFooter(stringResource(Res.string.removes_every_account_its_credentials))
}

/** Debug builds only. */
@Composable
private fun DeveloperTools(inspectorName: String, onOpen: () -> Unit) = Section(Res.string.developer_tools) {
    StackListRow(
        stringResource(Res.string.android_open_inspector, inspectorName),
        subtitle = stringResource(Res.string.android_open_inspector_note),
        leading = { StackIconTile(StackIcons.BugReportFilled, TileColors.orange) },
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
}

@Composable
private fun Section(title: StringResource, content: @Composable () -> Unit) = Column {
    StackSectionHeader(stringResource(title))
    content()
}

@Composable
private fun PlaceRow(
    title: StringResource,
    icon: DrawableResource,
    color: Color,
    position: RowPosition,
    subtitle: StringResource? = null,
    isExternal: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) = StackListRow(
    stringResource(title),
    subtitle = subtitle?.let { stringResource(it) },
    leading = { StackIconTile(icon, color) },
    trailing = if (isExternal) {
        { StackIcon(StackIcons.OpenInNew, contentDescription = null, size = Sizes.iconSmall) }
    } else {
        trailing
    },
    onClick = onClick,
    position = position,
)

internal val previewSettings = SettingsState(
    accounts = AccountsSummary(6, 1, ProviderType.entries.filter { it != ProviderType.UNKNOWN }.map { it to 1 }),
    lock = AppLockStatus(isLoaded = true, isEnabled = true, isLocked = false),
    hasAudit = true,
    hasBackup = true,
    hasTipJar = true,
    lastBackup = Instant.fromEpochSeconds(1_780_000_000),
)

internal val previewApp = AppInfo("example.app", "1.0.0", 1, isDebug = false, osVersion = "17")

@StackScreenPreview
@Composable
private fun SettingsPreview() = PreviewTheme {
    SettingsScreen(previewSettings, previewApp, SystemPages({}, {}, {}), canUseDynamicColor = true, SettingsActions())
}
