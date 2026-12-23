package one.zerosixteen.stackconnect.feature.now.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackSuggestionCard
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_account
import one.zerosixteen.stackconnect.core.resources.android_now_syncing
import one.zerosixteen.stackconnect.core.resources.now_all_apps_subtitle
import one.zerosixteen.stackconnect.core.resources.now_edit_enter
import one.zerosixteen.stackconnect.core.resources.now_empty_add_widgets
import one.zerosixteen.stackconnect.core.resources.now_empty_message
import one.zerosixteen.stackconnect.core.resources.now_empty_title
import one.zerosixteen.stackconnect.core.resources.now_widgets_title
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.sign_in
import one.zerosixteen.stackconnect.core.resources.today_all_apps_title
import one.zerosixteen.stackconnect.core.resources.today_empty_connect
import one.zerosixteen.stackconnect.core.resources.today_empty_message
import one.zerosixteen.stackconnect.core.resources.today_empty_title
import one.zerosixteen.stackconnect.core.resources.today_failed_title
import one.zerosixteen.stackconnect.core.resources.today_freshness_hours
import one.zerosixteen.stackconnect.core.resources.today_freshness_just_now
import one.zerosixteen.stackconnect.core.resources.today_freshness_minutes
import one.zerosixteen.stackconnect.core.resources.today_loading
import one.zerosixteen.stackconnect.core.resources.today_quiet_message
import one.zerosixteen.stackconnect.core.resources.today_quiet_title
import one.zerosixteen.stackconnect.core.resources.today_sign_in_title
import one.zerosixteen.stackconnect.core.resources.today_summary_attention
import one.zerosixteen.stackconnect.core.resources.today_summary_live
import one.zerosixteen.stackconnect.core.resources.today_summary_new
import one.zerosixteen.stackconnect.core.resources.today_summary_quiet
import one.zerosixteen.stackconnect.core.resources.today_tab_title
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.now.common.DismissMethod
import one.zerosixteen.stackconnect.feature.now.common.Lead
import one.zerosixteen.stackconnect.feature.now.common.LeadView
import one.zerosixteen.stackconnect.feature.now.common.NowScreenScope
import one.zerosixteen.stackconnect.feature.now.common.PreviewNow
import one.zerosixteen.stackconnect.feature.now.common.ProvideTime
import one.zerosixteen.stackconnect.feature.now.common.WidgetActions
import one.zerosixteen.stackconnect.feature.now.common.WidgetView
import one.zerosixteen.stackconnect.feature.now.common.asDay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun NowRoot(navigator: Navigator) {
    val viewModel = koinViewModel<NowViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val extra = koinInject<NowBanners>()
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() } }
    NowScreenScope(viewModel, navigator, snackbar) {
        NowScreen(
            state,
            NowActions(
                widgets = WidgetActions(
                    onHeader = viewModel::openWidget,
                    onOpen = viewModel::openItem,
                    onDismiss = { viewModel.dismiss(it, DismissMethod.MENU) },
                    onEdit = { viewModel.edit("context_menu") },
                ),
                banners = BannerActions(
                    onSignIn = viewModel::signIn,
                    onChooseSignIn = {
                        viewModel.chooseSignIn()
                        isChoosing = true
                    },
                    onCloseSignIns = viewModel::closeSignIns,
                    onEnterCode = viewModel::enterCode,
                    onReviewAgreements = viewModel::reviewAgreements,
                    onShareAgreements = viewModel::shareAgreements,
                    onCloseAgreements = viewModel::closeAgreements,
                ),
                onAllApps = viewModel::openAllApps,
                onAddAccount = viewModel::addAccount,
                onEdit = { viewModel.edit("menu") },
                onGallery = viewModel::openGallery,
                onRetry = viewModel::retry,
                onRefresh = viewModel::refresh,
            ),
            snackbar,
            isRefreshing = isRefreshing,
            extraBanners = { extra.Content(navigator) },
        )
        if (isChoosing && state.banners.signIns.isNotEmpty()) {
            SignInChooser(
                state.banners.signIns,
                onPick = {
                    isChoosing = false
                    viewModel.signIn(it)
                },
                onDismiss = { isChoosing = false },
            )
        }
    }
}

@Immutable
internal class NowActions(
    val widgets: WidgetActions = WidgetActions({}, { _, _, _ -> }, {}, {}),
    val banners: BannerActions = BannerActions(),
    val onAllApps: () -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onEdit: () -> Unit = {},
    /** With where it was opened, for analytics. */
    val onGallery: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun NowScreen(
    state: NowState,
    actions: NowActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    extraBanners: @Composable () -> Unit = {},
) {
    val grid = rememberLazyStaggeredGridState()
    OnTabReselected { grid.animateScrollToItem(0) }
    StackScaffold(
        fillsWidth = true,
        topBar = {
            val canArrange = !state.isLoading && state.hasAccounts
            StackLargeTopAppBar(
                stringResource(Res.string.today_tab_title),
                it,
                subtitle = headerText(state),
                actions = if (canArrange) barActions(actions) else emptyList(),
                menu = if (canArrange) barMenu(state, actions) else emptyList(),
            )
        },
        modifier = modifier,
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        syncLabel = state.syncProgress?.let { (done, all) -> stringResource(Res.string.android_now_syncing, done, all) },
    ) { padding ->
        if (state.isLoading) {
            StackLoading(Modifier.padding(padding))
        } else {
            ProvideTime(state.now, state.ticks) {
                StackPullToRefresh(isRefreshing, actions.onRefresh, Modifier.fillMaxSize()) {
                    Board(state, actions, grid, padding, extraBanners)
                }
            }
        }
    }
}

@Composable
private fun barActions(actions: NowActions): List<StackAction> = listOf(
    StackAction(stringResource(Res.string.now_widgets_title), StackIcons.AppsFilled) { actions.onGallery("toolbar") },
    StackAction(stringResource(Res.string.add_account), StackIcons.Add, onClick = actions.onAddAccount),
)

@Composable
private fun barMenu(state: NowState, actions: NowActions): List<List<StackAction>> = listOf(
    listOf(
        StackAction(stringResource(Res.string.now_edit_enter), StackIcons.Edit, isEnabled = state.hasWidgets, onClick = actions.onEdit),
        StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh),
    ),
)

/** The day. What is going on is under it, in the content: it is too long for the bar of a phone. */
@Composable
private fun headerText(state: NowState): String? = if (state.isLoading) null else state.now.asDay()

@Composable
private fun Board(
    state: NowState,
    actions: NowActions,
    grid: LazyStaggeredGridState,
    padding: PaddingValues,
    extraBanners: @Composable () -> Unit,
) {
    val columns = if (currentWidthClass() == WidthClass.COMPACT || state.widgets.size < 2) 1 else 2
    val margin = screenMargin()
    val context = state.context.copy(margin = if (columns == 1) margin else 0.dp)
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Fixed(columns),
            Modifier.fillMaxSize().padding(horizontal = margin),
            grid,
            padding.withExtra(bottom = Spacing.xl),
            verticalItemSpacing = Spacing.l,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            wide("summary") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Summary(state)
                    BannerItems(state.banners, actions.banners)
                    extraBanners()
                }
            }
            wide("all-apps") { AllApps(actions.onAllApps) }
            if (state.hasAccounts) {
                accountRows(state, actions)
                items(state.widgets, key = { it.id }, contentType = { it.kind }) {
                    WidgetView(it, context, actions.widgets, Modifier.animateItem())
                }
                if (state.widgets.isEmpty()) wide("no-widgets") { NoWidgets(state, actions) }
            } else {
                wide("no-accounts") { NoAccounts(actions.onAddAccount) }
            }
        }
    }
}

/** Over both columns. */
private fun LazyStaggeredGridScope.wide(key: String, content: @Composable () -> Unit) =
    item(key = key, contentType = key, span = StaggeredGridItemSpan.FullLine) { content() }

@Composable
private fun Summary(state: NowState) {
    if (state.hasAccounts) {
        val counts = state.counts
        val parts = listOfNotNull(
            counts.live.takeIf { it > 0 }?.let { stringResource(Res.string.today_summary_live, it) },
            counts.attention.takeIf { it > 0 }?.let { stringResource(Res.string.today_summary_attention, it) },
            counts.new.takeIf { it > 0 }?.let { stringResource(Res.string.today_summary_new, it) },
        )
        Text(
            if (counts.isQuiet) stringResource(Res.string.today_summary_quiet) else parts.joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    state.offlineFor?.let { age ->
        StackStatusLine(
            when {
                age < 1.minutes -> stringResource(Res.string.today_freshness_just_now)
                age < 1.hours -> stringResource(Res.string.today_freshness_minutes, age.inWholeMinutes.toInt())
                else -> stringResource(Res.string.today_freshness_hours, age.inWholeHours.toInt())
            },
            StatusTone.NEUTRAL,
            icon = StackIcons.WifiOff,
        )
    }
}

@Composable
private fun AllApps(onClick: () -> Unit) = StackListRow(
    stringResource(Res.string.today_all_apps_title),
    subtitle = stringResource(Res.string.now_all_apps_subtitle),
    leading = { LeadView(Lead.Symbol(StackIcons.Smartphone, StatusTone.INFO)) },
    onClick = onClick,
    position = RowPosition(0, 1),
)

/** The accounts that need the user, the ones that failed and the ones that are read for the first time. */
private fun LazyStaggeredGridScope.accountRows(state: NowState, actions: NowActions) {
    if (state.signIns.isEmpty() && state.failed.isEmpty() && state.loading.isEmpty()) return
    wide("accounts") {
        Column {
            val count = state.signIns.size + state.failed.size + state.loading.size
            state.signIns.forEachIndexed { index, account ->
                AccountRow(account, stringResource(Res.string.today_sign_in_title, account.name), RowPosition(index, count)) {
                    StackButton(
                        stringResource(Res.string.sign_in),
                        { actions.banners.onSignIn(account) },
                        emphasis = ButtonEmphasis.TONAL,
                    )
                }
            }
            state.failed.forEachIndexed { index, account ->
                val position = RowPosition(state.signIns.size + index, count)
                AccountRow(account, stringResource(Res.string.today_failed_title, account.name), position) {
                    StackButton(stringResource(Res.string.try_again), actions.onRetry, emphasis = ButtonEmphasis.TONAL)
                }
            }
            state.loading.forEachIndexed { index, account ->
                val title = stringResource(Res.string.today_loading, account.name)
                AccountRow(account, title, RowPosition(count - state.loading.size + index, count)) { StackProgress(title) }
            }
        }
    }
}

@Composable
private fun AccountRow(account: AccountModel, title: String, position: RowPosition, end: @Composable () -> Unit) = StackListRow(
    title,
    subtitle = account.providerType.style.name,
    leading = { StackProviderTile(account.providerType, size = 40.dp) },
    badge = end,
    position = position,
)

@Composable
private fun NoAccounts(onAdd: () -> Unit) = StackEmptyState(
    title = stringResource(Res.string.today_empty_title),
    message = stringResource(Res.string.today_empty_message),
    icon = StackIcons.Sensors,
    actionText = stringResource(Res.string.today_empty_connect),
    onAction = onAdd,
)

@Composable
private fun NoWidgets(state: NowState, actions: NowActions) {
    if (!state.hasWidgets) {
        StackSuggestionCard(
            stringResource(Res.string.now_empty_title),
            stringResource(Res.string.now_empty_message),
            stringResource(Res.string.now_empty_add_widgets),
            { actions.onGallery("empty_state") },
            icon = StackIcons.AppsFilled,
        )
    } else if (state.loading.isEmpty()) {
        StackMessageCard(
            stringResource(Res.string.today_quiet_message),
            title = stringResource(Res.string.today_quiet_title),
            tone = StatusTone.SUCCESS,
        )
    }
}

@Composable
private fun PreviewBoard(state: NowState) = PreviewTheme { NowScreen(state, NowActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun BoardPreview() = PreviewBoard(
    NowState(
        isLoading = false,
        now = PreviewNow.now,
        counts = NowState.Counts(live = 1, attention = 1, new = 1),
        widgets = PreviewNow.widgets,
        hasWidgets = true,
        context = PreviewNow.context,
        banners = Banners(agreements = listOf(PreviewNow.store)),
    ),
)

@StackScreenPreview
@Composable
private fun OfflineBoardPreview() = PreviewBoard(
    NowState(
        isLoading = false,
        now = PreviewNow.now,
        offlineFor = 3.hours,
        failed = listOf(PreviewNow.firebase),
        hasWidgets = true,
        context = PreviewNow.context,
    ),
)

@StackScreenPreview
@Composable
private fun NoAccountsPreview() = PreviewBoard(NowState(isLoading = false, now = PreviewNow.now))

@StackScreenPreview
@Composable
private fun LoadingBoardPreview() = PreviewBoard(NowState())
