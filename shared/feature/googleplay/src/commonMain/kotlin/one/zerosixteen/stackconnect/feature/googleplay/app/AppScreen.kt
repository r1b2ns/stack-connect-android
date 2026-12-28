package one.zerosixteen.stackconnect.feature.googleplay.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.navigation.AppPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AppReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayTracksRoute
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_default_language
import one.zerosixteen.stackconnect.core.resources.android_play_app_not_found
import one.zerosixteen.stackconnect.core.resources.android_play_releases_hint
import one.zerosixteen.stackconnect.core.resources.app_details
import one.zerosixteen.stackconnect.core.resources.app_unavailable
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.content_rating_category_data_safety
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.new_release
import one.zerosixteen.stackconnect.core.resources.only_in_play_console
import one.zerosixteen.stackconnect.core.resources.open_play_console
import one.zerosixteen.stackconnect.core.resources.opening_all_tracks_or_a_release_briefly
import one.zerosixteen.stackconnect.core.resources.opening_these_sections_briefly_opens_a
import one.zerosixteen.stackconnect.core.resources.opening_these_sections_briefly_opens_a_4bf4
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.push_notifications
import one.zerosixteen.stackconnect.core.resources.quality
import one.zerosixteen.stackconnect.core.resources.ratings_reviews
import one.zerosixteen.stackconnect.core.resources.releases_1a6f
import one.zerosixteen.stackconnect.core.resources.revenue
import one.zerosixteen.stackconnect.core.resources.see_all_tracks
import one.zerosixteen.stackconnect.core.resources.store_listings
import one.zerosixteen.stackconnect.core.resources.store_presence
import one.zerosixteen.stackconnect.core.resources.this_app_isnt_included_in_the_apps
import one.zerosixteen.stackconnect.core.resources.tracks_releases
import one.zerosixteen.stackconnect.feature.googleplay.AppInfoRoute
import one.zerosixteen.stackconnect.feature.googleplay.StoreListingsRoute
import one.zerosixteen.stackconnect.feature.googleplay.common.MenuRow
import one.zerosixteen.stackconnect.feature.googleplay.common.PLAY_CONSOLE
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.common.RolloutProgress
import one.zerosixteen.stackconnect.feature.googleplay.common.button
import one.zerosixteen.stackconnect.feature.googleplay.common.icon
import one.zerosixteen.stackconnect.feature.googleplay.common.rememberPageOpener
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.list.AppRow
import one.zerosixteen.stackconnect.feature.googleplay.list.previewApps
import one.zerosixteen.stackconnect.feature.googleplay.tracks.ReleaseRow
import one.zerosixteen.stackconnect.feature.googleplay.tracks.trackBlocks
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWrites
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteRequest
import one.zerosixteen.stackconnect.feature.googleplay.writes.previewRollout
import one.zerosixteen.stackconnect.feature.googleplay.writes.rememberReleaseWriteHost
import one.zerosixteen.stackconnect.feature.googleplay.writes.request
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` beside the list of apps. */
@Composable
internal fun App(accountId: String, packageName: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<AppViewModel> { parametersOf(accountId, packageName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val writes = rememberReleaseWriteHost()
    val copy = rememberCopy()
    val openPage = rememberPageOpener(snackbar)
    val tracks = GooglePlayTracksRoute(accountId, packageName)
    FeatureScreen(viewModel, snackbar) {
        AppScreen(
            state,
            snackbar,
            AppActions(
                onBack = onBack,
                onCopyPackage = {
                    viewModel.tap(AnalyticsButton.COPY)
                    copy(packageName)
                },
                onTogglePin = viewModel::togglePin,
                onToggleHidden = viewModel::toggleHidden,
                onOpenPush = {
                    viewModel.tap(AnalyticsButton.APP_PUSH)
                    navigator.open(AppPushSettingsRoute(accountId, packageName))
                }.takeIf { LocalHasPush.current },
                onOpen = { section ->
                    viewModel.open(section) {
                        navigator.open(
                            when (section) {
                                AppSection.TRACKS -> tracks
                                AppSection.LISTINGS -> StoreListingsRoute(accountId, packageName)
                                AppSection.DETAILS -> AppInfoRoute(accountId, packageName)
                                AppSection.REVIEWS -> AppReviewsRoute(accountId, packageName)
                                AppSection.REVENUE -> RevenueRoute(accountId, packageName)
                            },
                        )
                    }
                },
                onOpenRelease = { track, release ->
                    viewModel.tap(AnalyticsButton.RELEASE)
                    navigator.open(
                        release.known?.let { GooglePlayReleaseRoute.of(accountId, packageName, track, it.release.versionCodes) } ?: tracks,
                    )
                },
                onAction = { row, action ->
                    viewModel.tap(action.button)
                    writes.open(action.request(row.track, row.release))
                },
                onNewRelease = {
                    viewModel.tap(AnalyticsButton.NEW_RELEASE)
                    writes.open(WriteRequest.NewRelease())
                },
                onOpenConsole = {
                    viewModel.tap(AnalyticsButton.OPEN_PLAY_CONSOLE)
                    openPage(PLAY_CONSOLE)
                },
            ),
        )
        ReleaseWrites(accountId, packageName, writes, viewModel::announce)
    }
}

internal class AppActions(
    val onBack: (() -> Unit)? = {},
    val onCopyPackage: () -> Unit = {},
    val onTogglePin: () -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    /** `null`: this copy of the app has no push alerts, and no sales either, which come with them. */
    val onOpenPush: (() -> Unit)? = {},
    val onOpen: (AppSection) -> Unit = {},
    val onOpenRelease: (track: String, AppRelease) -> Unit = { _, _ -> },
    val onAction: (ReleaseRow, GooglePlayReleaseAction) -> Unit = { _, _ -> },
    val onNewRelease: () -> Unit = {},
    val onOpenConsole: () -> Unit = {},
)

@Composable
internal fun AppScreen(state: AppState, snackbar: StackSnackbarState, actions: AppActions) {
    val list = rememberLazyListState()
    val isUsable = state.app != null && !state.isOutOfScope
    StackScaffold(
        topBar = { AppBar(state, isUsable, actions, it) },
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        floatingActionButton = {
            if (isUsable && state.canAdd) {
                val isExtended by remember { derivedStateOf { list.firstVisibleItemIndex == 0 } }
                StackFab(stringResource(Res.string.new_release), StackIcons.Add, actions.onNewRelease, isExtended = isExtended)
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.isOutOfScope -> StackEmptyState(
                stringResource(Res.string.app_unavailable),
                Modifier.padding(padding),
                stringResource(Res.string.this_app_isnt_included_in_the_apps),
                StackIcons.Lock,
            )

            state.app == null -> StackErrorState(stringResource(Res.string.android_play_app_not_found), Modifier.padding(padding))

            else -> LazyColumn(
                Modifier.fillMaxSize(),
                list,
                padding.withExtra(bottom = if (state.canAdd) FAB_SPACE else Spacing.xl),
            ) { sections(state, state.app, actions) }
        }
    }
}

/** The last row scrolls above the button. */
private val FAB_SPACE = 88.dp

@Composable
private fun AppBar(state: AppState, isUsable: Boolean, actions: AppActions, behavior: TopAppBarScrollBehavior) {
    val isPinned = state.app?.isPinned == true
    StackLargeTopAppBar(
        state.app?.name.orEmpty(),
        behavior,
        onBack = actions.onBack,
        actions = listOf(
            StackAction(
                stringResource(if (isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
                if (isPinned) StackIcons.KeepFilled else StackIcons.Keep,
                onClick = actions.onTogglePin,
            ),
        ).takeIf { isUsable }.orEmpty(),
        menu = listOf(
            listOfNotNull(
                actions.onOpenPush?.let {
                    StackAction(stringResource(Res.string.push_notifications), StackIcons.NotificationsFilled, onClick = it)
                },
            ),
            listOf(
                StackAction(
                    stringResource(if (state.isHidden) Res.string.hide_item_action_show else Res.string.hide_item_action_hide),
                    if (state.isHidden) StackIcons.Visibility else StackIcons.VisibilityOff,
                    onClick = actions.onToggleHidden,
                ),
            ),
        ).takeIf { isUsable }.orEmpty(),
    )
}

private fun LazyListScope.sections(state: AppState, app: AppRow, actions: AppActions) {
    item(key = "header") { Header(state, app, actions.onCopyPackage) }
    if (state.tracks.isEmpty()) {
        item(key = "tracks") {
            StackSectionHeader(stringResource(Res.string.releases_1a6f))
            SectionRow(AppSection.TRACKS, RowPosition(0, 1), actions.onOpen)
        }
    }
    state.tracks.forEach { track ->
        item(key = "track ${track.track}", contentType = "header") { StackSectionHeader(track.kind.title.asString()) }
        stackGroup(track.releases, key = { "${track.track} ${it.summary.key}" }) { release, position ->
            ReleaseItem(track.track, release, position, actions)
        }
    }
    item(key = "all tracks") {
        if (state.tracks.isNotEmpty()) {
            StackButton(
                stringResource(Res.string.see_all_tracks),
                { actions.onOpen(AppSection.TRACKS) },
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.xs),
                emphasis = ButtonEmphasis.TEXT,
            )
        }
        StackSectionFooter(
            stringResource(if (state.canAct) Res.string.android_play_releases_hint else Res.string.opening_all_tracks_or_a_release_briefly),
        )
    }
    item(key = "presence") {
        StackSectionHeader(stringResource(Res.string.store_presence))
        SectionRow(AppSection.LISTINGS, RowPosition(0, 2), actions.onOpen)
        SectionRow(AppSection.DETAILS, RowPosition(1, 2), actions.onOpen)
        val warning = if (state.isGoogleLogin) {
            Res.string.opening_these_sections_briefly_opens_a
        } else {
            Res.string.opening_these_sections_briefly_opens_a_4bf4
        }
        StackSectionFooter(stringResource(warning))
    }
    item(key = "quality") {
        StackSectionHeader(stringResource(Res.string.quality))
        val rows = listOfNotNull(AppSection.REVIEWS, AppSection.REVENUE.takeIf { actions.onOpenPush != null })
        rows.forEachIndexed { index, section -> SectionRow(section, RowPosition(index, rows.size), actions.onOpen) }
    }
    item(key = "console") {
        StackSectionHeader(stringResource(Res.string.only_in_play_console))
        StackListRow(
            stringResource(Res.string.open_play_console),
            leading = { StackIcon(StackIcons.OpenInNew, contentDescription = null) },
            onClick = actions.onOpenConsole,
            position = RowPosition(0, 1),
        )
        StackSectionFooter(stringResource(Res.string.content_rating_category_data_safety))
    }
}

@Composable
private fun Header(state: AppState, app: AppRow, onCopyPackage: () -> Unit) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    // Next to a large text there is no room for the icon.
    if (isLargeText) StackAppIcon(app.iconUrl, size = HEADER_ICON)
    HeaderTexts(state, app, onCopyPackage)
}

@Composable
private fun HeaderTexts(state: AppState, app: AppRow, onCopyPackage: () -> Unit) = Row(
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (!isLargeText) StackAppIcon(app.iconUrl, size = HEADER_ICON)
    Column(Modifier.weight(1f)) {
        Text(app.packageName, style = MaterialTheme.typography.bodyMedium.monospace())
        state.defaultLanguage?.let { language ->
            Text(
                stringResource(Res.string.android_default_language, languageName(language)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    StackCopyButton(onCopyPackage)
}

@Composable
private fun ReleaseItem(track: String, release: AppRelease, position: RowPosition, actions: AppActions) {
    val known = release.known
    val menu = known?.actions.orEmpty().map { action ->
        StackAction(action.title.asString(), action.icon) { known?.let { actions.onAction(it, action) } }
    }
    MenuRow(
        release.title.asString(),
        listOf(menu),
        position = position,
        action = RowAction.Click { actions.onOpenRelease(track, release) },
        badge = known
            ?.release
            ?.status
            ?.label
            ?.let { label -> { StackStatusLabel(label.text.asString(), label.tone) } },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                val state = release.summary.lifecycleState.label
                StackStatusLine(state.text.asString(), state.tone)
                Text(versionCodes(release.summary.versionCodes).asString())
                known?.let { RolloutProgress(it.release) }
            }
        },
    )
}

@Composable
private fun SectionRow(section: AppSection, position: RowPosition, onOpen: (AppSection) -> Unit) {
    val (title, icon) = when (section) {
        AppSection.TRACKS -> Res.string.tracks_releases to StackIcons.Package2
        AppSection.LISTINGS -> Res.string.store_listings to StackIcons.Language
        AppSection.DETAILS -> Res.string.app_details to StackIcons.Info
        AppSection.REVIEWS -> Res.string.ratings_reviews to StackIcons.Star
        AppSection.REVENUE -> Res.string.revenue to StackIcons.MonetizationOnFilled
    }
    StackListRow(
        stringResource(title),
        leading = { StackIcon(icon, contentDescription = null) },
        onClick = { onOpen(section) },
        position = position,
    )
}

private val HEADER_ICON = 64.dp

// Previews

private val previewSummaries = listOf(
    GooglePlayReleaseSummaryModel("production", "4.2.0 (4210)", GooglePlayReleaseLifecycleState.Published, listOf("4210")),
    GooglePlayReleaseSummaryModel("beta", "4.3.0-beta2 (4302)", GooglePlayReleaseLifecycleState.InReview, listOf("4302")),
)

private val previewApp = AppState(
    isLoading = false,
    app = previewApps.first(),
    defaultLanguage = "en-US",
    tracks = appTracks(
        previewSummaries,
        trackBlocks(
            listOf(GooglePlayTrackModel("production", listOf(previewRollout))),
            previewSummaries,
            ReleaseRights(canEdit = true, canAdd = true),
        ),
    ),
    canAdd = true,
    canAct = true,
)

@Composable
private fun PreviewApp(state: AppState) = PreviewTheme { AppScreen(state, rememberStackSnackbarState(), AppActions()) }

@StackScreenPreview
@Composable
private fun AppPreview() = PreviewApp(previewApp)

@StackScreenPreview
@Composable
private fun AppWithoutReleasesPreview() = PreviewApp(previewApp.copy(tracks = emptyList(), canAdd = false, canAct = false))

@StackScreenPreview
@Composable
private fun AppOutOfScopePreview() = PreviewApp(previewApp.copy(isOutOfScope = true))
