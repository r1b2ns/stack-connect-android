package one.zerosixteen.stackconnect.feature.push.googleplay

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.push.hooks.PlayAlertKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.billing_problems
import one.zerosixteen.stackconnect.core.resources.cancellations
import one.zerosixteen.stackconnect.core.resources.connect_a_google_play_account_to_get_its
import one.zerosixteen.stackconnect.core.resources.finish_in_play_console
import one.zerosixteen.stackconnect.core.resources.get_a_notification_for_google_play
import one.zerosixteen.stackconnect.core.resources.google_play_alerts_are_set_per_account
import one.zerosixteen.stackconnect.core.resources.new_releases_review_results_and_staged
import one.zerosixteen.stackconnect.core.resources.new_subscriptions
import one.zerosixteen.stackconnect.core.resources.no_apps_yet_they_show_here_after_the
import one.zerosixteen.stackconnect.core.resources.notifications
import one.zerosixteen.stackconnect.core.resources.purchases
import one.zerosixteen.stackconnect.core.resources.refunds
import one.zerosixteen.stackconnect.core.resources.release_and_rollout_alerts
import one.zerosixteen.stackconnect.core.resources.revenue_alerts
import one.zerosixteen.stackconnect.core.resources.sends_the_real_time_developer
import one.zerosixteen.stackconnect.core.resources.subscription_renewals
import one.zerosixteen.stackconnect.core.resources.test_notification_received
import one.zerosixteen.stackconnect.feature.push.appstore.revenueKey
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

class PlayPushActions(
    val provider: ProviderActions = ProviderActions(),
    val onReleaseAlerts: (PlayAccountAlerts, Boolean) -> Unit = { _, _ -> },
    val onRevenue: (PlayAccountAlerts, Boolean) -> Unit = { _, _ -> },
    val onKind: (PlayAccountAlerts, PlayAlertKind, Boolean) -> Unit = { _, _, _ -> },
    val onSetup: (PlayAccountAlerts) -> Unit = {},
)

/** @param alerts `null` until read */
@Composable
internal fun PlayPushScreen(
    alerts: PlayAlerts?,
    conditions: PushConditions,
    actions: PlayPushActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = ProviderScaffold(
    alerts?.title ?: ProviderType.GOOGLE_PLAY.style.name,
    conditions,
    actions.provider,
    snackbar,
    modifier,
    NoAccountText(ProviderType.GOOGLE_PLAY, Res.string.connect_a_google_play_account_to_get_its).takeIf { alerts?.hasAccounts == false },
    content = alerts?.let { { content(it, conditions, actions) } },
)

private fun LazyListScope.content(alerts: PlayAlerts, conditions: PushConditions, actions: PlayPushActions) {
    item(key = "intro") { StackSectionFooter(stringResource(Res.string.get_a_notification_for_google_play)) }
    if (alerts.isLimited) {
        item(key = "perAccount") { StackSectionFooter(stringResource(Res.string.google_play_alerts_are_set_per_account)) }
    }
    conditionCards(conditions, actions.provider.conditions)
    if (conditions.switches.isAvailable) {
        item(key = "categories") { StackSectionHeader(stringResource(Res.string.notifications)) }
        switchProblem(conditions.switches)
        val categories = listOf(PushAlertCategory.REVENUE, PushAlertCategory.REVENUE_RENEWALS)
        rowGroup(categoryRows(categories, conditions.switches, actions.provider.conditions.onCategory))
    }
    alerts.accounts.forEach { account ->
        item(key = "account.${account.accountId}") { StackSectionHeader(account.name) }
        account.limit?.let { limit ->
            item(key = "limit.${account.accountId}") { ConditionCard(stringResource(limit), null, {}, StatusTone.INFO) }
        }
        if (account.apps.isEmpty()) {
            item(key = "empty.${account.accountId}") {
                StackPlaceholderRow(stringResource(Res.string.no_apps_yet_they_show_here_after_the))
            }
        }
        rowGroup(accountRows(account, conditions, actions))
    }
}

private fun accountRows(account: PlayAccountAlerts, conditions: PushConditions, actions: PlayPushActions): List<GroupRow> {
    val rows = conditions.rows
    val isOn = account.hook != null
    val canTurnOn = conditions.canTurnOn && account.limit == null && account.apps.isNotEmpty()
    val problem = { key: String ->
        rows.problems[key]?.let { problemRow(key, it, { actions.provider.onRetry(key) }, actions.provider.onShareRequest) }
    }
    val own = listOfNotNull(
        GroupRow(account.releaseKey) { position ->
            StackToggleRow(
                stringResource(Res.string.release_and_rollout_alerts),
                account.hasReleaseAlerts,
                { actions.onReleaseAlerts(account, it) },
                subtitle = stringResource(Res.string.new_releases_review_results_and_staged),
                position = position,
                state = savingIf(account.releaseKey in rows.busy),
            )
        },
        problem(account.releaseKey),
        GroupRow(account.revenueKey) { position ->
            StackToggleRow(
                stringResource(Res.string.revenue_alerts),
                isOn,
                { actions.onRevenue(account, it) },
                subtitle = stringResource(Res.string.sends_the_real_time_developer),
                enabled = isOn || canTurnOn,
                position = position,
                state = savingIf(account.revenueKey in rows.busy),
            )
        },
        problem(account.revenueKey),
    )
    val hook = account.hook ?: return own
    val kinds = PlayAlertKind.entries.flatMap { kind ->
        val key = PlayPushViewModel.kindKey(account, kind)
        listOfNotNull(
            GroupRow(key) { position ->
                StackToggleRow(
                    stringResource(kind.title),
                    kind.isOn(hook),
                    { actions.onKind(account, kind, it) },
                    position = position,
                    state = savingIf(key in rows.busy),
                )
            },
            problem(key),
        )
    }
    return own + GroupRow("${account.accountId}.setup") { SetupRow(hook.testReceived, { actions.onSetup(account) }, it) } + kinds
}

@Composable
private fun SetupRow(isDone: Boolean, onOpen: () -> Unit, position: RowPosition) = StackListRow(
    stringResource(if (isDone) Res.string.test_notification_received else Res.string.finish_in_play_console),
    leading = {
        val tone = if (isDone) StatusTone.SUCCESS else StatusTone.WARNING
        StackIcon(
            if (isDone) StackIcons.CheckCircleFilled else StackIcons.WarningFilled,
            contentDescription = null,
            tint = tone.colors.color,
        )
    },
    onClick = onOpen,
    position = position,
)

private val PlayAlertKind.title: StringResource
    get() = when (this) {
        PlayAlertKind.PURCHASE -> Res.string.purchases
        PlayAlertKind.SUBSCRIPTION -> Res.string.new_subscriptions
        PlayAlertKind.RENEWAL -> Res.string.subscription_renewals
        PlayAlertKind.REFUND -> Res.string.refunds
        PlayAlertKind.CANCELLATION -> Res.string.cancellations
        PlayAlertKind.BILLING_PROBLEM -> Res.string.billing_problems
    }

private val previewAccounts = PlayAlerts(
    accounts = listOf(
        PlayAccountAlerts(
            "a",
            "Northwind Play",
            hasReleaseAlerts = true,
            hook = PushHook("h", PushHookKind.GOOGLE_PLAY_REVENUE, "a", enabledAt = Instant.DISTANT_PAST, projectId = "northwind-play"),
            apps = listOf(PushHookApp("com.northwind.trailhead", "Trailhead")),
            limit = null,
        ),
        PlayAccountAlerts("b", "Blue Harbor", true, null, emptyList(), null),
    ),
)

@Composable
private fun PreviewPlay(
    alerts: PlayAlerts?,
    conditions: PushConditions = PushConditions(canTurnOn = true, switches = AlertSwitchesState(true)),
) =
    PreviewTheme { PlayPushScreen(alerts, conditions, PlayPushActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun PlayPushPreview() = PreviewPlay(previewAccounts)

@StackScreenPreview
@Composable
private fun PlayOneAppPreview() =
    PreviewPlay(previewAccounts.copy(isLimited = true, title = "Trailhead"), PushConditions(PushStatus.NeedsSubscription))

@StackScreenPreview
@Composable
private fun PlayNoAccountPreview() = PreviewPlay(PlayAlerts(hasAccounts = false))
