package one.zerosixteen.stackconnect.feature.push.appstore

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.appstoreui.ago
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreDelivery
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreHook
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_joined
import one.zerosixteen.stackconnect.core.resources.connect_an_app_store_connect_account_to
import one.zerosixteen.stackconnect.core.resources.deleted_in_app_store_connect
import one.zerosixteen.stackconnect.core.resources.delivery_pending
import one.zerosixteen.stackconnect.core.resources.get_a_notification_the_moment_app_store
import one.zerosixteen.stackconnect.core.resources.last_delivery_failed
import one.zerosixteen.stackconnect.core.resources.last_delivery_failed_6616
import one.zerosixteen.stackconnect.core.resources.last_delivery_failed_http
import one.zerosixteen.stackconnect.core.resources.last_delivery_succeeded
import one.zerosixteen.stackconnect.core.resources.live_activities_are_off_for_stackconnect
import one.zerosixteen.stackconnect.core.resources.no_apps_yet_they_show_here_after_the
import one.zerosixteen.stackconnect.core.resources.no_deliveries_in_the_last_week
import one.zerosixteen.stackconnect.core.resources.notifications
import one.zerosixteen.stackconnect.core.resources.receiving_alerts
import one.zerosixteen.stackconnect.core.resources.recreate
import one.zerosixteen.stackconnect.core.resources.revenue_alerts
import one.zerosixteen.stackconnect.core.resources.search_apps
import one.zerosixteen.stackconnect.core.resources.send_test
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.resources.test_sent
import one.zerosixteen.stackconnect.core.resources.this_app_isnt_in_the_accounts_app_list
import one.zerosixteen.stackconnect.core.resources.uses_the_apps_app_store_server
import one.zerosixteen.stackconnect.core.resources.webhook_turned_off_in_app_store_connect
import one.zerosixteen.stackconnect.feature.push.common.AlertSwitchesState
import one.zerosixteen.stackconnect.feature.push.common.ConditionCard
import one.zerosixteen.stackconnect.feature.push.common.GroupRow
import one.zerosixteen.stackconnect.feature.push.common.NoAccountText
import one.zerosixteen.stackconnect.feature.push.common.ProviderActions
import one.zerosixteen.stackconnect.feature.push.common.ProviderScaffold
import one.zerosixteen.stackconnect.feature.push.common.PushConditions
import one.zerosixteen.stackconnect.feature.push.common.PushStatus
import one.zerosixteen.stackconnect.feature.push.common.categoryRows
import one.zerosixteen.stackconnect.feature.push.common.conditionCards
import one.zerosixteen.stackconnect.feature.push.common.problemRow
import one.zerosixteen.stackconnect.feature.push.common.rowGroup
import one.zerosixteen.stackconnect.feature.push.common.savingIf
import one.zerosixteen.stackconnect.feature.push.common.switchProblem
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

class AppStorePushActions(
    val provider: ProviderActions = ProviderActions(),
    val onApp: (AppAlertRow, Boolean) -> Unit = { _, _ -> },
    val onRevenue: (AppAlertRow, Boolean) -> Unit = { _, _ -> },
    val onSendTest: (AppAlertRow) -> Unit = {},
    val onRecreate: (AppAlertRow) -> Unit = {},
)

private val categories = listOf(
    PushAlertCategory.APP_VERSION_STATUS,
    PushAlertCategory.BUILD_PROCESSING,
    PushAlertCategory.TESTFLIGHT_REVIEW,
    PushAlertCategory.TESTFLIGHT_FEEDBACK,
    PushAlertCategory.REVENUE,
    PushAlertCategory.REVENUE_RENEWALS,
)

/** @param alerts `null` until read */
@Composable
internal fun AppStorePushScreen(
    alerts: AppStoreAlerts?,
    conditions: PushConditions,
    actions: AppStorePushActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = ProviderScaffold(
    alerts?.title ?: ProviderType.APPLE.style.name,
    conditions,
    actions.provider,
    snackbar,
    modifier,
    NoAccountText(ProviderType.APPLE, Res.string.connect_an_app_store_connect_account_to).takeIf { alerts?.hasAccounts == false },
    content = alerts?.let { { content(it, conditions, actions) } },
)

private fun LazyListScope.content(alerts: AppStoreAlerts, conditions: PushConditions, actions: AppStorePushActions) {
    if (!alerts.isOneApp && alerts.rows.isNotEmpty()) item(key = "search") { AppSearch(alerts.rows, conditions, actions) }
    item(key = "intro") { StackSectionFooter(stringResource(Res.string.get_a_notification_the_moment_app_store)) }
    conditionCards(conditions, actions.provider.conditions, Res.string.live_activities_are_off_for_stackconnect)
    if (conditions.switches.isAvailable) {
        item(key = "categories") { StackSectionHeader(stringResource(Res.string.notifications)) }
        switchProblem(conditions.switches)
        rowGroup(categoryRows(categories, conditions.switches, actions.provider.conditions.onCategory))
    }
    if (alerts.receiving.isNotEmpty()) {
        item(key = "receiving") { StackSectionHeader(stringResource(Res.string.receiving_alerts)) }
        rowGroup(alerts.receiving.flatMap { appRows(it, conditions, actions, isWhole = true) })
    }
    alerts.sections.forEach { section ->
        item(key = "account.${section.accountId}") { StackSectionHeader(section.name) }
        section.limit?.let { limit ->
            item(key = "limit.${section.accountId}") { ConditionCard(stringResource(limit), null, {}, StatusTone.INFO) }
        }
        if (section.isEmpty) {
            item(key = "empty.${section.accountId}") {
                StackPlaceholderRow(stringResource(Res.string.no_apps_yet_they_show_here_after_the))
            }
        }
        rowGroup(section.rows.flatMap { appRows(it, conditions, actions, isWhole = alerts.isOneApp) })
    }
    if (alerts.isOneApp && alerts.rows.isEmpty()) {
        item(key = "missing") { StackPlaceholderRow(stringResource(Res.string.this_app_isnt_in_the_accounts_app_list)) }
    }
}

/** @param isWhole also what is about the sales; the list of what is off is short without it */
private fun appRows(row: AppAlertRow, conditions: PushConditions, actions: AppStorePushActions, isWhole: Boolean): List<GroupRow> {
    val rows = conditions.rows
    val canTurnOn = row.canTurnOn && conditions.canTurnOn
    val problem = { key: String ->
        rows.problems[key]?.let { problemRow(key, it, { actions.provider.onRetry(key) }, actions.provider.onShareRequest) }
    }
    return listOfNotNull(
        GroupRow(row.key) { position ->
            StackToggleRow(
                row.name,
                row.isOn,
                { actions.onApp(row, it) },
                subtitle = listOfNotNull(row.bundleId, row.accountName).joinToString("\n").ifEmpty { null },
                leading = { StackAppIcon(row.iconUrl) },
                enabled = row.isOn || canTurnOn,
                position = position,
                state = savingIf(row.key in rows.busy),
            )
        },
        problem(row.key),
        if (row.isOn) GroupRow(row.testKey) { DeliveryRow(row, row.testKey in rows.busy, actions, it) } else null,
        problem(row.testKey),
        if (isWhole) {
            GroupRow(row.revenueKey) { position ->
                StackToggleRow(
                    stringResource(Res.string.revenue_alerts),
                    row.revenueHook != null,
                    { actions.onRevenue(row, it) },
                    subtitle = stringResource(Res.string.uses_the_apps_app_store_server),
                    enabled = row.revenueHook != null || canTurnOn,
                    position = position,
                    state = savingIf(row.revenueKey in rows.busy),
                )
            }
        } else {
            null
        },
        problem(row.revenueKey),
    )
}

/** The last thing App Store Connect sent, and a way to try it. */
@Composable
private fun DeliveryRow(row: AppAlertRow, isBusy: Boolean, actions: AppStorePushActions, position: RowPosition) {
    val isRemoved = row.delivery == DeliveryState.Removed
    val line = row.deliveryLine()
    StackRow(position = position, supporting = {
        FlowRow {
            if (isRemoved) {
                StackButton(
                    stringResource(Res.string.recreate),
                    { actions.onRecreate(row) },
                    emphasis = ButtonEmphasis.TONAL,
                    isBusy = isBusy,
                )
            } else if (row.hook?.isWebhookOff == false) {
                StackButton(
                    stringResource(Res.string.send_test),
                    { actions.onSendTest(row) },
                    emphasis = ButtonEmphasis.TONAL,
                    isBusy = isBusy,
                )
            }
        }
    }) {
        if (line == null) Text(stringResource(Res.string.status)) else StackStatusLine(line.text, line.tone, icon = line.icon)
    }
}

private class DeliveryLine(val text: String, val tone: StatusTone, val icon: DrawableResource)

/** `null` while nothing is known. */
@Composable
private fun AppAlertRow.deliveryLine(): DeliveryLine? = when {
    delivery == DeliveryState.Removed -> {
        DeliveryLine(stringResource(Res.string.deleted_in_app_store_connect), StatusTone.WARNING, StackIcons.WarningFilled)
    }

    hook?.isWebhookOff == true -> {
        DeliveryLine(stringResource(Res.string.webhook_turned_off_in_app_store_connect), StatusTone.WARNING, StackIcons.PauseCircle)
    }

    delivery == DeliveryState.TestSent -> {
        DeliveryLine(stringResource(Res.string.test_sent), StatusTone.INFO, StackIcons.SendFilled)
    }

    delivery is DeliveryState.Last -> {
        delivery.delivery?.line()
            ?: DeliveryLine(stringResource(Res.string.no_deliveries_in_the_last_week), StatusTone.NEUTRAL, StackIcons.Inbox)
    }

    else -> {
        null
    }
}

@Composable
private fun AppStoreDelivery.line(): DeliveryLine {
    val status = httpStatus
    val reason = reason
    val text = when (state) {
        AppStoreDelivery.State.SUCCEEDED -> stringResource(Res.string.last_delivery_succeeded)

        AppStoreDelivery.State.PENDING -> stringResource(Res.string.delivery_pending)

        AppStoreDelivery.State.FAILED -> when {
            status != null -> stringResource(Res.string.last_delivery_failed_http, status)
            reason != null -> stringResource(Res.string.last_delivery_failed_6616, reason)
            else -> stringResource(Res.string.last_delivery_failed)
        }
    }
    val dated = date?.let { stringResource(Res.string.android_push_joined, text, it.ago(Clock.System.now())) } ?: text
    return when (state) {
        AppStoreDelivery.State.SUCCEEDED -> DeliveryLine(dated, StatusTone.SUCCESS, StackIcons.CheckCircleFilled)
        AppStoreDelivery.State.PENDING -> DeliveryLine(dated, StatusTone.NEUTRAL, StackIcons.Schedule)
        AppStoreDelivery.State.FAILED -> DeliveryLine(dated, StatusTone.WARNING, StackIcons.WarningFilled)
    }
}

@Composable
private fun AppSearch(rows: List<AppAlertRow>, conditions: PushConditions, actions: AppStorePushActions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_apps), Modifier.padding(bottom = Spacing.s)) {
        val text = query.text.trim().toString()
        val found = StackSearch.filter(rows, text) { listOf(it.name, it.bundleId) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn { rowGroup(found.flatMap { appRows(it, conditions, actions, isWhole = it.isReceiving) }) }
        }
    }
}

private val previewApps = AppStoreAlerts(
    receiving = listOf(
        AppAlertRow(
            "a",
            "1",
            "Trailhead",
            "com.northwind.trailhead",
            iconUrl = null,
            accountName = "Northwind Labs",
            hook = AppStoreHook(
                PushHook("h", PushHookKind.APP_STORE, "a", listOf(PushHookApp("1", "Trailhead")), enabledAt = Instant.DISTANT_PAST),
                webhook = null,
            ),
            revenueHook = null,
            canTurnOn = true,
            delivery = DeliveryState.Last(AppStoreDelivery(null, AppStoreDelivery.State.FAILED, httpStatus = 404)),
        ),
    ),
    sections = listOf(
        AppAccountSection(
            "a",
            "Northwind Labs",
            limit = null,
            rows = listOf("Mosaic Notes" to "2", "Tidepool" to "3").map { (name, id) ->
                AppAlertRow("a", id, name, "com.northwind.$id", null, null, null, null, canTurnOn = true)
            },
            isEmpty = false,
        ),
    ),
)

private val previewConditions = PushConditions(canTurnOn = true, switches = AlertSwitchesState(isAvailable = true))

@Composable
private fun PreviewAppStore(alerts: AppStoreAlerts?, conditions: PushConditions = previewConditions) =
    PreviewTheme { AppStorePushScreen(alerts, conditions, AppStorePushActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun AppStorePushPreview() = PreviewAppStore(previewApps)

@StackScreenPreview
@Composable
private fun AppStoreNoSubscriptionPreview() = PreviewAppStore(
    previewApps.copy(receiving = emptyList()),
    PushConditions(PushStatus.NeedsSubscription, areNotificationsAllowed = false),
)

@StackScreenPreview
@Composable
private fun AppStoreNoAccountPreview() = PreviewAppStore(AppStoreAlerts(hasAccounts = false))

@StackScreenPreview
@Composable
private fun AppStoreLoadingPreview() = PreviewAppStore(null)
