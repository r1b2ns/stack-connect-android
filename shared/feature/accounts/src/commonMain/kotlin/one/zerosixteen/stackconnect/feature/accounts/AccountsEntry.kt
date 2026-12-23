package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AccountPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.AccountSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.CertificatesRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.DevicesRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.IdentifiersRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.ProfilesRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.accountHomeRoute
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsActions
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsScreen
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailActions
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailScreen
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountPlace
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsActions
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsScreen
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.Repair
import one.zerosixteen.stackconnect.feature.accounts.export.ExportAccount
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsActions
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsEffect
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsScreen
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsViewModel
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardScreen
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What an account signs in with. Only from its detail: nothing else leads to secrets. */
@Serializable
internal data class AccountCredentialsRoute(val accountId: String) : Route

/** The accounts, what each of them is, and the wizard that adds or repairs one. */
internal class AccountsEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AccountsRoute> { AccountsRoot(it.toRoute<AccountsRoute>().reimportAccountId, navigator) }
        composable<AccountRoute> {
            AccountDetail(it.toRoute<AccountRoute>().accountId, navigator)
        }
        composable<AccountSettingsRoute> { AccountSettings(it.toRoute<AccountSettingsRoute>().accountId, navigator::back) }
        composable<AccountCredentialsRoute> { AccountCredentials(it.toRoute<AccountCredentialsRoute>().accountId, navigator::back) }
        composable<ConnectAccountRoute> { entry ->
            val route = entry.toRoute<ConnectAccountRoute>()
            StackCover(onBack = {}) { WizardScreen(koinViewModel { parametersOf(route) }, onClose = navigator::back) }
        }
    }
}

@Composable
internal fun AccountsRoot(reimportAccountId: String?, navigator: Navigator) {
    val viewModel = koinViewModel<AccountsViewModel> { parametersOf(reimportAccountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tracker = LocalAnalyticsTracker.current

    fun tap(button: AnalyticsButton) = tracker?.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.ACCOUNTS_LIST))

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                // Its settings open from the gear of what it shows.
                is AccountsEffect.Open -> accountHomeRoute(effect.account.id, effect.account.providerType)?.let(navigator::open)

                is AccountsEffect.Reconnect -> navigator.open(ConnectAccountRoute.reconnect(effect.accountId, ConnectSource.ACCOUNTS_LIST))
            }
        }
    }
    TrackedScreen(AnalyticsScreen.ACCOUNTS_LIST) {
        AccountsScreen(
            state,
            AccountsActions(
                onBack = navigator::back,
                onOpen = {
                    tap(AnalyticsButton.ACCOUNT)
                    viewModel.open(it)
                },
                onAdd = {
                    tap(AnalyticsButton.ADD_ACCOUNT)
                    navigator.open(ConnectAccountRoute.choose(ConnectSource.ACCOUNTS_LIST))
                },
                onImport = {
                    tap(AnalyticsButton.IMPORT_ACCOUNT)
                    navigator.open(ConnectAccountRoute.importFile(ConnectSource.ACCOUNTS_LIST))
                },
                onToggle = viewModel::toggle,
                onAskDelete = { tap(AnalyticsButton.DELETE) },
                onDelete = {
                    tap(AnalyticsButton.CONFIRM_DELETE)
                    viewModel.delete(it)
                },
                onReimport = {
                    tap(AnalyticsButton.REIMPORT)
                    viewModel.reimport()
                },
                onExpiredClosed = {
                    tap(AnalyticsButton.CANCEL)
                    viewModel.onExpiredClosed()
                },
                onCancel = { tap(AnalyticsButton.CANCEL) },
            ),
        )
    }
}

@Composable
internal fun AccountDetail(id: String, navigator: Navigator) {
    val viewModel = koinViewModel<AccountDetailViewModel> { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tracker = LocalAnalyticsTracker.current
    var isExporting by rememberSaveable { mutableStateOf(false) }
    var wasThere by remember { mutableStateOf(false) }

    fun tap(button: AnalyticsButton) = tracker?.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.ACCOUNT_DETAIL))

    LaunchedEffect(state.account == null, state.isLoading) {
        if (state.account != null) wasThere = true
        // Deleted: from here, or by the reset of the app.
        if (state.account == null && !state.isLoading && wasThere) navigator.backToRoot()
    }
    TrackedScreen(AnalyticsScreen.ACCOUNT_DETAIL) {
        AccountDetailScreen(
            state,
            AccountDetailActions(
                onBack = navigator::back,
                onOpen = { place ->
                    tap(place.button)
                    if (place == AccountPlace.EXPORT) isExporting = true else navigator.open(place.route(id))
                },
                onRepair = { repair ->
                    tap(if (repair == Repair.UPDATE_TOKEN) AnalyticsButton.UPDATE_TOKEN else AnalyticsButton.SIGN_IN_AGAIN)
                    navigator.open(ConnectAccountRoute.reconnect(id, ConnectSource.SETTINGS))
                },
                onAskDelete = { tap(AnalyticsButton.DELETE) },
                onDelete = {
                    tap(AnalyticsButton.CONFIRM_DELETE)
                    viewModel.delete()
                },
                onCancel = { tap(AnalyticsButton.CANCEL) },
            ),
        )
    }
    if (isExporting) Export(id) { isExporting = false }
}

private fun AccountPlace.route(accountId: String): Route = when (this) {
    AccountPlace.CERTIFICATES -> CertificatesRoute(accountId)
    AccountPlace.IDENTIFIERS -> IdentifiersRoute(accountId)
    AccountPlace.DEVICES -> DevicesRoute(accountId)
    AccountPlace.PROFILES -> ProfilesRoute(accountId)
    AccountPlace.SETTINGS, AccountPlace.EXPORT -> AccountSettingsRoute(accountId)
    AccountPlace.CREDENTIALS -> AccountCredentialsRoute(accountId)
    AccountPlace.PUSH -> AccountPushSettingsRoute(accountId)
}

@Composable
private fun Export(id: String, onClose: () -> Unit) = StepScope { ExportAccount(koinViewModel { parametersOf(id) }, onClose) }

@Composable
private fun AccountSettings(id: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<AccountSettingsViewModel> { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val tracker = LocalAnalyticsTracker.current
    var isExporting by rememberSaveable { mutableStateOf(false) }
    ShowMessages(viewModel.messages, snackbar)
    TrackedScreen(AnalyticsScreen.ACCOUNT_SETTINGS) {
        AccountSettingsScreen(
            state,
            AccountSettingsActions(
                onBack,
                viewModel::edit,
                viewModel::onEditorClosed,
                viewModel::rename,
                viewModel::setDeveloperId,
                viewModel::setRole,
                onExport = {
                    tracker?.track(AnalyticsEvent.buttonTap(AnalyticsButton.EXPORT, AnalyticsScreen.ACCOUNT_SETTINGS))
                    isExporting = true
                },
            ),
            snackbar,
        )
    }
    if (isExporting) Export(id) { isExporting = false }
}

@Composable
private fun AccountCredentials(id: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<AccountCredentialsViewModel> { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    ShowMessages(viewModel.messages, snackbar)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStop() }
    TrackedScreen(AnalyticsScreen.ACCOUNT_CREDENTIALS) {
        AccountCredentialsScreen(
            state,
            AccountCredentialsActions(onBack, viewModel::toggle, viewModel::copy, viewModel::retry, viewModel::onScreenLockAsked),
            snackbar,
        )
    }
}

@Composable
private fun ShowMessages(messages: Flow<UiText>, snackbar: StackSnackbarState) {
    LaunchedEffect(messages, snackbar) { messages.collect { launch { snackbar.show(it.resolve()) } } }
}

/** What [content] shows starts from nothing each time, also in a screen that stays. */
@Composable
private fun StepScope(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content = content)
