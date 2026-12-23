package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppRatingSummary
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviews
import one.zerosixteen.stackconnect.core.providers.reviews.ReviewSort
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.sync.data.AppRatingRepository

@Immutable
data class ReviewQuery(
    val sort: ReviewSort = ReviewSort.NEWEST,
    /** From 1 to 5, `null` for all. */
    val rating: Int? = null,
)

@Immutable
data class AppReviewsState(
    val isLoading: Boolean = true,
    val query: ReviewQuery = ReviewQuery(),
    val access: ReviewAccess = ReviewAccess(),
    val rating: AppRatingSummary? = null,
    val reviews: List<CustomerReviewModel> = emptyList(),
    /** Nothing can be shown at all: the account may not see reviews, or it has no answer. */
    val error: UiText? = null,
    /** The next page failed. */
    val pageError: UiText? = null,
    val hasMore: Boolean = false,
    /** Pages came empty or failed: it goes on when the user asks. */
    val waitsForUser: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    /** A failure has its own button. */
    val offersMore: Boolean get() = hasMore && waitsForUser && !isLoadingMore && pageError == null
}

/** The reviews of one app of either store, page by page. What was stored shows until the service answers. */
class AppReviewsViewModel(
    accountId: String,
    appRef: String,
    dependencies: ReviewDependencies,
    private val ratings: AppRatingRepository,
    tracker: AnalyticsTracker,
) : ReviewsViewModel(accountId, appRef, dependencies, tracker, AnalyticsScreen.RATINGS_REVIEWS) {
    private val pages = MutableStateFlow(Pages())
    private var loading: Job? = null

    val state: StateFlow<AppReviewsState> = combine(
        pages,
        access,
        dependencies.reviews.observe(accountId, appRef),
        ratings.observe(accountId, appRef),
    ) { pages, access, stored, rating ->
        val byId = stored.associateBy { it.id }
        val isFirstView = pages.query == ReviewQuery()
        // The stored copy is newer: a reply from this device is in it.
        val shown = pages.items?.map { byId[it.id] ?: it }
            ?: stored.takeIf { isFirstView && pages.denial == null }?.sortedByDescending { it.createdDate }.orEmpty()
        AppReviewsState(
            isLoading = shown.isEmpty() && pages.items == null && pages.error == null && pages.denial == null,
            query = pages.query,
            access = access,
            rating = rating.takeIf { access.traits?.showsRatingSummary == true },
            reviews = shown,
            error = pages.denial ?: pages.error.takeIf { shown.isEmpty() && pages.items == null },
            pageError = pages.pageError,
            hasMore = pages.nextToken != null,
            waitsForUser = pages.pageError != null || pages.isLastEmpty,
            isLoadingMore = pages.isLoadingMore,
            isRefreshing = pages.isLoading,
        )
    }.stateIn(viewModelScope, whileShown, AppReviewsState())

    init {
        load()
        viewModelScope.launch {
            val app = access.first { it.app != null }.app
            app?.bundleId?.let { val _ = ratings.refresh(accountId, appRef, it) }
        }
    }

    fun refresh() = load { track(AnalyticsAction.REFRESH, it) }

    fun sort(sort: ReviewSort) {
        tap(AnalyticsButton.SORT)
        ask(pages.value.query.copy(sort = sort))
    }

    fun filter(rating: Int?) {
        val event = AnalyticsEvent.action(
            AnalyticsAction.FILTER_REVIEWS,
            AnalyticsResult.SUCCESS,
            screen,
            mapOf(AnalyticsParameterKey.RATING to (rating?.toString() ?: "all").analytics),
        )
        tracker.track(event)
        ask(pages.value.query.copy(rating = rating))
    }

    private fun ask(query: ReviewQuery) {
        if (query == pages.value.query) return
        pages.value = Pages(query)
        load()
    }

    private fun load(onAnswer: (Outcome<*>) -> Unit = {}) {
        loading?.cancel()
        pages.update { it.copy(isLoading = true, isLoadingMore = false, pageError = null) }
        loading = viewModelScope.launch {
            val query = pages.value.query
            val account = dependencies.accounts.find(accountId)
            val denial = account?.let { denial(it) }
            if (denial != null) {
                pages.value = Pages(query, denial = denial)
                return@launch
            }
            val outcome = read(account, query, token = null)
            onAnswer(outcome)
            when (outcome) {
                is Outcome.Success -> {
                    pages.value =
                        Pages(query, outcome.value.items, outcome.value.nextPageToken, isLastEmpty = outcome.value.items.isEmpty())
                }

                is Outcome.Failure -> {
                    val words = words(outcome.error, CustomerReviews.Operation.LOAD).title
                    pages.update { it.copy(isLoading = false, error = words) }
                    if (state.value.reviews.isNotEmpty()) offer(words, UiText.of(Res.string.retry_9420), ::refresh)
                }
            }
        }
    }

    /** The end of the list shows. It does nothing while a page is on its way. */
    fun loadMore() {
        val now = pages.value
        val token = now.nextToken ?: return
        if (now.isLoading || now.isLoadingMore) return
        pages.update { it.copy(isLoadingMore = true, pageError = null) }
        loading = viewModelScope.launch {
            when (val outcome = read(dependencies.accounts.find(accountId), now.query, token)) {
                is Outcome.Success -> {
                    pages.update {
                        it.copy(
                            items = (it.items.orEmpty() + outcome.value.items).distinctBy(CustomerReviewModel::id),
                            nextToken = outcome.value.nextPageToken,
                            isLastEmpty = outcome.value.items.isEmpty(),
                            isLoadingMore = false,
                        )
                    }
                }

                is Outcome.Failure -> {
                    val words = words(outcome.error, CustomerReviews.Operation.LOAD).title
                    pages.update { it.copy(isLoadingMore = false, pageError = words) }
                }
            }
        }
    }

    /** With a rating filter some pages come empty: it looks a few ahead before it leaves that to the user. */
    private suspend fun read(account: AccountModel?, query: ReviewQuery, token: String?): Outcome<Page<CustomerReviewModel>> {
        if (account == null) return Outcome.Failure(AppError.Refused(AppError.Refused.Reason.MISSING_CREDENTIALS))
        var next = token
        repeat(EMPTY_PAGES) {
            val outcome = dependencies.reviews.load(account, appRef, query.sort, query.rating, next)
            val page = outcome.getOrNull() ?: return outcome
            if (page.items.isNotEmpty() || !page.hasNextPage) return outcome
            next = page.nextPageToken
        }
        return dependencies.reviews.load(account, appRef, query.sort, query.rating, next)
    }

    private data class Pages(
        val query: ReviewQuery = ReviewQuery(),
        val items: List<CustomerReviewModel>? = null,
        val nextToken: String? = null,
        val isLastEmpty: Boolean = false,
        val error: UiText? = null,
        val pageError: UiText? = null,
        val denial: UiText? = null,
        val isLoading: Boolean = false,
        val isLoadingMore: Boolean = false,
    )

    private companion object {
        const val EMPTY_PAGES = 4
    }
}
