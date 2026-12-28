package one.zerosixteen.stackconnect.feature.appstore.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.glyph
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add_an_api_key
import one.zerosixteen.stackconnect.core.resources.analytics_needs_an_app_store_connect_api
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.app_store
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.create_platform
import one.zerosixteen.stackconnect.core.resources.general
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.one_or_more_builds_were_rejected_by_app
import one.zerosixteen.stackconnect.core.resources.open_resolution_center
import one.zerosixteen.stackconnect.core.resources.pending_developer_release
import one.zerosixteen.stackconnect.core.resources.phased_release_of_7_days
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.see_all
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.testflight
import one.zerosixteen.stackconnect.core.resources.the_item_wasnt_found_it_may_have_been
import one.zerosixteen.stackconnect.core.resources.unresolved_issues
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.icon
import one.zerosixteen.stackconnect.feature.appstore.submit.shortTitle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal class AppDetailActions(
    /** `null` beside the list of apps. */
    val onBack: (() -> Unit)? = {},
    val onOpen: (AppEntry) -> Unit = {},
    val onOpenVersion: (AppStoreVersionModel) -> Unit = {},
    val onSeeAll: (AppPlatform) -> Unit = {},
    val onAct: (VersionAction, AppStoreVersionModel) -> Unit = { _, _ -> },
    val onCreateVersion: () -> Unit = {},
    val onTogglePin: () -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    /** `null`: this copy of the app has no push alerts, and no sales either, which come with them. */
    val onOpenPush: (() -> Unit)? = {},
    val onOpenResolutionCenter: () -> Unit = {},
    val onAddKey: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun AppDetailScreen(
    state: AppDetailState,
    actions: AppDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isActing: Boolean = false,
) = StackScaffold(
    fillsWidth = true,
    topBar = { AppBar(state, actions, it) },
    modifier = modifier,
    kind = ScreenKind.TOP_LEVEL,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isRefreshing || isActing },
) { padding ->
    when {
        state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

        state.isGone -> StackErrorState(stringResource(Res.string.the_item_wasnt_found_it_may_have_been), Modifier.padding(padding))

        else -> StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(bottom = Spacing.xl),
            ) {
                if (maxWidth >= TWO_COLUMNS) {
                    Row {
                        Column(Modifier.weight(1f)) {
                            AboutSections(state, actions)
                            TestFlightSection(actions)
                        }
                        Column(Modifier.weight(1f)) { StoreSections(state, actions) }
                    }
                } else {
                    Column {
                        AboutSections(state, actions)
                        StoreSections(state, actions)
                        TestFlightSection(actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBar(state: AppDetailState, actions: AppDetailActions, behavior: TopAppBarScrollBehavior) = StackLargeTopAppBar(
    state.name,
    behavior,
    onBack = actions.onBack,
    actions = listOf(
        StackAction(
            stringResource(if (state.isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
            if (state.isPinned) StackIcons.KeepFilled else StackIcons.Keep,
            onClick = actions.onTogglePin,
        ),
    ).takeIf { !state.isLoading && !state.isGone }.orEmpty(),
    menu = listOf(
        listOfNotNull(
            StackAction(stringResource(Res.string.create_platform), StackIcons.Add, onClick = actions.onCreateVersion)
                .takeIf { state.canCreateVersion },
            actions.onOpenPush?.let { StackAction(stringResource(Res.string.push), StackIcons.NotificationsFilled, onClick = it) },
            StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh),
        ),
        listOf(
            StackAction(
                stringResource(if (state.isHidden) Res.string.hide_item_action_show else Res.string.hide_item_action_hide),
                if (state.isHidden) StackIcons.Visibility else StackIcons.VisibilityOff,
                onClick = actions.onToggleHidden,
            ),
        ),
    ).takeIf { !state.isLoading && !state.isGone }.orEmpty(),
)

@Composable
private fun AboutSections(state: AppDetailState, actions: AppDetailActions) {
    Row(
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackAppIcon(state.iconUrl, size = HEADER_ICON)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            SelectionContainer { Text(state.identifier, style = MaterialTheme.typography.bodyMedium) }
            if (state.platforms.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    state.platforms.forEach { StackPlatformIcon(it.platform.glyph, size = Sizes.iconSmall) }
                }
            }
        }
    }
    if (state.hasRejection) {
        StackMessageCard(
            stringResource(Res.string.one_or_more_builds_were_rejected_by_app),
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            tone = StatusTone.WARNING,
        ) {
            StackExternalLink(stringResource(Res.string.open_resolution_center), actions.onOpenResolutionCenter)
        }
    }
    state.platforms.forEach { PlatformSection(it, showsIcon = state.platforms.size > 1, actions) }
}

@Composable
private fun PlatformSection(section: PlatformVersions, showsIcon: Boolean, actions: AppDetailActions) {
    val name = Platforms.name(section.platform.raw).asString()
    StackSectionHeader(name) {
        if (showsIcon) StackAppIcon(section.iconUrl, size = Sizes.icon) else StackPlatformIcon(section.platform.glyph, isDecorative = true)
    }
    val count = section.versions.size + 1
    section.versions.forEachIndexed { index, row -> VersionItem(row, RowPosition(index, count), actions) }
    StackListRow(
        stringResource(Res.string.see_all),
        onClick = { actions.onSeeAll(section.platform) },
        position = RowPosition(count - 1, count),
    )
}

@Composable
private fun VersionItem(row: VersionRow, position: RowPosition, actions: AppDetailActions) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menu = row.actions.map { action ->
        StackAction(
            stringResource(action.shortTitle),
            action.icon,
            isDestructive = action.isDestructive,
        ) { actions.onAct(action, row.version) }
    }
    Box {
        StackRow(
            action = RowAction.Click { actions.onOpenVersion(row.version) },
            position = position,
            trailing = if (menu.isEmpty()) null else ({ StackOverflowMenu(listOf(menu)) }),
            supporting = row.line?.let { { StackStatusLine(it.text.asString(), it.tone) } },
            onLongClick = if (menu.isEmpty()) null else ({ isMenuOpen = true }),
            onLongClickLabel = stringResource(Res.string.android_more_options),
            name = row.name,
        ) { Text(row.name) }
        Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
            StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(menu))
        }
    }
}

@Composable
private fun StoreSections(state: AppDetailState, actions: AppDetailActions) {
    EntrySection(
        Res.string.general,
        listOf(AppEntry.INFORMATION, AppEntry.SUBMISSIONS, AppEntry.HISTORY),
        actions,
        hasIssues = state.hasUnresolvedIssues,
    )
    EntrySection(
        Res.string.app_store,
        listOfNotNull(
            AppEntry.PRIVACY,
            AppEntry.ACCESSIBILITY,
            AppEntry.REVIEWS,
            AppEntry.ANALYTICS,
            AppEntry.REVENUE.takeIf { state.showsRevenue && actions.onOpenPush != null },
            AppEntry.OFFER_CODES.takeIf { state.showsOfferCodes },
        ),
        actions,
        disabled = AppEntry.ANALYTICS.takeIf { state.analyticsDenial != null },
    )
    state.analyticsDenial?.let {
        StackSectionFooter(it.asString())
        StackButton(
            stringResource(Res.string.add_an_api_key),
            actions.onAddKey,
            Modifier.padding(horizontal = screenMargin()),
            ButtonEmphasis.TEXT,
        )
    }
}

@Composable
private fun TestFlightSection(actions: AppDetailActions) =
    EntrySection(Res.string.testflight, listOf(AppEntry.TEST_FLIGHT), actions)

@Composable
private fun EntrySection(
    title: StringResource,
    entries: List<AppEntry>,
    actions: AppDetailActions,
    hasIssues: Boolean = false,
    disabled: AppEntry? = null,
) {
    StackSectionHeader(stringResource(title))
    entries.forEachIndexed { index, entry ->
        StackListRow(
            stringResource(entry.title),
            leading = { StackIcon(entry.icon, contentDescription = null) },
            trailing = if (hasIssues && entry == AppEntry.SUBMISSIONS) {
                { StackIcon(StackIcons.ErrorFilled, stringResource(Res.string.unresolved_issues), tint = MaterialTheme.colorScheme.error) }
            } else {
                null
            },
            onClick = { actions.onOpen(entry) },
            enabled = entry != disabled,
            position = RowPosition(index, entries.size),
        )
    }
}

private val AppEntry.icon: DrawableResource
    get() = when (this) {
        AppEntry.INFORMATION -> StackIcons.Info
        AppEntry.SUBMISSIONS -> StackIcons.Send
        AppEntry.HISTORY -> StackIcons.History
        AppEntry.PRIVACY -> StackIcons.PrivacyTipFilled
        AppEntry.ACCESSIBILITY -> StackIcons.AccessibilityNew
        AppEntry.REVIEWS -> StackIcons.Star
        AppEntry.ANALYTICS -> StackIcons.BarChartFilled
        AppEntry.REVENUE -> StackIcons.MonetizationOnFilled
        AppEntry.TEST_FLIGHT -> StackIcons.Flight
        AppEntry.OFFER_CODES -> StackIcons.RedeemFilled
    }

private val HEADER_ICON = 64.dp

/** Of the pane, not of the window. */
private val TWO_COLUMNS = 640.dp

// Previews

private fun previewVersion(id: String, name: String, state: AppStoreState) =
    AppStoreVersionModel(id, AppPlatform.IOS, state, versionString = name, appId = "1")

internal val previewDetail = AppDetailState(
    isLoading = false,
    name = "Trailhead",
    identifier = "com.northwind.trailhead",
    platforms = listOf(
        PlatformVersions(
            AppPlatform.IOS,
            null,
            listOf(
                VersionRow(
                    previewVersion("2", "4.3.0", AppStoreState.PENDING_DEVELOPER_RELEASE),
                    StateLine(UiText.of(Res.string.pending_developer_release), StatusTone.WARNING),
                    listOf(VersionAction.RELEASE, VersionAction.REJECT),
                ),
                VersionRow(
                    previewVersion("1", "4.2.0", AppStoreState.READY_FOR_SALE),
                    StateLine(UiText.of(Res.string.phased_release_of_7_days, 3), StatusTone.SUCCESS),
                ),
            ),
        ),
    ),
    canCreateVersion = true,
    showsRevenue = true,
)

@Composable
private fun PreviewDetail(state: AppDetailState) = PreviewTheme { AppDetailScreen(state, AppDetailActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun AppDetailPreview() = PreviewDetail(previewDetail)

@StackScreenPreview
@Composable
private fun AppDetailIssuesPreview() = PreviewDetail(
    previewDetail.copy(
        hasRejection = true,
        hasUnresolvedIssues = true,
        analyticsDenial = UiText.of(Res.string.analytics_needs_an_app_store_connect_api),
        isRefreshing = true,
    ),
)

@StackScreenPreview
@Composable
private fun GoneAppPreview() = PreviewDetail(AppDetailState(isLoading = false, isGone = true))
