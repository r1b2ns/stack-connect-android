package one.zerosixteen.stackconnect.core.providers.reviews

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewResponseModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreReviews
import one.zerosixteen.stackconnect.core.providers.errors.ErrorText
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayReviews
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.failed_to_delete_reply
import one.zerosixteen.stackconnect.core.resources.failed_to_send_reply
import one.zerosixteen.stackconnect.core.resources.google_play_only_shares_reviews_with_a_06c3
import one.zerosixteen.stackconnect.core.resources.highest_rating
import one.zerosixteen.stackconnect.core.resources.lowest_rating
import one.zerosixteen.stackconnect.core.resources.newest
import one.zerosixteen.stackconnect.core.resources.oldest
import one.zerosixteen.stackconnect.core.resources.reply_to_this_review_your_response_will
import one.zerosixteen.stackconnect.core.resources.reply_to_this_review_your_response_will_020b
import one.zerosixteen.stackconnect.core.resources.your_reply_will_be_visible_to_all_users
import one.zerosixteen.stackconnect.core.resources.your_reply_will_be_visible_to_all_users_c5f7
import kotlin.time.Clock

/** The reviews of one account, the same for both stores. What differs is in [traits]. */
interface CustomerReviews {
    val traits: Traits

    /** [appId] is the id of the App Store app or the Google Play package. */
    suspend fun page(
        appId: String,
        sort: ReviewSort = ReviewSort.NEWEST,
        rating: Int? = null,
        limit: Int = 50,
        pageToken: String? = null,
    ): Outcome<Page<CustomerReviewModel>>

    /** [replacingResponseId] is the reply the review already has. */
    suspend fun reply(reviewId: String, body: String, replacingResponseId: String? = null): Outcome<CustomerReviewResponseModel>

    /** Only with [Traits.canDeleteReplies]. */
    suspend fun deleteReply(responseId: String): Outcome<Unit>

    fun text(error: AppError, operation: Operation): ErrorText

    enum class Operation { LOAD, REPLY, DELETE_REPLY }

    data class Traits(
        val sorts: List<ReviewSort>,
        val canDeleteReplies: Boolean,
        /** The App Store tells the rating of all countries; Google Play has none in its API. */
        val showsRatingSummary: Boolean,
        val replyLimit: Int?,
        val replyVisibilityNote: UiText,
        val composeNote: UiText,
        /** Why reviews are missing from the list. */
        val listNote: UiText?,
    )
}

enum class ReviewSort(internal val raw: String) {
    NEWEST("-createdDate"),
    OLDEST("createdDate"),
    HIGHEST("-rating"),
    LOWEST("rating"),
    ;

    val title: UiText
        get() = when (this) {
            NEWEST -> UiText.of(Res.string.newest)
            OLDEST -> UiText.of(Res.string.oldest)
            HIGHEST -> UiText.of(Res.string.highest_rating)
            LOWEST -> UiText.of(Res.string.lowest_rating)
        }
}

class CustomerReviewsProvider(private val connections: AccountConnections, private val clock: Clock) {
    suspend fun of(account: AccountModel): Outcome<CustomerReviews> = when (account.providerType) {
        ProviderType.APPLE -> connections.appStore(account.id).map { AppStoreCustomerReviews(it, clock) }

        ProviderType.GOOGLE_PLAY -> connections.play(account.id).map {
            PlayCustomerReviews(it, PlayCaller.of(account.authMethod), clock)
        }

        else -> Outcome.Failure(AppError.Unsupported())
    }
}

internal class AppStoreCustomerReviews(private val reviews: AppStoreReviews, private val clock: Clock) : CustomerReviews {
    override val traits get() = CustomerReviews.Traits(
        sorts = ReviewSort.entries,
        canDeleteReplies = true,
        showsRatingSummary = true,
        replyLimit = REPLY_LIMIT,
        replyVisibilityNote = UiText.of(Res.string.your_reply_will_be_visible_to_all_users_c5f7),
        composeNote = UiText.of(Res.string.reply_to_this_review_your_response_will_020b),
        listNote = null,
    )

    override suspend fun page(appId: String, sort: ReviewSort, rating: Int?, limit: Int, pageToken: String?) =
        reviews.customerReviews(appId, sort.raw, rating, limit, pageToken)

    /** The new reply takes the place of the old one in one request: deleting first could lose both. */
    override suspend fun reply(reviewId: String, body: String, replacingResponseId: String?): Outcome<CustomerReviewResponseModel> =
        // A new reply waits for Apple even when the answer does not say so.
        reviews.replyToReview(reviewId, body).map {
            it.copy(body = it.body ?: body, state = it.state ?: "PENDING_PUBLISH", date = it.date ?: clock.now())
        }

    override suspend fun deleteReply(responseId: String) = reviews.deleteReviewResponse(responseId)

    override fun text(error: AppError, operation: CustomerReviews.Operation): ErrorText = when (operation) {
        CustomerReviews.Operation.LOAD -> error.text
        CustomerReviews.Operation.REPLY -> ErrorText(UiText.of(Res.string.failed_to_send_reply))
        CustomerReviews.Operation.DELETE_REPLY -> ErrorText(UiText.of(Res.string.failed_to_delete_reply))
    }

    private companion object {
        /** Apple refuses longer ones. */
        const val REPLY_LIMIT = 5970
    }
}

internal class PlayCustomerReviews(private val reviews: PlayReviews, private val caller: PlayCaller, private val clock: Clock) :
    CustomerReviews {
    override val traits get() = CustomerReviews.Traits(
        sorts = listOf(ReviewSort.NEWEST),
        canDeleteReplies = false,
        showsRatingSummary = false,
        replyLimit = PlayErrors.REPLY_LIMIT,
        replyVisibilityNote = UiText.of(Res.string.your_reply_will_be_visible_to_all_users),
        composeNote = UiText.of(Res.string.reply_to_this_review_your_response_will),
        listNote = UiText.of(Res.string.google_play_only_shares_reviews_with_a_06c3),
    )

    override suspend fun page(appId: String, sort: ReviewSort, rating: Int?, limit: Int, pageToken: String?) =
        reviews.reviews(appId, rating, limit, pageToken)

    /** Replaces the old reply by itself, and everyone sees it right away. */
    override suspend fun reply(reviewId: String, body: String, replacingResponseId: String?) =
        reviews.replyToReview(reviewId, body).map { it.copy(body = it.body ?: body, date = it.date ?: clock.now()) }

    override suspend fun deleteReply(responseId: String): Outcome<Unit> = Outcome.Failure(AppError.Unsupported())

    override fun text(error: AppError, operation: CustomerReviews.Operation): ErrorText = PlayErrors.text(
        error,
        if (operation == CustomerReviews.Operation.REPLY) PlayOperation.REPLY_TO_REVIEW else PlayOperation.GENERAL,
        caller,
    )
}
