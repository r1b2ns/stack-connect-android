package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.sync.data.ReplyTemplateRepository

@Immutable
data class ReviewDetailState(
    val isLoading: Boolean = true,
    /** `null` when nobody has it: a link to a review that is gone, for example. */
    val review: CustomerReviewModel? = null,
    val access: ReviewAccess = ReviewAccess(),
    /** The last one changed first: the one that is most likely wanted. */
    val templates: List<ReplyTemplateModel> = emptyList(),
    val crashSpikeVersion: String? = null,
) {
    val canDeleteReply: Boolean get() = access.canDelete && review?.responseId != null
}

/** One review and its answer. It reads the stored copy, and asks for the newest page when a link opens one it lacks. */
class ReviewDetailViewModel(
    route: ReviewRoute,
    dependencies: ReviewDependencies,
    templates: ReplyTemplateRepository,
    tracker: AnalyticsTracker,
) : ReviewsViewModel(route.accountId, route.appId, dependencies, tracker, AnalyticsScreen.REVIEW_DETAIL) {
    private val isSearching = MutableStateFlow(true)
    private val review = dependencies.reviews.observe(accountId, appRef).map { all -> all.firstOrNull { it.id == route.reviewId } }

    val state: StateFlow<ReviewDetailState> = combine(
        review,
        access,
        templates.observe(accountId),
        isSearching,
    ) { review, access, templates, isSearching ->
        ReviewDetailState(
            isLoading = review == null && isSearching,
            review = review,
            access = access,
            templates = templates.sortedByDescending { it.updatedAt },
            crashSpikeVersion = route.crashSpikeVersion,
        )
    }.stateIn(viewModelScope, whileShown, ReviewDetailState())

    init {
        search()
    }

    fun search() {
        viewModelScope.launch {
            isSearching.value = true
            val account = dependencies.accounts.find(accountId)
            if (account != null && review.first() == null && denial(account) == null) {
                val _ = dependencies.reviews.load(account, appRef)
            }
            isSearching.value = false
        }
    }
}
