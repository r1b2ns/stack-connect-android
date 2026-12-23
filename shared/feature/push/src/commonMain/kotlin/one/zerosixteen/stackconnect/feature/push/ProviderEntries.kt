package one.zerosixteen.stackconnect.feature.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.files.rememberLinkOpener
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.push.appstore.AppStorePushActions
import one.zerosixteen.stackconnect.feature.push.appstore.AppStorePushScreen
import one.zerosixteen.stackconnect.feature.push.appstore.AppStorePushViewModel
import one.zerosixteen.stackconnect.feature.push.code.CodeKindsScreen
import one.zerosixteen.stackconnect.feature.push.code.CodePushActions
import one.zerosixteen.stackconnect.feature.push.code.CodePushScreen
import one.zerosixteen.stackconnect.feature.push.code.CodePushViewModel
import one.zerosixteen.stackconnect.feature.push.code.TokenSheet
import one.zerosixteen.stackconnect.feature.push.common.AdminRequests
import one.zerosixteen.stackconnect.feature.push.common.ConditionActions
import one.zerosixteen.stackconnect.feature.push.common.NotificationPermission
import one.zerosixteen.stackconnect.feature.push.common.ProviderActions
import one.zerosixteen.stackconnect.feature.push.common.ProviderViewModel
import one.zerosixteen.stackconnect.feature.push.common.PushAccess
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.common.rememberNotificationQuestion
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayPushActions
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayPushScreen
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayPushViewModel
import one.zerosixteen.stackconnect.feature.push.googleplay.PlaySetup
import one.zerosixteen.stackconnect.feature.push.googleplay.PlaySetupActions
import one.zerosixteen.stackconnect.feature.push.googleplay.PlaySetupSheet
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Asks for the permission to notify where nobody did yet. */
@Composable
internal fun AskOnce(screen: AnalyticsScreen) {
    val permission = koinInject<NotificationPermission>()
    val scope = rememberCoroutineScope()
    val question = rememberNotificationQuestion { isAllowed -> val _ = scope.launch { permission.onAnswer(isAllowed, screen) } }
    LaunchedEffect(Unit) { if (question.isNeeded && !permission.wasAsked()) question.ask() }
}

@Composable
internal fun ProviderPush(
    target: PushTarget,
    navigator: Navigator,
    onBack: (() -> Unit)?,
    onSeePlans: () -> Unit,
) = when (target.provider) {
    ProviderType.APPLE -> AppStoreProvider(target, navigator, onBack, onSeePlans)
    ProviderType.GOOGLE_PLAY -> PlayProvider(target, navigator, onBack, onSeePlans)
    else -> CodeProvider(target, navigator, onBack, onSeePlans)
}

@Composable
private fun providerActions(
    viewModel: ProviderViewModel,
    navigator: Navigator,
    onBack: (() -> Unit)?,
    onSeePlans: () -> Unit,
): ProviderActions {
    val access = koinInject<PushAccess>()
    AskOnce(viewModel.screen)
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    return ProviderActions(
        conditions = ConditionActions(
            onRetryStatus = viewModel::onRefresh,
            onSeePlans = onSeePlans,
            onManage = access::openManagement,
            onOpenNotificationSettings = viewModel::onOpenNotificationSettings,
            onOpenLiveSettings = viewModel::onOpenLiveSettings,
            onCategory = viewModel::onCategory,
        ),
        onBack = onBack,
        onRefresh = viewModel::onRefresh,
        onConnect = {
            viewModel.onConnect()
            navigator.open(ConnectAccountRoute.provider(viewModel.target.provider, ConnectSource.PUSH_SETTINGS))
        },
        onRetry = viewModel::onRetry,
        onShareRequest = { viewModel.tap(AnalyticsButton.SHARE_PERMISSION_REQUEST, details = it.details) },
    )
}

@Composable
private fun AppStoreProvider(target: PushTarget, navigator: Navigator, onBack: (() -> Unit)?, onSeePlans: () -> Unit) {
    val viewModel = koinViewModel<AppStorePushViewModel> { parametersOf(target) }
    val alerts by viewModel.state.collectAsStateWithLifecycle()
    val conditions by viewModel.conditions.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val actions = AppStorePushActions(
        providerActions(viewModel, navigator, onBack, onSeePlans),
        viewModel::onApp,
        viewModel::onRevenue,
        viewModel::onSendTest,
        viewModel::onRecreate,
    )
    FeatureScreen(viewModel, snackbar) { AppStorePushScreen(alerts, conditions, actions, snackbar) }
}

@Composable
private fun PlayProvider(target: PushTarget, navigator: Navigator, onBack: (() -> Unit)?, onSeePlans: () -> Unit) {
    val viewModel = koinViewModel<PlayPushViewModel> { parametersOf(target) }
    val alerts by viewModel.state.collectAsStateWithLifecycle()
    val conditions by viewModel.conditions.collectAsStateWithLifecycle()
    val setup by viewModel.setup.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val actions = PlayPushActions(
        providerActions(viewModel, navigator, onBack, onSeePlans),
        viewModel::onReleaseAlerts,
        viewModel::onRevenue,
        viewModel::onKind,
        viewModel::onOpenSetup,
    )
    FeatureScreen(viewModel, snackbar) {
        PlayPushScreen(alerts, conditions, actions, snackbar)
        setup?.let { SetupSheet(it, viewModel) }
    }
}

@Composable
private fun SetupSheet(setup: PlaySetup, viewModel: PlayPushViewModel) {
    val copy = rememberCopy()
    val open = rememberLinkOpener()
    // Play Console opens over the app and leaves it started: the question to the push service goes on.
    LifecycleStartEffect(setup.accountId) {
        viewModel.onSetupShown()
        onStopOrDispose { viewModel.onSetupHidden() }
    }
    PlaySetupSheet(
        setup,
        PlaySetupActions(
            onCopy = copy,
            onOpenConsole = {
                viewModel.onOpenPlayConsole()
                open(AdminRequests.PLAY_CONSOLE)
            },
            onShare = { viewModel.tap(AnalyticsButton.SHARE_PERMISSION_REQUEST, details = it.details) },
            onRetry = viewModel::onRetryTest,
            onDismiss = viewModel::onCloseSetup,
        ),
    )
}

@Composable
private fun CodeProvider(target: PushTarget, navigator: Navigator, onBack: (() -> Unit)?, onSeePlans: () -> Unit) {
    val viewModel = koinViewModel<CodePushViewModel> { parametersOf(target) }
    val alerts by viewModel.state.collectAsStateWithLifecycle()
    val conditions by viewModel.conditions.collectAsStateWithLifecycle()
    val token by viewModel.tokenQuestion.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdatingToken.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LifecycleResumeEffect(viewModel) {
        viewModel.onReturn()
        onPauseOrDispose { }
    }
    val actions = CodePushActions(
        providerActions(viewModel, navigator, onBack, onSeePlans),
        viewModel::onRepository,
        viewModel::onScope,
        onKinds = { navigator.open(CodeKindsRoute(target.providerName)) },
    )
    FeatureScreen(viewModel, snackbar) {
        CodePushScreen(target.host, alerts, conditions, actions, snackbar)
        token?.takeIf { !isUpdating }?.let { row ->
            TokenSheet(
                onUpdate = {
                    viewModel.onUpdateToken()
                    navigator.open(ConnectAccountRoute.reconnect(row.accountId, ConnectSource.PUSH_SETTINGS))
                },
                onDismiss = viewModel::onDismissToken,
            )
        }
    }
}

@Composable
internal fun CodeKinds(target: PushTarget, navigator: Navigator) {
    val viewModel = koinViewModel<CodePushViewModel> { parametersOf(target) }
    val conditions by viewModel.conditions.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val actions = providerActions(viewModel, navigator, navigator::back, onSeePlans = {})
    FeatureScreen(viewModel, snackbar) { CodeKindsScreen(target.host, conditions, actions, snackbar) }
}
