package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.pulls.PullDetailViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullFilter
import one.zerosixteen.stackconnect.feature.code.pulls.PullListViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullRequestStore
import one.zerosixteen.stackconnect.feature.code.pulls.PullReview
import one.zerosixteen.stackconnect.feature.code.pulls.pull
import one.zerosixteen.stackconnect.feature.code.pulls.review
import one.zerosixteen.stackconnect.feature.code.pulls.toConversation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class PullsTest {
    private fun Demo.list(target: RepositoryRef) =
        keep(PullListViewModel(target, koin.get(), koin.get(), koin.get(), tracker))

    private fun Demo.detail(target: RepositoryRef, number: Int) =
        keep(PullDetailViewModel(target, number, koin.get(), koin.get(), tracker))

    @Test
    fun theListHasTheReviewsAndTheChecks() = demoTest {
        val model = list(repository(GITHUB, "northwind-labs/trailhead-ios"))
        val state = model.state.until { state ->
            state.open.value
                .orEmpty()
                .any { it.review != null } && state.open.value
                .orEmpty()
                .any { it.isStatusKnown } &&
                state.closed != null
        }
        assertEquals(listOf(43, 42, 41), state.rows.map { it.pull.number })
        assertEquals(PullFilter.entries, state.filters)
        assertTrue(state.webUrl.orEmpty().endsWith("/pulls"))

        model.setFilter(PullFilter.TO_REVIEW)
        val mine = model.state.until { it.filter == PullFilter.TO_REVIEW }
        assertEquals(mine.toReviewCount, mine.rows.size)
        assertTrue(mine.rows.all { it.awaitsViewer })
    }

    @Test
    fun aMergedPullRequestMovesToTheClosedOnes() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val model = list(target)
        model.state.until { it.closed != null }
        val store = koin.get<PullRequestStore>()
        val pull = assertNotNull(store.of(target, 43).readDetail().getOrNull())
        store.recordMerge(target, pull, Clock.System.now())
        val state = model.state.until { it.rows.size == 2 }
        assertEquals(
            43,
            state.closed
                ?.first()
                ?.pull
                ?.number,
        )
        assertEquals(
            CodePullRequestClosure.MERGED,
            state.closed
                ?.first()
                ?.pull
                ?.closure,
        )
    }

    @Test
    fun theReviewShownIsTheFirstThatApplies() {
        val everything = CodeReviewSummary(1, 3, changesRequested = true, awaitsViewer = true, hasConflicts = true)
        assertEquals(PullReview.YOURS, everything.review())
        assertEquals(PullReview.CONFLICTS, everything.copy(awaitsViewer = false).review())
        assertEquals(PullReview.CHANGES_REQUESTED, everything.copy(awaitsViewer = false, hasConflicts = null).review())
        assertEquals(PullReview.APPROVED, CodeReviewSummary(1, 3).review())
        assertEquals(PullReview.WAITING, CodeReviewSummary(1, 0).review())
    }

    @Test
    fun aPullRequestIsReadOnEachHost() = demoTest {
        val targets = listOf(
            repository(GITHUB, "northwind-labs/trailhead-ios"),
            repository(GITLAB, "northwind/mobile/trailhead-android"),
            repository(AZURE, "northwind/Mobile/Trailhead"),
        )
        for (target in targets) {
            val number = assertNotNull(
                list(target)
                    .state
                    .until { it.open.value != null }
                    .rows
                    .firstOrNull(),
            ).pull.number
            val model = detail(target, number)
            assertNotNull(model.state.value.title, "the list already knew the title")
            val state = model.state.until { it.conversation.value != null && it.reviewers != null }
            assertTrue(state.isOpen)
            assertTrue(
                state.conversation.value
                    .orEmpty()
                    .isNotEmpty(),
            )
        }
    }

    @Test
    fun aCommentIsSentOnce() = demoTest {
        val model = detail(repository(GITHUB, "northwind-labs/trailhead-ios"), 42)
        val before = model.state
            .until { it.conversation.value != null }
            .conversation.value
            .orEmpty()
            .size
        model.sendComment()
        assertEquals(0, tracker.count(AnalyticsAction.POST_GENERAL_COMMENT), "nothing to send")
        model.comment.setTextAndPlaceCursorAtEnd("Looks good to me")
        model.sendComment()
        model.sendComment()
        val state = model.state.until {
            it.conversation.value
                .orEmpty()
                .size > before
        }
        assertEquals(before + 1, state.conversation.value?.size)
        assertEquals(
            "Looks good to me",
            state.conversation.value
                ?.last()
                ?.comment
                ?.body,
        )
        model.isWriting.until { !it }
        assertEquals("", model.comment.text.toString())
        assertEquals(1, tracker.count(AnalyticsAction.POST_GENERAL_COMMENT))
    }

    @Test
    fun aTokenThatOnlyReadsIsExplainedAndTheTextStays() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val model = detail(repository(GITHUB, "northwind-labs/trailhead-ios"), 42)
        model.state.until { it.conversation.value != null }
        model.comment.setTextAndPlaceCursorAtEnd("Looks good to me")
        model.sendComment()
        assertEquals(CodeHostWrite.REVIEWS, model.missingPermission.until { it != null }?.write)
        assertEquals("Looks good to me", model.comment.text.toString())
        assertNull(model.problem.value)
    }

    @Test
    fun theConversationSaysWhatIsNewSinceTheLastVisit() {
        val visit = Instant.fromEpochSeconds(1_000)

        fun comment(id: String, at: Long?, isViewer: Boolean = false) =
            CodeReviewComment(id, "mateus-r", "Text", at?.let { Instant.fromEpochSeconds(it) }, isViewer = isViewer)
        val threads = listOf(
            CodeReviewThread("a", CodeReviewThreadKind.GENERAL, comments = listOf(comment("1", 900), comment("4", 1_200))),
            CodeReviewThread("b", CodeReviewThreadKind.GENERAL, comments = listOf(comment("3", 1_100, isViewer = true))),
            CodeReviewThread("c", CodeReviewThreadKind.GENERAL, comments = listOf(comment("0", null))),
        )
        val items = threads.toConversation(visit)
        assertEquals(listOf("0", "1", "3", "4"), items.map { it.comment.id })
        assertEquals(listOf("4"), items.filter { it.startsNew }.map { it.comment.id }, "one's own comment is not new")
        assertTrue(items.last().isReply)
        assertFalse(threads.toConversation(null).any { it.startsNew }, "nothing is new on the first visit")
    }
}
