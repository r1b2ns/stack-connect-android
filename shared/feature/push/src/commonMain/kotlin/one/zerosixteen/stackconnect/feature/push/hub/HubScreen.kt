package one.zerosixteen.stackconnect.feature.push.hub

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.apps_on
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.background_checks
import one.zerosixteen.stackconnect.core.resources.checks_your_other_sources_more_often
import one.zerosixteen.stackconnect.core.resources.code_hosts
import one.zerosixteen.stackconnect.core.resources.follow_github_and_gitlab_ci_runs_and_app
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.not_connected
import one.zerosixteen.stackconnect.core.resources.off
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.push_isnt_configured_in_this_build_of
import one.zerosixteen.stackconnect.core.resources.repositories_on
import one.zerosixteen.stackconnect.core.resources.stores
import one.zerosixteen.stackconnect.core.resources.wakes_stackconnect_now_and_then_to_check
import one.zerosixteen.stackconnect.feature.push.common.AlertSwitchesState
import one.zerosixteen.stackconnect.feature.push.common.ConditionCard
import one.zerosixteen.stackconnect.feature.push.common.NotificationsOffCard
import one.zerosixteen.stackconnect.feature.push.common.hostProviders
import one.zerosixteen.stackconnect.feature.push.common.storeProviders
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

class HubActions(
    val onBack: () -> Unit = {},
    val onProvider: (ProviderType) -> Unit = {},
    val onManage: () -> Unit = {},
    val onRestore: () -> Unit = {},
    /** `null` where nothing is for sale. */
    val onSeePlans: (() -> Unit)? = null,
    val onChangePlan: (() -> Unit)? = null,
    val onOpenNotificationSettings: () -> Unit = {},
    val onBackgroundChecks: (Boolean) -> Unit = {},
)

/** @param selected the provider open in the pane beside the list */
@Composable
internal fun HubScreen(
    state: HubState,
    actions: HubActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selected: ProviderType? = null,
) = StackScaffold(
    topBar = { StackLargeTopAppBar(stringResource(Res.string.push), it, onBack = actions.onBack) },
    modifier = modifier,
    kind = ScreenKind.TOP_LEVEL,
    snackbar = snackbar,
) { padding -> HubContent(state, actions, padding, selected) }

/** Also the last page of what sells the subscription, which has its own title. */
@Composable
internal fun HubContent(
    state: HubState,
    actions: HubActions,
    padding: PaddingValues,
    selected: ProviderType? = null,
    header: (@Composable () -> Unit)? = null,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    header?.let { item(key = "header") { it() } }
    state.subscription?.let {
        subscriptionSection(it, SubscriptionActions(actions.onManage, actions.onRestore, actions.onSeePlans, actions.onChangePlan))
    }
    if (!state.areNotificationsAllowed) item(key = "notifications") { NotificationsOffCard(actions.onOpenNotificationSettings) }
    item(key = "intro") { StackSectionFooter(stringResource(Res.string.follow_github_and_gitlab_ci_runs_and_app)) }
    if (!state.isConfigured) {
        item(key = "notConfigured") {
            ConditionCard(stringResource(Res.string.push_isnt_configured_in_this_build_of), button = null, onButton = {})
        }
    }
    providers("stores", Res.string.stores, storeProviders, state, actions, selected)
    providers("hosts", Res.string.code_hosts, hostProviders, state, actions, selected)
    if (state.isConfigured && state.switches.isAvailable) backgroundChecks(state, actions)
}

private fun LazyListScope.providers(
    key: String,
    title: StringResource,
    providers: List<ProviderType>,
    state: HubState,
    actions: HubActions,
    selected: ProviderType?,
) {
    item(key = key) { StackSectionHeader(stringResource(title)) }
    stackGroup(providers, key = ProviderType::raw) { provider, position ->
        StackListRow(
            provider.style.name,
            value = state.providers[provider]?.text(provider),
            leading = { StackProviderTile(provider) },
            onClick = { actions.onProvider(provider) },
            isSelected = selected?.let { it == provider },
            position = position,
        )
    }
}

@Composable
private fun ProviderAlerts.text(provider: ProviderType): String = when (this) {
    ProviderAlerts.NotConnected -> stringResource(Res.string.not_connected)

    is ProviderAlerts.On -> if (count == 0) {
        stringResource(Res.string.off)
    } else {
        pluralStringResource(if (provider.codeHost == null) Res.plurals.apps_on else Res.plurals.repositories_on, count, count)
    }
}

private fun LazyListScope.backgroundChecks(state: HubState, actions: HubActions) {
    item(key = "background") {
        StackToggleRow(
            stringResource(Res.string.background_checks),
            state.isBackgroundOn,
            actions.onBackgroundChecks,
            Modifier.padding(top = Spacing.l),
            subtitle = stringResource(Res.string.checks_your_other_sources_more_often),
            position = RowPosition(0, 1),
            state = when {
                PushAlertCategory.BACKGROUND_SYNC in state.switches.saving -> SaveState.Saving(stringResource(Res.string.loading))
                state.switches.problem != null -> SaveState.Failed(state.switches.problem.asString())
                else -> SaveState.Idle
            },
        )
        StackSectionFooter(stringResource(Res.string.wakes_stackconnect_now_and_then_to_check))
    }
}

internal val previewProviders = mapOf(
    ProviderType.APPLE to ProviderAlerts.On(2),
    ProviderType.GOOGLE_PLAY to ProviderAlerts.On(4),
    ProviderType.GITHUB to ProviderAlerts.On(3),
    ProviderType.GITLAB to ProviderAlerts.On(0),
    ProviderType.AZURE_DEV_OPS to ProviderAlerts.NotConnected,
)

@Composable
private fun PreviewHub(state: HubState) = PreviewTheme { HubScreen(state, HubActions(), rememberStackSnackbarState()) }

private val previewDate = Instant.parse("2027-01-14T10:00:00Z")

@StackScreenPreview
@Composable
private fun HubPreview() = PreviewHub(
    HubState(
        SubscriptionState(PushEntitlement.Active(PushPlan.YEARLY, PushEntitlement.End.Renews(previewDate))),
        previewProviders,
        switches = AlertSwitchesState(isAvailable = true),
    ),
)

@StackScreenPreview
@Composable
private fun PaymentIssuePreview() = PreviewHub(
    HubState(
        SubscriptionState(PushEntitlement.Active(PushPlan.MONTHLY, PushEntitlement.End.Grace(previewDate))),
        previewProviders,
        areNotificationsAllowed = false,
    ),
)

@StackScreenPreview
@Composable
private fun NoSubscriptionPreview() = PreviewHub(HubState(SubscriptionState(PushEntitlement.None), previewProviders))

@StackScreenPreview
@Composable
private fun NotConfiguredPreview() =
    PreviewHub(HubState(SubscriptionState(PushEntitlement.NotConfigured), previewProviders, isConfigured = false))
