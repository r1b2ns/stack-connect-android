package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_action
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_choose_one_more
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_choose_two
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_choose_version
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_hint
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_two
import one.zerosixteen.stackconnect.core.resources.remote_config_history_never_published_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_never_published_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_only_version_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_only_version_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_open_console
import one.zerosixteen.stackconnect.core.resources.remote_config_history_origin_console
import one.zerosixteen.stackconnect.core.resources.remote_config_history_page_failed
import one.zerosixteen.stackconnect.core.resources.remote_config_history_retention
import one.zerosixteen.stackconnect.core.resources.remote_config_history_service_account
import one.zerosixteen.stackconnect.core.resources.remote_config_history_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_view_contents
import one.zerosixteen.stackconnect.core.resources.selected
import one.zerosixteen.stackconnect.core.resources.syncing_8a04
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigComparisonRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigContentsRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigVersionRoute
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

internal class VersionListActions(
    val onOpen: (String) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onLoadMore: (isRetry: Boolean) -> Unit = {},
    val onStartPicking: (String?) -> Unit = {},
    val onStopPicking: () -> Unit = {},
    val onPick: (String) -> Unit = {},
    val onCompare: (String, String) -> Unit = { _, _ -> },
    val onContents: (String) -> Unit = {},
    val onConsole: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** The versions of a project, beside the one that is open when the window is wide. */
@Composable
internal fun VersionListPanes(accountId: String, projectId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> VersionListPane(accountId, projectId, navigator, onOpen, selected) },
            detail = { number, onBack ->
                key(number) { ScreenScope { VersionDetail(accountId, projectId, number, navigator, onBack) } }
            },
        )
    } else {
        VersionListPane(accountId, projectId, navigator, { navigator.open(RemoteConfigVersionRoute(accountId, projectId, it)) })
    }
}

@Composable
private fun VersionListPane(
    accountId: String,
    projectId: String,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selected: String? = null,
) {
    val viewModel = koinViewModel<VersionListViewModel> { parametersOf(accountId, projectId, false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    FeatureScreen(viewModel, snackbar) {
        VersionListScreen(
            state,
            VersionListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.OPEN_VERSION)
                    onOpen(it)
                },
                onRefresh = viewModel::refresh,
                onLoadMore = viewModel::loadMore,
                onStartPicking = viewModel::startPicking,
                onStopPicking = viewModel::stopPicking,
                onPick = viewModel::pick,
                onCompare = { from, to ->
                    viewModel.tap(AnalyticsButton.COMPARE_VERSIONS)
                    viewModel.stopPicking()
                    navigator.open(RemoteConfigComparisonRoute(accountId, projectId, from, to))
                },
                onContents = {
                    viewModel.tap(AnalyticsButton.VIEW_CONTENTS)
                    navigator.open(RemoteConfigContentsRoute(accountId, projectId, it))
                },
                onConsole = {
                    viewModel.tap(AnalyticsButton.OPEN_FIREBASE_CONSOLE)
                    browser.openUri(consolePage(projectId))
                },
                failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::refresh),
            ),
            snackbar,
            selected = selected,
        )
    }
}

/** @param selected the version open in the pane beside the list. */
@Composable
internal fun VersionListScreen(
    state: VersionListState,
    actions: VersionListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selected: String? = null,
) {
    val failure = state.load.blocking(hasContent = state.days != null)
    val picked = state.picked
    StackBackHandler(isEnabled = picked != null, onBack = actions.onStopPicking)
    StackScaffold(
        topBar = { behavior ->
            if (picked != null) {
                StackTopAppBar(
                    if (picked.isEmpty()) {
                        stringResource(Res.string.remote_config_compare_choose_two)
                    } else {
                        stringResource(Res.string.selected, picked.size)
                    },
                    onBack = actions.onStopPicking,
                    scrollBehavior = behavior,
                    isClose = true,
                )
            } else {
                val compare = StackAction(stringResource(Res.string.remote_config_compare_action), StackIcons.CompareArrows) {
                    actions.onStartPicking(null)
                }
                StackTopAppBar(
                    stringResource(Res.string.remote_config_history_title),
                    onBack = actions.failure.onBack,
                    actions = if (state.versions.size > 1) listOf(compare) else emptyList(),
                    menu = listOf(
                        listOf(
                            StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh),
                            StackAction(
                                stringResource(Res.string.remote_config_history_open_console),
                                StackIcons.OpenInNew,
                                onClick = actions.onConsole,
                            ),
                        ),
                    ),
                    scrollBehavior = behavior,
                )
            }
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing_8a04).takeIf { state.load.isSyncing && state.days != null },
        bottomBar = { if (picked != null) CompareBar(picked, actions.onCompare) },
    ) { padding ->
        StackPullToRefresh(state.load.isSyncing && state.days != null, actions.onRefresh) {
            when {
                failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
                state.days == null -> StackSkeletonRows(Modifier.padding(padding))
                state.versions.isEmpty() -> NeverPublished(actions, Modifier.padding(padding))
                state.versions.size == 1 && !state.hasMore -> OnlyVersion(state.versions.first(), actions, Modifier.padding(padding))
                else -> Versions(state, actions, padding, selected)
            }
        }
    }
}

@Composable
private fun CompareBar(picked: List<String>, onCompare: (String, String) -> Unit) = StackActionBar {
    val pair = if (picked.size == 2) inOrder(picked[0], picked[1]) else null
    StackButton(
        when {
            pair != null -> stringResource(Res.string.remote_config_compare_two, pair.first, pair.second)
            picked.isEmpty() -> stringResource(Res.string.remote_config_compare_choose_two)
            else -> stringResource(Res.string.remote_config_compare_choose_one_more)
        },
        { pair?.let { onCompare(it.first, it.second) } },
        Modifier.weight(1f),
        enabled = pair != null,
    )
}

@Composable
private fun NeverPublished(actions: VersionListActions, modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.remote_config_history_never_published_title),
    modifier,
    stringResource(Res.string.remote_config_history_never_published_message),
    StackIcons.History,
    stringResource(Res.string.remote_config_history_open_console),
    actions.onConsole,
)

@Composable
private fun OnlyVersion(version: VersionItem, actions: VersionListActions, modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.remote_config_history_only_version_title),
    modifier,
    stringResource(Res.string.remote_config_history_only_version_message),
    StackIcons.History,
    stringResource(Res.string.remote_config_history_view_contents),
    { actions.onContents(version.number) },
    extra = {
        StackButton(stringResource(Res.string.remote_config_history_open_console), actions.onConsole, emphasis = ButtonEmphasis.TEXT)
    },
)

@Composable
private fun Versions(state: VersionListState, actions: VersionListActions, padding: PaddingValues, selected: String?) {
    val list = rememberLazyListState()
    LoadMoreNearTheEnd(list, state, actions.onLoadMore)
    val isPicking = state.picked != null
    // The hint comes above the first row: who was at the top stays there.
    LaunchedEffect(isPicking) { if (isPicking && list.firstVisibleItemIndex <= 1) list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = Spacing.xl)) {
        if (state.picked != null) item(key = "hint") { StackSectionFooter(stringResource(Res.string.remote_config_compare_hint)) }
        state.days.orEmpty().forEach { day ->
            stickyHeader(key = "day.${day.day}", contentType = "header") {
                Surface(Modifier.fillMaxWidth()) { StackSectionHeader(dayTitle(day.day)) }
            }
            stackGroup(day.versions, key = VersionItem::number) { version, position ->
                VersionRow(
                    version,
                    { if (state.picked == null) actions.onOpen(version.number) else actions.onPick(version.number) },
                    position,
                    isSelected = selected?.let { it == version.number },
                    isChecked = state.picked?.let { version.number in it },
                    onLongClick = if (state.picked == null) ({ actions.onStartPicking(version.number) }) else null,
                )
            }
        }
        versionListEnd(state, actions.onLoadMore)
    }
}

/** The page that comes, the one that failed, or where the versions end. */
internal fun LazyListScope.versionListEnd(state: VersionListState, onLoadMore: (isRetry: Boolean) -> Unit) = item(key = "end") {
    when {
        state.isMoreFailed -> StackInlineError(
            stringResource(Res.string.remote_config_history_page_failed),
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
            onRetry = { onLoadMore(true) },
        )

        state.hasMore -> StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))

        else -> StackSectionFooter(stringResource(Res.string.remote_config_history_retention))
    }
}

/** The next page starts before the user gets to the end. */
@Composable
internal fun LoadMoreNearTheEnd(list: LazyListState, state: VersionListState, onLoadMore: (isRetry: Boolean) -> Unit) {
    val load by rememberUpdatedState(onLoadMore)
    val count = state.versions.size
    if (!state.hasMore) return
    LaunchedEffect(list, count) {
        snapshotFlow {
            list.layoutInfo.run {
                totalItemsCount > 0 &&
                    (visibleItemsInfo.lastOrNull()?.index ?: 0) >= totalItemsCount - ROWS_LEFT
            }
        }.collect { if (it) load(false) }
    }
}

private const val ROWS_LEFT = 6

/** Picks the second version of a comparison. */
@Composable
internal fun VersionPicker(accountId: String, projectId: String, except: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<VersionListViewModel> { parametersOf(accountId, projectId, true) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    TrackedScreen(viewModel.screen) {
        StackFormDialog(
            stringResource(Res.string.remote_config_compare_choose_version),
            onClose,
            confirmText = null,
            onConfirm = {},
            hasChanges = false,
        ) { padding ->
            val failure = state.load.blocking(hasContent = state.days != null)
            val versions = state.versions.filter { it.number != except }
            LoadMoreNearTheEnd(list, state, viewModel::loadMore)
            when {
                failure != null -> FailureView(
                    failure,
                    FailureActions(
                        viewModel::refresh,
                        onGrant = viewModel::grantAccess,
                        onBack = onClose,
                        onTap = viewModel::tap,
                        onAskAdmin = { viewModel.tap(AnalyticsButton.SHARE_PERMISSION_REQUEST, details = it.details) },
                    ),
                    Modifier.padding(padding),
                )

                state.days == null -> StackSkeletonRows(Modifier.padding(padding))

                else -> LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = Spacing.xl)) {
                    versions.byDay().forEach { day ->
                        item(key = "day.${day.day}", contentType = "header") { StackSectionHeader(dayTitle(day.day)) }
                        stackGroup(day.versions, key = VersionItem::number) { version, position ->
                            VersionRow(version, {
                                viewModel.tap(AnalyticsButton.CHOOSE_VERSION)
                                onPick(version.number)
                            }, position)
                        }
                    }
                    versionListEnd(state, viewModel::loadMore)
                }
            }
        }
    }
}

internal fun previewVersion(number: String, note: String?, isCurrent: Boolean = false) = VersionItem(
    number,
    note,
    UiText.Plain("Mateus Rocha"),
    serviceEmail = null,
    UiText.of(Res.string.remote_config_history_origin_console),
    Clock.System.now(),
    isCurrent,
    isForced = false,
    isRollback = false,
    rollbackSource = null,
)

private val previewVersions = listOf(
    previewVersion("47", "Enable the shade forecast for iOS", isCurrent = true),
    previewVersion("46", null).copy(author = UiText.of(Res.string.remote_config_history_service_account), origin = UiText.Plain("API")),
    previewVersion("45", "Back to the previous paywall").copy(isRollback = true, rollbackSource = "43"),
    previewVersion("44", "Monthly paywall first").copy(isForced = true),
)

@Composable
private fun PreviewVersions(versions: List<VersionItem>?, picked: List<String>? = null) = PreviewTheme {
    VersionListScreen(
        VersionListState(LoadState(isSyncing = false), versions?.byDay(), picked = picked),
        VersionListActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun VersionsPreview() = PreviewVersions(previewVersions)

@StackScreenPreview
@Composable
private fun CompareModePreview() = PreviewVersions(previewVersions, listOf("44", "47"))

@StackScreenPreview
@Composable
private fun NeverPublishedPreview() = PreviewVersions(emptyList())

@StackScreenPreview
@Composable
private fun OnlyVersionPreview() = PreviewVersions(previewVersions.take(1))
