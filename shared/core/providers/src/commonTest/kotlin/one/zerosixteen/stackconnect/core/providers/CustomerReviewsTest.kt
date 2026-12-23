package one.zerosixteen.stackconnect.core.providers

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewResponseModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreReviews
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayReviews
import one.zerosixteen.stackconnect.core.providers.reviews.AppStoreCustomerReviews
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviews
import one.zerosixteen.stackconnect.core.providers.reviews.PlayCustomerReviews
import one.zerosixteen.stackconnect.core.providers.reviews.ReviewSort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.time.Clock
import kotlin.time.Instant

class CustomerReviewsTest {
    private val now = Instant.parse("2026-01-10T00:00:00Z")
    private val clock = object : Clock {
        override fun now() = this@CustomerReviewsTest.now
    }
    private val calls = mutableListOf<String>()
    private var deleteFailure: AppError? = null

    private val appStore = object : AppStoreReviews {
        override suspend fun customerReviews(appId: String, sort: String, rating: Int?, limit: Int, pageToken: String?):
            Outcome<Page<CustomerReviewModel>> {
            calls += "$appId $sort $rating $limit $pageToken"
            return Outcome.Success(Page(emptyList(), null))
        }

        override suspend fun replyToReview(reviewId: String, body: String): Outcome<CustomerReviewResponseModel> {
            calls += "reply $reviewId $body"
            return Outcome.Success(CustomerReviewResponseModel("r2"))
        }

        override suspend fun deleteReviewResponse(responseId: String): Outcome<Unit> {
            calls += "delete $responseId"
            return deleteFailure?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
        }

        override suspend fun reviewSubmissions(appId: String): Outcome<List<ReviewSubmissionModel>> = error("Not used")

        override suspend fun submitReviewSubmission(id: String): Outcome<Unit> = error("Not used")

        override suspend fun discardReviewSubmission(id: String): Outcome<Unit> = error("Not used")
    }

    private val play = object : PlayReviews {
        override suspend fun reviews(packageName: String, rating: Int?, limit: Int, pageToken: String?) =
            Outcome.Success(Page(emptyList<CustomerReviewModel>(), null))

        override suspend fun replyToReview(reviewId: String, body: String) = Outcome.Success(CustomerReviewResponseModel(reviewId))
    }

    @Test
    fun theAppStoreDeletesTheOldReplyFirst() = runTest {
        val reviews = AppStoreCustomerReviews(appStore, clock)
        val response = reviews.reply("1", "Thanks", replacingResponseId = "r1").getOrNull()
        assertEquals(listOf("delete r1", "reply 1 Thanks"), calls)
        assertEquals(CustomerReviewResponseModel("r2", "Thanks", "PENDING_PUBLISH", now), response)
    }

    @Test
    fun aReplyThatCannotBeDeletedStaysAlone() = runTest {
        deleteFailure = AppError.Forbidden()
        assertIs<AppError.Forbidden>(AppStoreCustomerReviews(appStore, clock).reply("1", "Thanks", "r1").errorOrNull())
        assertEquals(listOf("delete r1"), calls)
    }

    @Test
    fun theSortIsTheOneOfApple() = runTest {
        AppStoreCustomerReviews(appStore, clock).page("9", ReviewSort.LOWEST, rating = 2, pageToken = "n")
        assertEquals(listOf("9 rating 2 50 n"), calls)
    }

    @Test
    fun playHasNoStateAndNoDelete() = runTest {
        val reviews = PlayCustomerReviews(play, PlayCaller.ServiceAccount, clock)
        assertEquals(CustomerReviewResponseModel("1", "Thanks", null, now), reviews.reply("1", "Thanks", "1").getOrNull())
        assertIs<AppError.Unsupported>(reviews.deleteReply("1").errorOrNull())
        assertFalse(reviews.traits.canDeleteReplies)
        assertEquals(listOf(ReviewSort.NEWEST), reviews.traits.sorts)
        assertEquals(350, reviews.traits.replyLimit)
        val refused = AppError.Server(400)
        assertNotEquals(
            reviews.text(refused, CustomerReviews.Operation.REPLY),
            reviews.text(refused, CustomerReviews.Operation.LOAD),
        )
    }
}
