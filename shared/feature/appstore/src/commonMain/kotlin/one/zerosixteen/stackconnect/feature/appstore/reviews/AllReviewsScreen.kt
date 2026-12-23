package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackMarkedTitle
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.android_no_unreplied
import one.zerosixteen.stackconnect.core.resources.android_unreplied_count
import one.zerosixteen.stackconnect.core.resources.app_store
import one.zerosixteen.stackconnect.core.resources.filter
import one.zerosixteen.stackconnect.core.resources.google_play
import one.zerosixteen.stackconnect.core.resources.google_play_only_shares_reviews_with_a
import one.zerosixteen.stackconnect.core.resources.no_reviews
import one.zerosixteen.stackconnect.core.resources.ratings_reviews
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.reviews_will_appear_after_the_next_sync_884d
import one.zerosixteen.stackconnect.core.resources.search_reviews
import one.zerosixteen.stackconnect.core.resources.see_more
import one.zerosixteen.stackconnect.core.resources.syncing_reviews
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The latest reviews of every app, beside the one that is open when the window is wide. */
@Composable
internal fun AllReviewsPanes(navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedKey, onOpen -> AllReviews(navigator, { onOpen(it.key) }, selectedKey) },
            detail = { key, onBack ->
                val (accountId, appRef, reviewId) = key.split(SEPARATOR)
                key(key) { ScreenScope { ReviewDetail(ReviewRoute(accountId, appRef, reviewId), onBack) } }
            },
        )
    } else {
        AllReviews(navigator, navigator::open)
    }
}

/** One text for the three ids, which a pane can keep. */
private val ReviewRoute.key: String get() = listOf(accountId, appId, reviewId).joinToString(SEPARATOR)

@Composable
private fun AllReviews(navigator: Navigator, onOpen: (ReviewRoute) -> Unit, selectedKey: String? = null) {
    val viewModel = koinViewModel<AllReviewsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        AllReviewsScreen(
            state,
            snackbar,
            AllReviewsActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.REVIEW)
                    onOpen(it)
                },
                onOpenApp = { app ->
                    viewModel.tap(AnalyticsButton.SEE_MORE)
                    navigator.open(if (app.isPlay) GooglePlayAppRoute(app.accountId, app.ref) else AppStoreAppRoute(app.accountId, app.ref))
                },
                onFilter = viewModel::filter,
                onRefresh = viewModel::refresh,
            ),
            selectedKey = selectedKey,
        )
    }
}

@Immutable
internal class AllReviewsActions(
    val onBack: () -> Unit = {},
    val onOpen: (ReviewRoute) -> Unit = {},
    val onOpenApp: (ReviewApp) -> Unit = {},
    val onFilter: (ReviewFilter) -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun AllReviewsScreen(
    state: AllReviewsState,
    snackbar: StackSnackbarState,
    actions: AllReviewsActions,
    modifier: Modifier = Modifier,
    selectedKey: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.ratings_reviews),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_reviews).takeIf { state.isRefreshing && !state.isLoading },
) { padding ->
    StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            !state.hasReviews -> StackEmptyState(
                stringResource(Res.string.no_reviews),
                Modifier.padding(padding),
                stringResource(Res.string.reviews_will_appear_after_the_next_sync_884d),
                StackIcons.StarFilled,
            )

            else -> GroupList(state, actions, selectedKey, padding)
        }
    }
}

@Composable
private fun GroupList(state: AllReviewsState, actions: AllReviewsActions, selectedKey: String?, padding: PaddingValues) {
    // A sticky header stops at the padding of the list: the bar gets its own.
    val top = padding.calculateTopPadding()
    LazyColumn(Modifier.fillMaxSize().padding(top = top), contentPadding = padding.withExtra(top = -top, bottom = Spacing.xl)) {
        item(key = "search") { AllReviewsSearch(state.groups, actions.onOpen) }
        item(key = "filter") { Filters(state, actions.onFilter) }
        if (state.groups.isEmpty()) {
            item(key = "empty") {
                StackMessageCard(
                    stringResource(
                        if (state.filter == ReviewFilter.UNREPLIED) Res.string.android_no_unreplied else Res.string.no_reviews,
                    ),
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                    icon = StackIcons.FilterList,
                )
            }
        }
        state.groups.forEach { group ->
            val app = "${group.app.accountId}/${group.app.ref}"
            stickyHeader(key = app) { AppHeader(group.app) { actions.onOpenApp(group.app) } }
            stackGroup(group.reviews, key = { "$app/${it.id}" }) { review, position ->
                val route = group.route(review)
                ReviewRow(
                    review,
                    { actions.onOpen(route) },
                    position = position,
                    isSelected = selectedKey?.let { it == route.key },
                    lines = 2,
                )
            }
            if (group.app.isPlay) {
                item(key = "$app/note") { StackSectionFooter(stringResource(Res.string.google_play_only_shares_reviews_with_a)) }
            }
        }
    }
}

private fun AppReviewGroup.route(review: CustomerReviewModel) = ReviewRoute(app.accountId, app.ref, review.id)

@Composable
private fun Filters(state: AllReviewsState, onFilter: (ReviewFilter) -> Unit) {
    val names = state.filters.associateWith {
        when (it) {
            ReviewFilter.ALL -> stringResource(Res.string.all)
            ReviewFilter.APP_STORE -> stringResource(Res.string.app_store)
            ReviewFilter.GOOGLE_PLAY -> stringResource(Res.string.google_play)
            ReviewFilter.UNREPLIED -> stringResource(Res.string.android_unreplied_count, state.unreplied.formatted())
        }
    }
    val label = stringResource(Res.string.filter)
    StackFilterChips(
        state.filters,
        state.filter,
        { names.getValue(it) },
        onFilter,
        Modifier.padding(vertical = Spacing.s).semantics { contentDescription = label },
    )
}

@Composable
private fun AppHeader(app: ReviewApp, onOpen: () -> Unit) {
    val block = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = screenMargin(), vertical = Spacing.xs)
    val more = stringResource(Res.string.see_more)
    val button = @Composable {
        StackButton(more, onOpen, Modifier.semantics { contentDescription = "$more, ${app.name}" }, ButtonEmphasis.TEXT)
    }
    // Beside the button, large text leaves three letters of the name.
    if (isLargeText) {
        Column(block) {
            AppName(app)
            button()
        }
    } else {
        Row(block, Arrangement.spacedBy(Spacing.m), Alignment.CenterVertically) {
            AppName(app, Modifier.weight(1f))
            button()
        }
    }
}

@Composable
private fun AppName(app: ReviewApp, modifier: Modifier = Modifier) =
    Row(modifier, Arrangement.spacedBy(Spacing.m), Alignment.CenterVertically) {
        StackAppIcon(app.iconUrl, size = 24.dp)
        StackMarkedTitle(
            title = {
                Text(
                    app.name,
                    it.semantics { heading() },
                    maxLines = if (isLargeText) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
            },
        ) { StackPlatformIcon(if (app.isPlay) PlatformGlyph.ANDROID else PlatformGlyph.APPLE) }
    }

@Composable
private fun AllReviewsSearch(groups: List<AppReviewGroup>, onOpen: (ReviewRoute) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_reviews), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val all = groups.flatMap { group -> group.reviews.map { group to it } }
        val found = StackSearch.filter(all, text) { (group, review) -> review.words() + group.app.name }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { (group, review) -> group.route(review).key }) { (group, review) ->
                    Column {
                        ReviewRow(review, {
                            close()
                            onOpen(group.route(review))
                        }, lines = 2, below = { Text(group.app.name) })
                    }
                }
            }
        }
    }
}

private const val SEPARATOR = "\n"

private val previewGroups = listOf(
    AppReviewGroup(ReviewApp("a", "1", "Trailhead", null, isPlay = false), previewReviews),
    AppReviewGroup(ReviewApp("b", "app.example.ledger", "Ledger", null, isPlay = true), previewReviews.take(1)),
)

@Composable
private fun PreviewAllReviews(
    state: AllReviewsState,
) = PreviewTheme { AllReviewsScreen(state, rememberStackSnackbarState(), AllReviewsActions()) }

@StackScreenPreview
@Composable
private fun AllReviewsPreview() = PreviewAllReviews(
    AllReviewsState(isLoading = false, filters = ReviewFilter.entries, unreplied = 2, groups = previewGroups, hasReviews = true),
)

@StackScreenPreview
@Composable
private fun NoReviewsPreview() = PreviewAllReviews(AllReviewsState(isLoading = false))
