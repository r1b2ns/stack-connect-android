package one.zerosixteen.stackconnect.feature.now.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowGroup
import one.zerosixteen.stackconnect.core.now.NowRow
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.now_card_dismiss
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_back
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_title
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.today_metric_pipelines
import one.zerosixteen.stackconnect.feature.now.common.AccountHeader
import one.zerosixteen.stackconnect.feature.now.common.CardRow
import one.zerosixteen.stackconnect.feature.now.common.DismissMethod
import one.zerosixteen.stackconnect.feature.now.common.ItemActions
import one.zerosixteen.stackconnect.feature.now.common.ItemRow
import one.zerosixteen.stackconnect.feature.now.common.NowScreenScope
import one.zerosixteen.stackconnect.feature.now.common.PreviewNow
import one.zerosixteen.stackconnect.feature.now.common.ProvideTime
import one.zerosixteen.stackconnect.feature.now.common.emptyText
import one.zerosixteen.stackconnect.feature.now.common.icon
import one.zerosixteen.stackconnect.feature.now.common.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun WidgetList(subject: ListSubject, navigator: Navigator) {
    val viewModel = koinViewModel<WidgetListViewModel> { parametersOf(subject) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() } }
    NowScreenScope(viewModel, navigator, snackbar) {
        WidgetListScreen(
            subject,
            state,
            WidgetListActions(
                onBack = navigator::back,
                onOpen = viewModel::openItem,
                onDismiss = viewModel::dismiss,
                onRefresh = viewModel::refresh,
            ),
            snackbar,
            isRefreshing = isRefreshing,
        )
    }
}

@Immutable
internal class WidgetListActions(
    val onBack: () -> Unit = {},
    val onOpen: (NowDestination, NowCard?) -> Unit = { _, _ -> },
    val onDismiss: (NowCard, DismissMethod) -> Unit = { _, _ -> },
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun WidgetListScreen(
    subject: ListSubject,
    state: WidgetListState,
    actions: WidgetListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
) {
    val list = rememberLazyListState()
    OnTabReselected { list.animateScrollToItem(0) }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                if (subject is ListSubject.Widget) subject.kind.title.asString() else stringResource(Res.string.today_metric_pipelines),
                onBack = actions.onBack,
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.isEmpty -> StackEmptyState(
                stringResource(Res.string.now_widget_list_empty_title),
                Modifier.padding(padding),
                message = subject.widgetKind.emptyText.asString(),
                icon = subject.widgetKind.icon,
                actionText = stringResource(Res.string.now_widget_list_empty_back),
                onAction = actions.onBack,
            )

            else -> ProvideTime(state.now, state.ticks) {
                StackPullToRefresh(isRefreshing, actions.onRefresh, Modifier.fillMaxSize()) { Items(state, actions, list, padding) }
            }
        }
    }
}

@Composable
private fun Items(state: WidgetListState, actions: WidgetListActions, list: LazyListState, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(top = Spacing.s, bottom = Spacing.xl)) {
        val item = ItemActions(onOpen = actions.onOpen, onDismiss = { actions.onDismiss(it, DismissMethod.MENU) })
        groups(state.cards) { card, position ->
            DismissibleCard(card, actions) {
                CardRow(
                    card,
                    position,
                    item,
                    isNew = card.id in state.context.newCardIds,
                    namesAppleId = state.context.namesAppleId,
                )
            }
        }
        groups(state.rows) { row, position -> ItemRow(row, position, item) }
    }

/** A section for each account. */
private fun <T> LazyListScope.groups(groups: List<NowGroup<T>>, row: @Composable (T, RowPosition) -> Unit) =
    groups.forEach { group ->
        group.account?.let { account -> item(key = "account.${account.id}", contentType = "account") { AccountHeader(account) } }
        stackGroup(group.items, key = { if (it is NowCard) it.id else (it as NowRow).id }) { item, position ->
            row(item, position)
        }
    }

/** The menu of the row does the same as the swipe. */
@Composable
private fun DismissibleCard(card: NowCard, actions: WidgetListActions, content: @Composable () -> Unit) {
    if (!card.isDismissible) {
        content()
        return
    }
    val dismiss = StackAction(stringResource(Res.string.now_card_dismiss), StackIcons.Close, isDestructive = true) {
        actions.onDismiss(card, DismissMethod.SWIPE)
    }
    StackSwipeRow(endAction = dismiss, content = content)
}

@Composable
private fun PreviewList(state: WidgetListState) = PreviewTheme {
    WidgetListScreen(ListSubject.Widget(NowWidgetKind.LIVE), state, WidgetListActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun WidgetListPreview() = PreviewList(
    WidgetListState(isLoading = false, now = PreviewNow.now, cards = PreviewNow.cards, context = PreviewNow.context),
)

@StackScreenPreview
@Composable
private fun EmptyListPreview() = PreviewList(WidgetListState(isLoading = false, now = PreviewNow.now, context = PreviewNow.context))
