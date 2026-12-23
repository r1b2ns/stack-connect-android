package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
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
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppRatingSummary
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.providers.reviews.ReviewSort
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.android_ratings_count
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.delete_reply
import one.zerosixteen.stackconnect.core.resources.filter_by_rating
import one.zerosixteen.stackconnect.core.resources.load_more_reviews
import one.zerosixteen.stackconnect.core.resources.no_customer_reviews_found_for_this_app
import one.zerosixteen.stackconnect.core.resources.no_reviews
import one.zerosixteen.stackconnect.core.resources.no_reviews_in_the_pages_loaded_so_far
import one.zerosixteen.stackconnect.core.resources.ratings_reviews
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.reply
import one.zerosixteen.stackconnect.core.resources.reviews_dc58
import one.zerosixteen.stackconnect.core.resources.search_reviews
import one.zerosixteen.stackconnect.core.resources.show_all_ratings
import one.zerosixteen.stackconnect.core.resources.sort_reviews
import one.zerosixteen.stackconnect.core.resources.syncing_reviews
import one.zerosixteen.stackconnect.core.resources.today_review_stars
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import one.zerosixteen.stackconnect.feature.appstore.common.countryName
import one.zerosixteen.stackconnect.feature.appstore.common.formatted
import one.zerosixteen.stackconnect.feature.appstore.common.rememberTextSharer
import one.zerosixteen.stackconnect.feature.appstore.common.withOneDecimal
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt
import kotlin.time.Instant

/** The reviews of an app, beside the one that is open when the window is wide. */
@Composable
internal fun AppReviewsPanes(accountId: String, appRef: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> AppReviews(accountId, appRef, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { ReviewDetail(ReviewRoute(accountId, appRef, id), onBack) } } },
        )
    } else {
        AppReviews(accountId, appRef, navigator, onOpen = { navigator.open(ReviewRoute(accountId, appRef, it)) })
    }
}

@Composable
private fun AppReviews(accountId: String, appRef: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<AppReviewsViewModel> { parametersOf(accountId, appRef) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val failure by viewModel.replyFailure.collectAsStateWithLifecycle()
    var replyingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingFrom by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        AppReviewsScreen(
            state,
            snackbar,
            AppReviewsActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.REVIEW)
                    onOpen(it)
                },
                onReply = {
                    viewModel.tap(AnalyticsButton.REPLY)
                    viewModel.startReply()
                    replyingTo = it.id
                },
                onDeleteReply = {
                    viewModel.tap(AnalyticsButton.DELETE)
                    deletingFrom = it.id
                },
                onSort = viewModel::sort,
                onFilter = viewModel::filter,
                onShowAll = {
                    viewModel.tap(AnalyticsButton.SHOW_ALL_RATINGS)
                    viewModel.filter(null)
                },
                onEndReached = viewModel::loadMore,
                onLoadMore = {
                    viewModel.tap(AnalyticsButton.LOAD_MORE)
                    viewModel.loadMore()
                },
                onRefresh = viewModel::refresh,
            ),
            selectedId = selectedId,
            isWriting = isWriting,
        )
        state.reviews.firstOrNull { it.id == replyingTo }?.let { review ->
            TrackedScreen(AnalyticsScreen.REVIEW_REPLY) {
                ReplyDialog(
                    review,
                    state.access,
                    rememberReplyDraft(review),
                    failure,
                    isWriting,
                    { text -> viewModel.reply(review, text) { replyingTo = null } },
                ) {
                    viewModel.tap(AnalyticsButton.CANCEL, AnalyticsScreen.REVIEW_REPLY)
                    replyingTo = null
                }
            }
        }
        state.reviews.firstOrNull { it.id == deletingFrom }?.let { review ->
            DeleteReplyDialog({
                deletingFrom = null
                viewModel.deleteReply(review)
            }) {
                viewModel.tap(AnalyticsButton.CANCEL)
                deletingFrom = null
            }
        }
    }
}

@Immutable
internal class AppReviewsActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onReply: (CustomerReviewModel) -> Unit = {},
    val onDeleteReply: (CustomerReviewModel) -> Unit = {},
    val onSort: (ReviewSort) -> Unit = {},
    val onFilter: (Int?) -> Unit = {},
    val onShowAll: () -> Unit = {},
    val onEndReached: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
internal fun AppReviewsScreen(
    state: AppReviewsState,
    snackbar: StackSnackbarState,
    actions: AppReviewsActions,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    isWriting: Boolean = false,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.ratings_reviews),
            subtitle = state.access.app?.name,
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_reviews).takeIf { isWriting || (state.isRefreshing && !state.isLoading) },
) { padding ->
    StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
        val isUnfiltered = state.query.rating == null
        when {
            state.isLoading && isUnfiltered -> StackSkeletonRows(Modifier.padding(padding))

            state.error != null && isUnfiltered -> ReviewsError(state.error.asString(), Modifier.padding(padding), actions.onRefresh)

            state.reviews.isEmpty() && isUnfiltered && !state.hasMore -> StackEmptyState(
                stringResource(Res.string.no_reviews),
                Modifier.padding(padding),
                listOfNotNull(
                    stringResource(Res.string.no_customer_reviews_found_for_this_app),
                    state.access.traits
                        ?.listNote
                        ?.asString(),
                ).joinToString("\n\n"),
                StackIcons.StarFilled,
            )

            else -> ReviewList(state, actions, selectedId, padding)
        }
    }
}

@Composable
private fun ReviewsError(message: String, modifier: Modifier, onRetry: () -> Unit) {
    val share = rememberTextSharer()
    val subject = stringResource(Res.string.ratings_reviews)
    val tracker = LocalAnalyticsTracker.current
    StackErrorState(message, modifier, onRetry, onShare = {
        tracker?.track(AnalyticsEvent.buttonTap(AnalyticsButton.SHARE_ERROR, AnalyticsScreen.RATINGS_REVIEWS))
        share(message, subject)
    })
}

@Composable
private fun ReviewList(state: AppReviewsState, actions: AppReviewsActions, selectedId: String?, padding: PaddingValues) {
    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") { ReviewSearch(state.reviews, actions.onOpen) }
        state.rating?.takeIf { it.average != null }?.let { item(key = "summary") { RatingCard(it) } }
        item(key = "filter") { RatingFilter(state.query.rating, actions.onFilter) }
        state.access.traits
            ?.listNote
            ?.let { item(key = "note") { StackSectionFooter(it.asString()) } }
        item(key = "title") {
            val sorts = state.access.traits
                ?.sorts
                .orEmpty()
            StackSectionHeader(
                stringResource(Res.string.reviews_dc58, state.reviews.size),
                action = if (sorts.size > 1) ({ SortButton(sorts, state.query.sort, actions.onSort) }) else null,
            )
        }
        stackGroup(state.reviews, key = { it.id }) { review, position ->
            ReviewItem(review, state.access, actions, position, selectedId?.let { it == review.id })
        }
        item(key = "end") { ListEnd(state, actions) }
    }
    LoadAtTheEnd(list, state, actions.onEndReached)
}

/** Asks for the next page a little before the last row shows. */
@Composable
private fun LoadAtTheEnd(list: LazyListState, state: AppReviewsState, onEndReached: () -> Unit) {
    if (!state.hasMore || state.waitsForUser) return
    val load by rememberUpdatedState(onEndReached)
    LaunchedEffect(list, state.reviews.size) {
        snapshotFlow {
            val info = list.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - AHEAD
        }.first { it }
        load()
    }
}

@Composable
private fun ListEnd(state: AppReviewsState, actions: AppReviewsActions) = Column(
    Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l),
    Arrangement.spacedBy(Spacing.m),
    Alignment.CenterHorizontally,
) {
    val isEmpty = state.reviews.isEmpty()
    when {
        state.isLoading || state.isLoadingMore -> {
            StackLoading()
        }

        state.error != null || state.pageError != null -> {
            val message = (state.error ?: state.pageError)?.asString().orEmpty()
            StackInlineError(message, onRetry = if (state.error != null) actions.onRefresh else actions.onLoadMore)
        }

        isEmpty -> {
            val message =
                if (state.hasMore) Res.string.no_reviews_in_the_pages_loaded_so_far else Res.string.no_customer_reviews_found_for_this_app
            StackMessageCard(
                stringResource(message),
                title = stringResource(Res.string.no_reviews),
            )
        }
    }
    if (state.offersMore) {
        StackButton(stringResource(Res.string.load_more_reviews), actions.onLoadMore, emphasis = ButtonEmphasis.TONAL)
    }
    if (isEmpty && !state.isLoading && state.query.rating != null) {
        StackButton(stringResource(Res.string.show_all_ratings), actions.onShowAll, emphasis = ButtonEmphasis.TEXT)
    }
}

@Composable
private fun RatingCard(rating: AppRatingSummary) {
    val average = rating.average ?: return
    StackCard(Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s)) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(average.withOneDecimal(), style = MaterialTheme.typography.displaySmall)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                RatingStars(average.roundToInt(), size = 20.dp)
                Text(
                    pluralStringResource(Res.plurals.android_ratings_count, rating.ratingCount, rating.ratingCount.formatted()),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun RatingFilter(rating: Int?, onFilter: (Int?) -> Unit) {
    val label = stringResource(Res.string.filter_by_rating)
    val all = stringResource(Res.string.all)
    val names = (1..5).associateWith { pluralStringResource(Res.plurals.today_review_stars, it, it) }
    StackFilterChips(
        listOf(null, 5, 4, 3, 2, 1),
        rating,
        { names[it] ?: all },
        onFilter,
        Modifier.padding(vertical = Spacing.s).semantics { contentDescription = label },
    )
}

@Composable
private fun SortButton(sorts: List<ReviewSort>, selected: ReviewSort, onSort: (ReviewSort) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val label = stringResource(Res.string.sort_reviews)
    val value = selected.title.asString()
    Box {
        StackButton(
            value,
            { isOpen = true },
            Modifier.semantics { contentDescription = "$label, $value" },
            ButtonEmphasis.TEXT,
            icon = StackIcons.SwapVert,
        )
        StackMenu(
            isOpen,
            { isOpen = false },
            listOf(
                sorts.map { sort ->
                    StackAction(sort.title.asString(), isChecked = sort == selected) { onSort(sort) }
                },
            ),
        )
    }
}

@Composable
private fun ReviewItem(
    review: CustomerReviewModel,
    access: ReviewAccess,
    actions: AppReviewsActions,
    position: RowPosition,
    isSelected: Boolean?,
) {
    val hasReply = review.responseBody != null
    val delete = StackAction(stringResource(Res.string.delete_reply), StackIcons.Delete, isDestructive = true) {
        actions.onDeleteReply(review)
    }
    val canDelete = hasReply && access.canDelete && review.responseId != null
    ReviewRow(
        review,
        { actions.onOpen(review.id) },
        position = position,
        isSelected = isSelected,
        trailing = if (canDelete) ({ StackOverflowMenu(listOf(listOf(delete))) }) else null,
        below = if (!hasReply && access.canReply) {
            {
                StackButton(
                    stringResource(Res.string.reply),
                    { actions.onReply(review) },
                    emphasis = ButtonEmphasis.TEXT,
                    icon = StackIcons.Reply,
                )
            }
        } else {
            null
        },
    )
}

/** Only the reviews already loaded. */
@Composable
private fun ReviewSearch(reviews: List<CustomerReviewModel>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_reviews), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(reviews, text, CustomerReviewModel::words)
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { review ->
                    ReviewRow(review, {
                        close()
                        onOpen(review.id)
                    })
                }
            }
        }
    }
}

/** What a search finds a review by. */
internal fun CustomerReviewModel.words(): List<String?> = listOf(title, body, reviewerNickname, responseBody, countryName(territory))

private const val AHEAD = 6

// Previews

@Composable
private fun PreviewReviews(
    state: AppReviewsState,
) = PreviewTheme { AppReviewsScreen(state, rememberStackSnackbarState(), AppReviewsActions()) }

@StackScreenPreview
@Composable
private fun AppReviewsPreview() = PreviewReviews(
    AppReviewsState(
        isLoading = false,
        rating = AppRatingSummary(4.6, 18_240, isComplete = true, Instant.DISTANT_PAST),
        access = ReviewAccess(canReply = true, canDelete = true),
        reviews = previewReviews,
    ),
)

@StackScreenPreview
@Composable
private fun NoFilteredReviewsPreview() =
    PreviewReviews(AppReviewsState(isLoading = false, query = ReviewQuery(rating = 1), hasMore = true, waitsForUser = true))

@StackScreenPreview
@Composable
private fun ReviewsErrorPreview() = PreviewReviews(AppReviewsState(isLoading = false, error = UiText.Plain("The connection was lost.")))
