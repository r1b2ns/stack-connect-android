package one.zerosixteen.stackconnect.feature.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.files.rememberLinkOpener
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.AccountPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AppPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PushPlanRoute
import one.zerosixteen.stackconnect.core.navigation.PushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryPushSettingsRoute
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.push.common.LapseQuestion
import one.zerosixteen.stackconnect.feature.push.common.PushAccess
import one.zerosixteen.stackconnect.feature.push.common.PushGate
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.flow.FlowSource
import one.zerosixteen.stackconnect.feature.push.flow.PaywallSlot
import one.zerosixteen.stackconnect.feature.push.flow.PushFlow
import one.zerosixteen.stackconnect.feature.push.hub.HubActions
import one.zerosixteen.stackconnect.feature.push.hub.HubScreen
import one.zerosixteen.stackconnect.feature.push.hub.HubState
import one.zerosixteen.stackconnect.feature.push.hub.HubViewModel
import one.zerosixteen.stackconnect.feature.push.project.ProjectPushScreen
import one.zerosixteen.stackconnect.feature.push.project.ProjectPushViewModel
import one.zerosixteen.stackconnect.feature.push.removal.RemovalScreen
import one.zerosixteen.stackconnect.feature.push.removal.RemovalViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The screens of push. All of them are behind the subscription, but for the way back from it. */
internal class PushEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<PushSettingsRoute> { entry -> PushSettings(entry.toRoute<PushSettingsRoute>().managesSubscription, navigator) }
        composable<PushSubscriptionRoute> { PushSubscription(navigator) }
        composable<AccountPushSettingsRoute> { entry ->
            AccountPush(entry.toRoute<AccountPushSettingsRoute>().accountId, itemId = null, navigator)
        }
        composable<AppPushSettingsRoute> { entry ->
            entry.toRoute<AppPushSettingsRoute>().let { AccountPush(it.accountId, it.appId, navigator) }
        }
        composable<RepositoryPushSettingsRoute> { entry ->
            entry.toRoute<RepositoryPushSettingsRoute>().let { AccountPush(it.accountId, it.repositoryId, navigator) }
        }
        composable<ProviderPushRoute> { entry -> GatedProvider(entry.toRoute<ProviderPushRoute>().target, navigator) }
        composable<CodeKindsRoute> { entry -> CodeKinds(PushTarget(entry.toRoute<CodeKindsRoute>().provider), navigator) }
        composable<ProjectPushRoute> { entry -> ProjectPush(entry.toRoute<ProjectPushRoute>().projectId, navigator) }
        composable<WebhookRemovalRoute> { Removal(navigator::back) }
    }
}

/** @param managesSubscription a link asked for the subscriptions of Google Play: they open once, and without the pages that sell */
@Composable
internal fun PushSettings(managesSubscription: Boolean, navigator: Navigator) {
    if (managesSubscription) {
        val access = koinInject<PushAccess>()
        var isOpened by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (!isOpened) access.openManagement()
            isOpened = true
        }
        HubPanes(navigator, onSeePlans = { navigator.open(PushSubscriptionRoute) })
    } else {
        PushGate(navigator::back) { onSeePlans -> HubPanes(navigator, onSeePlans) }
    }
}

/** The pages that sell the subscription, or the settings for who has one. */
@Composable
internal fun PushSubscription(navigator: Navigator) {
    val gate = koinViewModel<SubscriptionLinkViewModel>()
    when (gate.hasSubscription.collectAsStateWithLifecycle().value) {
        null -> StackLoading()
        true -> HubPanes(navigator, onSeePlans = { navigator.open(PushSubscriptionRoute) })
        false -> PushFlow(FlowSource.PUSH_SETTINGS) { navigator.back() }
    }
}

internal class SubscriptionLinkViewModel(access: PushAccess) : ViewModel() {
    private val current = MutableStateFlow<Boolean?>(null)

    /** As it was when the link opened: buying on these pages must not close them. */
    val hasSubscription: StateFlow<Boolean?> = current

    init {
        viewModelScope.launch { current.value = access.hasSubscription() }
    }
}

@Composable
private fun HubPanes(navigator: Navigator, onSeePlans: () -> Unit) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Hub(navigator, onSeePlans, selected?.let(ProviderType::fromRaw)) { onOpen(it.raw) } },
            detail = { provider, onBack ->
                key(provider) { ScreenScope { ProviderPush(PushTarget(provider), navigator, onBack, onSeePlans) } }
            },
        )
    } else {
        Hub(navigator, onSeePlans, selected = null) { navigator.open(ProviderPushRoute(it.raw)) }
    }
    LapseQuestion { navigator.open(WebhookRemovalRoute) }
}

@Composable
private fun Hub(navigator: Navigator, onSeePlans: () -> Unit, selected: ProviderType?, onProvider: (ProviderType) -> Unit) {
    val hub = hubPane(isInFlow = false, onProvider, navigator::back, onSeePlans, onChangePlan = { navigator.open(PushPlanRoute) })
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(hub.viewModel, snackbar) { HubScreen(hub.state, hub.actions, snackbar, selected = selected) }
}

internal class HubPane(val viewModel: HubViewModel, val state: HubState, val actions: HubActions)

/** Also asks for the permission when nobody did. */
@Composable
internal fun hubPane(
    isInFlow: Boolean,
    onProvider: (ProviderType) -> Unit,
    onBack: () -> Unit = {},
    onSeePlans: () -> Unit = {},
    onChangePlan: () -> Unit = {},
): HubPane {
    val isForSale = koinInject<PaywallSlot>().page != null
    val viewModel = koinViewModel<HubViewModel>(key = "hub.$isInFlow") { parametersOf(isInFlow) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    AskOnce(viewModel.screen)
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    return HubPane(
        viewModel,
        state,
        HubActions(
            onBack = onBack,
            onProvider = {
                viewModel.onProvider(it)
                onProvider(it)
            },
            onManage = viewModel::onManage,
            onRestore = viewModel::onRestore,
            onSeePlans = onSeePlans.takeIf { isForSale },
            onChangePlan = onChangePlan.takeIf { isForSale },
            onOpenNotificationSettings = viewModel::onOpenNotificationSettings,
            onBackgroundChecks = viewModel::onBackgroundChecks,
        ),
    )
}

/** An account, one of its apps or one of its repositories. */
@Composable
internal fun AccountPush(accountId: String, itemId: String?, navigator: Navigator) {
    val accounts = koinInject<AccountRepository>()
    val lookup by produceState<Lookup?>(null, accountId) { value = Lookup(accounts.find(accountId)?.providerType) }
    val found = lookup
    when {
        found == null -> StackLoading()
        found.provider == null -> LaunchedEffect(Unit) { navigator.back() }
        else -> GatedProvider(PushTarget(found.provider.raw, accountId, itemId), navigator)
    }
}

private class Lookup(val provider: ProviderType?)

@Composable
internal fun GatedProvider(target: PushTarget, navigator: Navigator) = PushGate(navigator::back) { onSeePlans ->
    ProviderPush(target, navigator, navigator::back, onSeePlans)
    LapseQuestion { navigator.open(WebhookRemovalRoute) }
}

/** The projects open the screens of push through the row of theirs. */
@Composable
internal fun ProjectPush(projectId: String, navigator: Navigator) {
    val viewModel = koinViewModel<ProjectPushViewModel> { parametersOf(projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    AskOnce(viewModel.screen)
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    TrackedScreen(viewModel.screen) {
        ProjectPushScreen(
            state,
            onProvider = {
                viewModel.onProvider(it)
                navigator.open(ProviderPushRoute(it.raw, projectId))
            },
            onOpenSettings = viewModel::onOpenNotificationSettings,
            onBack = navigator::back,
        )
    }
}

@Composable
internal fun Removal(onClosed: () -> Unit) {
    val viewModel = koinViewModel<RemovalViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    RemovalScreen(state, viewModel::onRetry, onClose = { viewModel.onClose(onClosed) }, onOpenLink = rememberLinkOpener())
}
