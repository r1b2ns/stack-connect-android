package one.zerosixteen.stackconnect.feature.now.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackSuggestionCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.defaultIcon
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.accounts_8a7c
import one.zerosixteen.stackconnect.core.resources.add_widgets
import one.zerosixteen.stackconnect.core.resources.add_widgets_to_keep_an_eye_on_your_apps
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.connect_an_account
import one.zerosixteen.stackconnect.core.resources.connect_app_stores_analytics_and_code
import one.zerosixteen.stackconnect.core.resources.connect_your_accounts
import one.zerosixteen.stackconnect.core.resources.customize_widgets
import one.zerosixteen.stackconnect.core.resources.manage
import one.zerosixteen.stackconnect.core.resources.no_widgets_yet
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.today_all_apps_title
import one.zerosixteen.stackconnect.feature.now.common.NowScreenScope
import one.zerosixteen.stackconnect.feature.now.common.PreviewNow
import one.zerosixteen.stackconnect.feature.now.common.ProvideTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AllApps(navigator: Navigator) {
    val viewModel = koinViewModel<HomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() } }
    NowScreenScope(viewModel, navigator, snackbar) {
        HomeScreen(
            state,
            HomeActions(
                onBack = navigator::back,
                onAccount = viewModel::openAccount,
                onManageAccounts = viewModel::manageAccounts,
                onCustomize = viewModel::customize,
                onAddAccount = viewModel::addAccount,
                onRefresh = viewModel::refresh,
                items = HomeItemActions(
                    onOpen = viewModel::openItem,
                    onSeeMore = { viewModel.openItem(AnalyticsButton.SEE_MORE, NowDestination.AllReviews) },
                ),
            ),
            snackbar,
            isRefreshing = isRefreshing,
        )
    }
}

@Immutable
internal class HomeActions(
    val onBack: () -> Unit = {},
    val onAccount: (AccountModel) -> Unit = {},
    val onManageAccounts: () -> Unit = {},
    val onCustomize: () -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val items: HomeItemActions = HomeItemActions(),
)

@Composable
internal fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
) {
    val grid = rememberLazyStaggeredGridState()
    OnTabReselected { grid.animateScrollToItem(0) }
    val hasAccounts = state.accounts.isNotEmpty()
    StackScaffold(
        fillsWidth = true,
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.today_all_apps_title),
                onBack = actions.onBack,
                actions = listOf(
                    StackAction(stringResource(Res.string.customize_widgets), StackIcons.AppsFilled, onClick = actions.onCustomize),
                ).takeIf { hasAccounts }.orEmpty(),
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh)))
                    .takeIf { hasAccounts }
                    .orEmpty(),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            !hasAccounts -> StackEmptyState(
                stringResource(Res.string.connect_your_accounts),
                Modifier.padding(padding),
                message = stringResource(Res.string.connect_app_stores_analytics_and_code),
                icon = StackIcons.Link,
                actionText = stringResource(Res.string.connect_an_account),
                onAction = actions.onAddAccount,
            )

            else -> ProvideTime(state.now, ticks = false) {
                StackPullToRefresh(isRefreshing, actions.onRefresh, Modifier.fillMaxSize()) { Content(state, actions, grid, padding) }
            }
        }
    }
}

@Composable
private fun Content(state: HomeState, actions: HomeActions, grid: LazyStaggeredGridState, padding: PaddingValues) {
    val columns = if (currentWidthClass() == WidthClass.COMPACT) 1 else 2
    val margin = screenMargin()
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Fixed(columns),
            Modifier.fillMaxSize().padding(horizontal = margin),
            grid,
            padding.withExtra(bottom = Spacing.xl),
            verticalItemSpacing = Spacing.l,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            item(key = "accounts", contentType = "accounts") { Accounts(state.accounts, actions) }
            items(state.widgets, key = { it.configuration.id }, contentType = { it.configuration.kind }) {
                HomeWidgetView(it, state.issues, actions.items, Modifier.animateItem())
            }
            if (state.widgets.isEmpty()) {
                item(key = "no-widgets", contentType = "no-widgets") {
                    StackSuggestionCard(
                        stringResource(Res.string.no_widgets_yet),
                        stringResource(Res.string.add_widgets_to_keep_an_eye_on_your_apps),
                        stringResource(Res.string.add_widgets),
                        actions.onCustomize,
                        Modifier.padding(top = Spacing.l),
                        icon = StackIcons.AppsFilled,
                    )
                }
            }
        }
    }
}

/** Every account opens what it has: its apps, its projects or its repositories. */
@Composable
private fun Accounts(accounts: List<HomeAccount>, actions: HomeActions) = Column {
    StackSectionHeader(stringResource(Res.string.accounts_8a7c)) {
        StackButton(stringResource(Res.string.manage), actions.onManageAccounts, emphasis = ButtonEmphasis.TEXT)
    }
    accounts.forEachIndexed { index, (account, issue) ->
        StackRow(
            action = RowAction.Click { actions.onAccount(account) },
            position = RowPosition(index, accounts.size),
            leading = { StackProviderTile(account.providerType, size = 40.dp) },
            supporting = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(account.providerType.style.name)
                    if (issue != null) StackStatusLine(issue.label.text.asString(), issue.label.tone, icon = issue.label.tone.defaultIcon)
                }
            },
        ) { Text(account.name) }
    }
}

@StackScreenPreview
@Composable
private fun HomePreview() = PreviewTheme {
    val accounts = PreviewNow.context.accounts.values
        .map { HomeAccount(it, issue = null) }
    HomeScreen(HomeState(isLoading = false, now = PreviewNow.now, accounts = accounts), HomeActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun EmptyHomePreview() = PreviewTheme {
    HomeScreen(HomeState(isLoading = false, now = PreviewNow.now), HomeActions(), rememberStackSnackbarState())
}
