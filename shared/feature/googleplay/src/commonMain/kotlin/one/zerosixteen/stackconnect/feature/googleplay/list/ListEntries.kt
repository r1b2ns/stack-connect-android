package one.zerosixteen.stackconnect.feature.googleplay.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTabs
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.navigation.AccountSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.HiddenAppsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.add_app
import one.zerosixteen.stackconnect.core.resources.android_play_remove_app_message
import one.zerosixteen.stackconnect.core.resources.android_play_remove_app_title
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.hidden_apps
import one.zerosixteen.stackconnect.core.resources.invite_user
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.syncing_apps
import one.zerosixteen.stackconnect.core.resources.syncing_users
import one.zerosixteen.stackconnect.core.resources.users
import one.zerosixteen.stackconnect.feature.googleplay.PlayUserRoute
import one.zerosixteen.stackconnect.feature.googleplay.app.App
import one.zerosixteen.stackconnect.feature.googleplay.users.Invite
import one.zerosixteen.stackconnect.feature.googleplay.users.User
import one.zerosixteen.stackconnect.feature.googleplay.users.UsersTab
import one.zerosixteen.stackconnect.feature.googleplay.users.UsersViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The apps and the people of an account, beside what is open when the window is wide. */
@Composable
internal fun AppListPanes(accountId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { key, onOpen ->
                AppsAndUsers(accountId, navigator, key?.let(Opened::of)) { onOpen(it.key) }
            },
            detail = { key, onBack ->
                key(key) {
                    ScreenScope {
                        when (val opened = Opened.of(key)) {
                            is Opened.App -> App(accountId, opened.packageName, navigator, onBack)
                            is Opened.User -> User(accountId, opened.email, onBack)
                        }
                    }
                }
            },
        )
    } else {
        AppsAndUsers(accountId, navigator, null) {
            navigator.open(
                when (it) {
                    is Opened.App -> GooglePlayAppRoute(accountId, it.packageName)
                    is Opened.User -> PlayUserRoute(accountId, it.email)
                },
            )
        }
    }
}

/** What the pane beside the list shows, as one text that survives a new configuration. */
internal sealed interface Opened {
    val key: String

    data class App(val packageName: String) : Opened {
        override val key: String get() = "app:$packageName"
    }

    data class User(val email: String) : Opened {
        override val key: String get() = "$USER$email"
    }

    companion object {
        private const val USER = "user:"

        fun of(key: String): Opened = if (key.startsWith(USER)) User(key.removePrefix(USER)) else App(key.substringAfter(':'))
    }
}

@Composable
private fun AppsAndUsers(accountId: String, navigator: Navigator, opened: Opened?, onOpen: (Opened) -> Unit) {
    val viewModel = koinViewModel<AppListViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var isInviting by rememberSaveable { mutableStateOf(false) }
    var appToRemove by remember { mutableStateOf<AppRow?>(null) }
    val pager = rememberPagerState { if (state.canViewUsers) 2 else 1 }

    fun go(button: AnalyticsButton, route: Route) {
        viewModel.tap(button)
        navigator.open(route)
    }
    val actions = AppListActions(
        onOpen = {
            viewModel.tap(AnalyticsButton.APP)
            onOpen(Opened.App(it))
        },
        onTogglePin = viewModel::togglePin,
        onHide = viewModel::hide,
        onRemove = { appToRemove = it },
        onOpenHidden = { go(AnalyticsButton.ARCHIVED_APPS, HiddenAppsRoute(accountId)) },
        onAdd = {
            viewModel.tap(AnalyticsButton.ADD_APP)
            isAdding = true
        },
        onReconnect = { go(AnalyticsButton.SIGN_IN_AGAIN, ConnectAccountRoute.reconnect(accountId, ConnectSource.OTHER)) },
        onRefresh = viewModel::refresh,
        onTap = viewModel::tap,
    )
    FeatureScreen(viewModel, snackbar) {
        // Made for the tab only: an account without the right to see people never asks for them.
        val users = if (state.canViewUsers) koinViewModel<UsersViewModel> { parametersOf(accountId) } else null
        val usersState = users?.state?.collectAsStateWithLifecycle()?.value
        val isOnUsers = users != null && pager.currentPage == 1
        StackScaffold(
            topBar = { behavior ->
                ListBar(state.accountName, behavior, navigator::back, if (isOnUsers) users::refresh else viewModel::refresh, actions) {
                    go(AnalyticsButton.ACCOUNT_SETTINGS, AccountSettingsRoute(accountId))
                }
            },
            kind = ScreenKind.TOP_LEVEL,
            snackbar = snackbar,
            syncLabel = when {
                isOnUsers -> stringResource(Res.string.syncing_users).takeIf { usersState?.isSyncing == true && !usersState.isLoading }
                else -> stringResource(Res.string.syncing_apps).takeIf { state.isSyncing && !state.isLoading }
            },
            floatingActionButton = {
                if (isOnUsers && usersState?.canInvite == true) {
                    StackFab(stringResource(Res.string.invite_user), StackIcons.Add, {
                        users.tap(AnalyticsButton.INVITE_USER)
                        isInviting = true
                    })
                }
            },
        ) { padding ->
            if (users == null) {
                AppListTab(state, actions, padding, (opened as? Opened.App)?.packageName)
            } else {
                Column(Modifier.padding(top = padding.calculateTopPadding())) {
                    StackTabs(listOf(stringResource(Res.string.apps_89dd), stringResource(Res.string.users)), pager)
                    val inner = padding.withoutTop()
                    HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                        if (page == 0) {
                            AppListTab(state, actions, inner, (opened as? Opened.App)?.packageName)
                        } else {
                            FeatureScreenPart(users, snackbar, isShown = isOnUsers) {
                                UsersTab(users, inner, (opened as? Opened.User)?.email) { onOpen(Opened.User(it)) }
                            }
                        }
                    }
                }
            }
        }
        if (isInviting && users != null) Invite(accountId, users::announce) { isInviting = false }
    }
    if (isAdding) AddApp(accountId) { isAdding = false }
    appToRemove?.let { row ->
        StackConfirmDialog(
            stringResource(Res.string.android_play_remove_app_title, row.name),
            stringResource(Res.string.android_play_remove_app_message),
            stringResource(Res.string.remove),
            {
                appToRemove = null
                viewModel.remove(row)
            },
            { appToRemove = null },
            isDestructive = true,
        )
    }
}

/** The tab counts as a screen of its own, once it is the one in front. */
@Composable
private fun FeatureScreenPart(viewModel: UsersViewModel, snackbar: StackSnackbarState, isShown: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAnalyticsScreen provides viewModel.screen, content = content)
    if (isShown) FeatureScreen(viewModel, snackbar) {}
}

@Composable
private fun PaddingValues.withoutTop(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        end = calculateEndPadding(direction),
        bottom = calculateBottomPadding(),
    )
}

@Composable
private fun ListBar(
    title: String,
    behavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    actions: AppListActions,
    onOpenSettings: () -> Unit,
) = StackLargeTopAppBar(
    title,
    behavior,
    onBack = onBack,
    actions = listOf(StackAction(stringResource(Res.string.account_settings), StackIcons.Settings, onClick = onOpenSettings)),
    menu = listOf(
        listOf(StackAction(stringResource(Res.string.add_app), StackIcons.Add, onClick = actions.onAdd)),
        listOf(
            StackAction(stringResource(Res.string.hidden_apps), StackIcons.VisibilityOff, onClick = actions.onOpenHidden),
            StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh),
        ),
    ),
)
