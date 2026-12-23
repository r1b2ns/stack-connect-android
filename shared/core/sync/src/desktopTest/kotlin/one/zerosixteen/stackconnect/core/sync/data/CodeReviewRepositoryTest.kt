package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class CodeReviewRepositoryTest {
    private val key = CodePullRequestKey("a", "github:northwind/one", 7)
    private val position = CodeReviewLinePosition("Map.kt", newLine = 4, side = CodeReviewLineSide.NEW)

    private fun bench(test: suspend (SyncFixture, CodeReviewRepository) -> Unit) = runTest {
        SyncFixture(coroutineContext).use {
            it.account("a", ProviderType.GITHUB)
            test(it, CodeReviewRepository(it.database.codeReviewDao(), it.caches, it.clock))
        }
    }

    @Test
    fun aPendingReviewIsKeptUntilItIsEmpty() = bench { _, reviews ->
        val first = reviews.addComment(key, position, "Why?").getOrThrow()
        val second = reviews.addComment(key, position, "And this?").getOrThrow()
        reviews.updateComment(key, first.id, "Why not?").getOrThrow()
        reviews.setSummary(key, "Nearly").getOrThrow()
        val draft = reviews.observeDraft(key).first()
        assertEquals(listOf("Why not?", "And this?") to "Nearly", draft.comments.map { it.body } to draft.summary)
        assertTrue(
            reviews
                .observeDraft(key.copy(number = 8))
                .first()
                .comments
                .isEmpty(),
        )

        reviews.setSummary(key, "").getOrThrow()
        reviews.removeComment(key, first.id).getOrThrow()
        assertEquals(listOf(second), reviews.observeDraft(key).first().comments)
        reviews.clearDraft(key).getOrThrow()
        assertTrue(
            reviews
                .observeDraft(key)
                .first()
                .comments
                .isEmpty(),
        )
    }

    @Test
    fun viewedFilesStartOverWithANewPush() = bench { _, reviews ->
        reviews.setViewed(key, "abc", "Map.kt", true).getOrThrow()
        reviews.setViewed(key, "abc", "Tile.kt", true).getOrThrow()
        reviews.setViewed(key, "abc", "Map.kt", false).getOrThrow()
        assertEquals(setOf("Tile.kt"), reviews.observeViewed(key, "abc").first())
        assertTrue(reviews.observeViewed(key, "def").first().isEmpty())
        reviews.setViewed(key, "def", "Map.kt", true).getOrThrow()
        assertEquals(setOf("Map.kt"), reviews.observeViewed(key, "def").first())
    }

    @Test
    fun theLastTwoHundredVisitsAreKept() = bench { fixture, reviews ->
        assertNull(reviews.lastVisit(key).getOrThrow())
        repeat(201) {
            reviews.recordVisit(key.copy(number = it)).getOrThrow()
            fixture.clock.advanceBy(1.minutes)
        }
        assertNull(reviews.lastVisit(key.copy(number = 0)).getOrThrow())
        assertNotNull(reviews.lastVisit(key.copy(number = 1)).getOrThrow())
        assertEquals(fixture.clock.now() - 1.minutes, reviews.lastVisit(key.copy(number = 200)).getOrThrow())
    }

    @Test
    fun nothingStaysOfADeletedAccount() = bench { fixture, reviews ->
        reviews.addComment(key, position, "Why?").getOrThrow()
        reviews.recordVisit(key).getOrThrow()
        fixture.database.accountDao().delete("a")
        reviews.addComment(key, position, "Late").getOrThrow()
        assertTrue(
            reviews
                .observeDraft(key)
                .first()
                .comments
                .isEmpty(),
        )
        assertNull(fixture.caches.find(CacheTypes.pullRequestCommentsRead, CacheIds.pullRequestCommentsRead("a")))
    }
}
