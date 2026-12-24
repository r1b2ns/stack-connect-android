package one.zerosixteen.stackconnect.feature.appstore

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.semantics.error
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.providers.reviews.ReviewSort
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.template_saved
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_ratings
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.appstore.reviews.AllReviewsViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.AppReviewsViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewFilter
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewQuery
import one.zerosixteen.stackconnect.feature.appstore.templates.ReplyTemplatesViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewsTest {
    private fun Demo.reviews(accountId: String = STUDIO, appRef: String = TRAILHEAD) =
        keep(koin.get<AppReviewsViewModel> { parametersOf(accountId, appRef) })

    private suspend fun AppReviewsViewModel.ready() = state.until {
        it.reviews.isNotEmpty() && !it.isRefreshing && it.access.traits != null
    }

    @Test
    fun aReplyIsWrittenOnceChangedAndDeleted() = demoTest {
        val model = reviews()
        val review = model.ready().reviews.first { it.responseBody == null }
        var sent = 0
        // A double tap.
        model.reply(review, " Thank you! ") { sent++ }
        model.reply(review, " Thank you! ") { sent++ }
        val answered = model.state.until { state -> state.reviews.any { it.id == review.id && it.responseBody != null } }
        model.isWriting.until { !it }
        // The composer is still closing.
        model.reply(review, " Thank you! ") { sent++ }
        assertFalse(model.isWriting.value)
        assertEquals("Thank you!", answered.reviews.first { it.id == review.id }.responseBody)
        assertEquals(1, sent)
        assertEquals(1, tracker.count(AnalyticsAction.REPLY_TO_REVIEW))

        val detail = keep(koin.get<ReviewDetailViewModel> { parametersOf(ReviewRoute(STUDIO, TRAILHEAD, review.id)) })
        val open = assertNotNull(detail.state.until { it.review != null && it.access.traits != null }.review)
        detail.reply(open, "Thanks!") { sent++ }
        model.state.until { state -> state.reviews.any { it.id == review.id && it.responseBody == "Thanks!" } }
        detail.isWriting.until { !it }
        assertEquals(1, tracker.count(AnalyticsAction.UPDATE_REVIEW_REPLY))
        assertTrue(detail.state.value.canDeleteReply)
        detail.deleteReply(checkNotNull(detail.state.value.review))
        model.state.until { state -> state.reviews.any { it.id == review.id && it.responseBody == null } }
        detail.isWriting.until { !it }

        // After a deletion the same words are a new reply.
        val again = assertNotNull(detail.state.until { it.review?.responseBody == null }.review)
        repeat(2) { round ->
            detail.reply(again, "Thanks!") { }
            detail.state.until { it.review?.responseBody == "Thanks!" }
            detail.isWriting.until { !it }
            if (round == 0) {
                detail.deleteReply(checkNotNull(detail.state.value.review))
                detail.state.until { state -> state.review?.responseBody == null }
                detail.isWriting.until { isWriting -> !isWriting }
            }
        }
    }

    @Test
    fun aFilterAndAnOrderStartOver() = demoTest {
        val model = reviews()
        model.ready()
        model.filter(5)
        val five = model.state.until { it.query.rating == 5 && it.reviews.isNotEmpty() && !it.isRefreshing }
        assertTrue(five.reviews.all { it.rating == 5 })
        model.filter(null)
        model.sort(ReviewSort.LOWEST)
        val lowest = model.state
            .until { it.query == ReviewQuery(ReviewSort.LOWEST) && it.reviews.isNotEmpty() && !it.isRefreshing }
            .reviews
        assertEquals(lowest.map { it.rating }.sorted(), lowest.map { it.rating })
        assertTrue(assertNotNull(model.state.until { it.rating != null }.rating).ratingCount > 0)
    }

    @Test
    fun aRoleThatMayNotSeeReviewsGetsAReasonAndNoRequest() = demoTest {
        // An account the user created always gets every permission back.
        val accounts = koin.get<AccountRepository>()
        val account = assertNotNull(accounts.find(STUDIO))
        accounts.update(account.copy(origin = AccountOrigin.IMPORTED, rules = account.rules.copy(review = emptyList()))).getOrThrow()
        val state = reviews().state.until { it.error != null }
        assertEquals(UiText.of(Res.string.you_dont_have_permission_to_view_ratings), state.error)
        assertTrue(state.reviews.isEmpty())
    }

    @Test
    fun aRoleThatOnlyLooksCannotAnswer() = demoTest {
        setRules { it.copy(review = listOf(AccountPermission.VIEW)) }
        val model = reviews()
        val state = model.ready()
        assertFalse(state.access.canReply || state.access.canDelete)
        model.reply(state.reviews.first { it.responseBody == null }, "Hi") { error("It is not allowed") }
        assertNotNull(model.replyFailure.until { it != null })
    }

    @Test
    fun googlePlayHasNoSummaryNoOrderAndNoWayToDelete() = demoTest {
        val model = reviews(PLAY, PLAY_TRAILHEAD)
        val state = model.ready()
        assertTrue(state.access.isPlay && state.access.canReply)
        assertFalse(state.access.canDelete)
        assertEquals(
            1,
            state.access.traits
                ?.sorts
                ?.size,
        )
        assertNull(state.rating)
    }

    @Test
    fun aLinkToAReviewThatIsGoneSaysSo() = demoTest {
        val model = keep(koin.get<ReviewDetailViewModel> { parametersOf(ReviewRoute(STUDIO, TRAILHEAD, "gone")) })
        assertNull(model.state.until { !it.isLoading }.review)
    }

    @Test
    fun allReviewsComeByAppAndFilterByStoreAndReply() = demoTest {
        val model = keep(koin.get<AllReviewsViewModel>())
        val all = model.state.until { it.hasReviews }
        val dates = all.groups.map { it.reviews.first().createdDate }
        assertEquals(dates.sortedByDescending { it }, dates)
        model.filter(ReviewFilter.GOOGLE_PLAY)
        assertTrue(
            model.state.until { it.filter == ReviewFilter.GOOGLE_PLAY }.groups.let { groups ->
                groups.isNotEmpty() &&
                    groups.all { it.app.isPlay }
            },
        )
        model.filter(ReviewFilter.UNREPLIED)
        val unreplied = model.state.until { it.filter == ReviewFilter.UNREPLIED }
        assertEquals(unreplied.unreplied, unreplied.groups.sumOf { it.reviews.size })
        val apps = koin.get<AppStoreAppRepository>()
        assertTrue(apps.setArchived(assertNotNull(apps.observeApp(STUDIO, TRAILHEAD).first()), true))
        model.filter(ReviewFilter.ALL)
        model.state.until { state -> state.groups.none { it.app.ref == TRAILHEAD } }
    }

    @Test
    fun aTemplateIsSavedChangedDeletedAndBroughtBack() = demoTest {
        val model = keep(koin.get<ReplyTemplatesViewModel> { parametersOf(STUDIO) })
        val before = model.state
            .until { !it.isLoading }
            .templates.size
        model.create(AnalyticsButton.ADD)
        model.save()
        val form = assertNotNull(model.form.value)
        assertNotNull(form.title.error)
        assertNotNull(form.body.error)
        form.title.state.setTextAndPlaceCursorAtEnd(" Thanks ")
        form.body.state.setTextAndPlaceCursorAtEnd("Thank you for writing.")
        model.save()
        val saved = model.state
            .until { it.templates.size == before + 1 }
            .templates
            .first { it.title == "Thanks" }
        assertEquals(UiText.of(Res.string.template_saved), model.notices.first().text)
        model.isWriting.until { !it }
        model.delete(saved)
        model.state.until { it.templates.size == before }
        model.notices.first().onAction()
        assertEquals(
            saved,
            model.state
                .until { it.templates.size == before + 1 }
                .templates
                .first { it.id == saved.id },
        )
    }

    private companion object {
        const val PLAY = "fake.play.northwind"
        const val PLAY_TRAILHEAD = "com.northwind.trailhead"
    }
}
