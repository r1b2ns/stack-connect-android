package one.zerosixteen.stackconnect.feature.push.code

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all_runs
import one.zerosixteen.stackconnect.core.resources.android_push_kinds
import one.zerosixteen.stackconnect.core.resources.ci
import one.zerosixteen.stackconnect.core.resources.code_write_read_only_title
import one.zerosixteen.stackconnect.core.resources.community
import one.zerosixteen.stackconnect.core.resources.connect_a_github_account_to_follow_its
import one.zerosixteen.stackconnect.core.resources.connect_a_gitlab_account_to_follow_its
import one.zerosixteen.stackconnect.core.resources.connect_an_azure_devops_account_to
import one.zerosixteen.stackconnect.core.resources.deployments
import one.zerosixteen.stackconnect.core.resources.get_a_notification_when_something
import one.zerosixteen.stackconnect.core.resources.live_activities_are_off_for_stackconnect_0cbf
import one.zerosixteen.stackconnect.core.resources.my_runs
import one.zerosixteen.stackconnect.core.resources.no_repositories_in_this_account_yet
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.notifications
import one.zerosixteen.stackconnect.core.resources.of_on
import one.zerosixteen.stackconnect.core.resources.pull_requests
import one.zerosixteen.stackconnect.core.resources.receiving_alerts
import one.zerosixteen.stackconnect.core.resources.releases_security
import one.zerosixteen.stackconnect.core.resources.runs
import one.zerosixteen.stackconnect.core.resources.search_repositories
import one.zerosixteen.stackconnect.core.resources.stackconnects_push_service_didnt_answer
import one.zerosixteen.stackconnect.core.resources.this_repository_isnt_in_the_accounts
import one.zerosixteen.stackconnect.core.resources.to_send_alerts_and_follow_ci_runs_live
import one.zerosixteen.stackconnect.core.resources.update_token
import one.zerosixteen.stackconnect.core.resources.you_cant_delete_service_hook
import one.zerosixteen.stackconnect.feature.push.common.AlertSwitchesState
import one.zerosixteen.stackconnect.feature.push.common.ConditionActions
import one.zerosixteen.stackconnect.feature.push.common.GroupRow
import one.zerosixteen.stackconnect.feature.push.common.NoAccountText
import one.zerosixteen.stackconnect.feature.push.common.NotificationsOffCard
import one.zerosixteen.stackconnect.feature.push.common.ProviderActions
import one.zerosixteen.stackconnect.feature.push.common.ProviderScaffold
import one.zerosixteen.stackconnect.feature.push.common.PushConditions
import one.zerosixteen.stackconnect.feature.push.common.RowProblem
import one.zerosixteen.stackconnect.feature.push.common.RowsState
import one.zerosixteen.stackconnect.feature.push.common.categoryRows
import one.zerosixteen.stackconnect.feature.push.common.conditionCards
import one.zerosixteen.stackconnect.feature.push.common.hostProviders
import one.zerosixteen.stackconnect.feature.push.common.problemRow
import one.zerosixteen.stackconnect.feature.push.common.rowGroup
import one.zerosixteen.stackconnect.feature.push.common.savingIf
import one.zerosixteen.stackconnect.feature.push.common.switchProblem
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

class CodePushActions(
    val provider: ProviderActions = ProviderActions(),
    val onRepository: (CodeAlertRow, Boolean) -> Unit = { _, _ -> },
    val onScope: (CodeAlertRow, CIPushScope) -> Unit = { _, _ -> },
    /** The kinds of alerts have a screen of their own where there is no room beside the repositories. */
    val onKinds: () -> Unit = {},
)

/** @param alerts `null` until read */
@Composable
internal fun CodePushScreen(
    host: CodeHostKind,
    alerts: CodeAlerts?,
    conditions: PushConditions,
    actions: CodePushActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val isWide = maxWidth >= SIDE_BY_SIDE
    ProviderScaffold(
        alerts?.title ?: host.displayName,
        conditions,
        actions.provider,
        snackbar,
        noAccount = NoAccountText(host.provider, host.noAccountText).takeIf { alerts?.hasAccounts == false },
        side = if (isWide && conditions.switches.isAvailable) ({ kinds(host, conditions, actions.provider.conditions) }) else null,
        content = alerts?.let { { content(host, it, conditions, actions, isWide) } },
    )
}

private fun LazyListScope.content(
    host: CodeHostKind,
    alerts: CodeAlerts,
    conditions: PushConditions,
    actions: CodePushActions,
    isWide: Boolean,
) {
    if (!alerts.isOneRepository && alerts.rows.isNotEmpty()) {
        item(key = "search") { RepositorySearch(alerts.rows, conditions, actions) }
    }
    item(key = "intro") { StackSectionFooter(stringResource(Res.string.get_a_notification_when_something)) }
    conditionCards(conditions, actions.provider.conditions, Res.string.live_activities_are_off_for_stackconnect_0cbf)
    if (conditions.switches.isAvailable && !isWide) {
        item(key = "kinds") { KindsRow(host, conditions, actions.onKinds) }
    }
    if (alerts.receiving.isNotEmpty()) {
        item(key = "receiving") { StackSectionHeader(stringResource(Res.string.receiving_alerts)) }
        rowGroup(alerts.receiving.flatMap { repositoryRows(it, conditions, actions) })
    }
    alerts.sections.forEach { section ->
        item(key = "account.${section.accountId}") { StackSectionHeader(section.name) }
        if (section.isEmpty) {
            item(key = "empty.${section.accountId}") {
                StackPlaceholderRow(stringResource(Res.string.no_repositories_in_this_account_yet))
            }
        }
        rowGroup(section.rows.flatMap { repositoryRows(it, conditions, actions) })
    }
    if (alerts.isOneRepository && alerts.rows.isEmpty()) {
        item(key = "missing") { StackPlaceholderRow(stringResource(Res.string.this_repository_isnt_in_the_accounts)) }
    }
}

@Composable
private fun KindsRow(host: CodeHostKind, conditions: PushConditions, onOpen: () -> Unit) {
    val kinds = CodeAlertGroup.all(host)
    StackListRow(
        stringResource(Res.string.notifications),
        subtitle = stringResource(Res.string.android_push_kinds),
        value = stringResource(Res.string.of_on, kinds.count(conditions.switches::isOn), kinds.size),
        leading = { StackIconTile(StackIcons.NotificationsFilled, TileColors.red) },
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
}

private fun repositoryRows(row: CodeAlertRow, conditions: PushConditions, actions: CodePushActions): List<GroupRow> {
    val isBusy = row.key in conditions.rows.busy
    return listOfNotNull(
        GroupRow(row.key) { position ->
            StackToggleRow(
                row.repository.name,
                row.isOn,
                { actions.onRepository(row, it) },
                subtitle = listOfNotNull(row.repository.fullPath, row.accountName).joinToString("\n"),
                enabled = row.isOn || conditions.canTurnOn,
                position = position,
                state = savingIf(isBusy),
            )
        },
        conditions.rows.problems[row.key]?.let { problem ->
            problemRow(row.key, problem, { actions.provider.onRetry(row.key) }, actions.provider.onShareRequest)
        },
        if (row.isOn) GroupRow("${row.key}.scope") { ScopeRow(row, !isBusy && conditions.canTurnOn, actions.onScope, it) } else null,
        if (row.subscription?.missingDeletePermission == true) {
            GroupRow("${row.key}.permission") { position ->
                StackRow(position = position, leading = { StackIcon(StackIcons.Info, contentDescription = null) }) {
                    Text(stringResource(Res.string.you_cant_delete_service_hook), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun ScopeRow(row: CodeAlertRow, isEnabled: Boolean, onScope: (CodeAlertRow, CIPushScope) -> Unit, position: RowPosition) =
    StackRow(position = position, overline = { Text(stringResource(Res.string.runs)) }) {
        val mine = stringResource(Res.string.my_runs)
        val all = stringResource(Res.string.all_runs)
        StackSegmentedChoice(
            listOf(CIPushScope.MINE, CIPushScope.ALL),
            row.scope,
            { if (it == CIPushScope.MINE) mine else all },
            { onScope(row, it) },
            enabled = isEnabled,
        )
    }

/** The switches of a host, in groups. */
internal fun LazyListScope.kinds(host: CodeHostKind, conditions: PushConditions, actions: ConditionActions) {
    switchProblem(conditions.switches)
    CodeAlertGroup.entries.forEach { group ->
        val categories = group.of(host)
        if (categories.isEmpty()) return@forEach
        item(key = "group.${group.name}") { StackSectionHeader(stringResource(group.title)) }
        rowGroup(categoryRows(categories, conditions.switches, actions.onCategory))
    }
}

/** The kinds of alerts of a host, where they do not fit beside its repositories. */
@Composable
internal fun CodeKindsScreen(
    host: CodeHostKind,
    conditions: PushConditions,
    actions: ProviderActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(stringResource(Res.string.notifications), subtitle = host.displayName, onBack = actions.onBack, scrollBehavior = it)
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        if (!conditions.areNotificationsAllowed) {
            item(key = "notifications") { NotificationsOffCard(actions.conditions.onOpenNotificationSettings) }
        }
        kinds(host, conditions, actions.conditions)
    }
}

private val CodeAlertGroup.title: StringResource
    get() = when (this) {
        CodeAlertGroup.PULL_REQUESTS -> Res.string.pull_requests
        CodeAlertGroup.CI -> Res.string.ci
        CodeAlertGroup.DEPLOYMENTS -> Res.string.deployments
        CodeAlertGroup.RELEASES_SECURITY -> Res.string.releases_security
        CodeAlertGroup.COMMUNITY -> Res.string.community
    }

private val CodeHostKind.provider: ProviderType get() = hostProviders.find { it.codeHost == this } ?: ProviderType.GITHUB

private val CodeHostKind.noAccountText: StringResource
    get() = when (this) {
        CodeHostKind.GITLAB -> Res.string.connect_a_gitlab_account_to_follow_its
        CodeHostKind.AZURE_DEV_OPS -> Res.string.connect_an_azure_devops_account_to
        else -> Res.string.connect_a_github_account_to_follow_its
    }

@Composable
private fun RepositorySearch(rows: List<CodeAlertRow>, conditions: PushConditions, actions: CodePushActions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_repositories), Modifier.padding(bottom = Spacing.s)) {
        val text = query.text.trim().toString()
        val found = StackSearch.filter(rows, text) { listOf(it.repository.fullPath, it.repository.name) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn { rowGroup(found.flatMap { repositoryRows(it, conditions, actions) }) }
        }
    }
}

/** What an Azure DevOps token needs for alerts. */
@Composable
internal fun TokenSheet(onUpdate: () -> Unit, onDismiss: () -> Unit) =
    StackBottomSheet(onDismiss, title = stringResource(Res.string.code_write_read_only_title), opensFully = true) {
        TokenSheetContent(onUpdate, onDismiss)
    }

@Composable
private fun TokenSheetContent(onUpdate: () -> Unit, onDismiss: () -> Unit) = Column {
    Text(
        stringResource(Res.string.to_send_alerts_and_follow_ci_runs_live),
        Modifier.padding(horizontal = Spacing.l),
        style = MaterialTheme.typography.bodyLarge,
    )
    StackFlowActions(
        stringResource(Res.string.update_token),
        onUpdate,
        secondaryText = stringResource(Res.string.not_now),
        onSecondary = onDismiss,
    )
}

/** Two columns of a readable width. */
private val SIDE_BY_SIDE = 840.dp

private fun previewRow(name: String, isOn: Boolean = false, lacksDelete: Boolean = false): CodeAlertRow {
    val repository = CodeRepository(CodeHostKind.GITHUB, name, "northwind/$name", name, visibility = CodeRepositoryVisibility.PRIVATE)
    val subscription = CIPushSubscription(
        "a",
        CodeHostKind.GITHUB,
        "github:northwind/$name",
        "northwind/$name",
        CIPushScope.MINE,
        "h",
        "",
        Instant.DISTANT_PAST,
        missingDeletePermission = lacksDelete,
    )
    return CodeAlertRow("a", repository, null, subscription.takeIf { isOn }, CIPushScope.MINE)
}

private val previewRepositories = CodeAlerts(
    receiving = listOf(previewRow("trailhead", isOn = true), previewRow("trailhead-api", isOn = true, lacksDelete = true)),
    sections = listOf(CodeAccountSection("a", "Northwind Labs", listOf(previewRow("mosaic"), previewRow("tidepool")), isEmpty = false)),
)

private val previewConditions = PushConditions(
    canTurnOn = true,
    switches = AlertSwitchesState(isAvailable = true),
    rows = RowsState(
        busy = setOf(previewRow("mosaic").key),
        problems = mapOf(
            previewRow("tidepool").key to RowProblem(UiText.of(Res.string.stackconnects_push_service_didnt_answer), canRetry = true),
        ),
    ),
)

@StackScreenPreview
@Composable
private fun CodePushPreview() = PreviewTheme {
    CodePushScreen(CodeHostKind.GITHUB, previewRepositories, previewConditions, CodePushActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun CodePushNoAccountPreview() = PreviewTheme {
    val none = CodeAlerts(hasAccounts = false)
    CodePushScreen(CodeHostKind.AZURE_DEV_OPS, none, PushConditions(), CodePushActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun CodeKindsPreview() =
    PreviewTheme { CodeKindsScreen(CodeHostKind.GITHUB, previewConditions, ProviderActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun TokenSheetPreview() = PreviewTheme { Surface { TokenSheetContent({}, {}) } }
