package one.zerosixteen.stackconnect.core.sync.code

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.id
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CodeHostSyncRulesTest {
    private val now = Instant.parse("2026-12-22T09:00:00Z")

    private fun run(id: String, state: CodePipelineState, age: Int = 0) =
        CodePipelineRun(id, state = state, rawStatus = "", startedAt = now - age.minutes)

    private fun snapshot(vararg runs: CodePipelineRun, seen: Map<String, Instant> = emptyMap()) =
        CodeHostRepositorySnapshot("a", codeRepository("one"), runs = runs.toList(), tagsFirstSeenAt = seen, fetchedAt = now)

    @Test
    fun favoritesAreWatchedBeforeTheFiveMostRecent() {
        val all = List(12) { codeRepository("r$it", now - it.days) } + codeRepository("never")
        val favorites = setOf(all[9].id, all[12].id)
        val watched = CodeHostSyncRules.watched(all.shuffled(), favorites, archived = setOf(all[0].id, all[12].id))
        assertEquals(listOf("r9", "r1", "r2", "r3", "r4", "r5"), watched.map { it.name })
        assertEquals(
            15,
            CodeHostSyncRules
                .watched(
                    List(30) {
                        codeRepository("r$it")
                    },
                    List(30) { "github:northwind/r$it" }.toSet(),
                    emptySet(),
                ).size,
        )
    }

    @Test
    fun onlyWhatConcernsTheWholeAccountEndsTheSync() {
        val whole = listOf(
            AppError.Unauthorized(),
            AppError.RateLimited(),
            AppError.Offline(),
            AppError.Network(),
            AppError.Refused(Reason.HOST_NOT_FOUND),
            AppError.Refused(Reason.HOST_NOT_AVAILABLE),
        )
        assertTrue(whole.all(CodeHostSyncRules::failsAccount))
        val part = listOf(AppError.Forbidden(), AppError.NotFound(), AppError.Server(500), AppError.Refused(Reason.REJECTED))
        assertFalse(part.any(CodeHostSyncRules::failsAccount))
    }

    @Test
    fun runningOnesAreFollowedFirst() {
        val queued = List(4) { run("q$it", CodePipelineState.QUEUED, it) }.toTypedArray()
        val running = List(3) { run("r$it", CodePipelineState.RUNNING, it) }.toTypedArray()
        val snapshots = listOf(snapshot(*queued, run("done", CodePipelineState.COMPLETED)), snapshot(*running))
        assertEquals(
            listOf(1 to "r0", 1 to "r1", 1 to "r2", 0 to "q0", 0 to "q1"),
            CodeHostSyncRules.runsToFollow(snapshots).map { (index, run) -> index to run.id },
        )
    }

    @Test
    fun progressEndsWithItsRun() {
        val progress = listOf("live", "done").associateWith { CodePipelineRunProgress(it, fetchedAt = now) }
        val runs = listOf(run("live", CodePipelineState.RUNNING), run("done", CodePipelineState.COMPLETED))
        assertEquals(setOf("live"), CodeHostSyncRules.keptProgress(progress, runs)?.keys)
        assertNull(CodeHostSyncRules.keptProgress(progress, emptyList()))
    }

    @Test
    fun activityIsReadAgainFromSixHoursBefore() {
        assertEquals(now - 3.days, CodeHostSyncRules.activitySince(null, now))
        assertEquals(now - 7.hours, CodeHostSyncRules.activitySince(now - 1.hours, now))
        assertEquals(now - 3.days, CodeHostSyncRules.activitySince(now - 9.days, now))
    }

    @Test
    fun fiftyAreKeptAndTheNewestReadWins() {
        val old = List(60) { "$it" to "old" }
        val merged = CodeHostSyncRules.merged(listOf("3" to "new", "99" to "new"), old, { it.first }, { now - it.first.toInt().minutes })
        assertEquals(50, merged.size)
        assertEquals("new", merged.first { it.first == "3" }.second)
        assertFalse(merged.any { it.first == "99" }, "Older than the others")
    }

    @Test
    fun anEventGetsTheTitleOfItsPullRequest() {
        val event = CodeActivityEvent("1", CodeActivityKind.MERGE, number = 7, date = now)
        val titled = event.copy(title = "Own")
        val pulls = listOf(CodePullRequest(7, "Newest"), CodePullRequest(7, "Stored"))
        assertEquals(listOf("Newest", "Own"), CodeHostSyncRules.withTitles(listOf(event, titled), pulls).map { it.title })
        assertNull(CodeHostSyncRules.withTitles(listOf(event), emptyList()).single().title)
    }

    @Test
    fun theTagsOfTheFirstSyncAreNotNews() {
        val tags = listOf(CodeTag("v1"), CodeTag("v2"))
        assertEquals(setOf(Instant.DISTANT_PAST), CodeHostSyncRules.tagsFirstSeen(tags, null, now).values.toSet())
        val seen = mapOf("v1" to now - 5.days, "gone" to now - 9.days)
        assertEquals(mapOf("v1" to now - 5.days, "v2" to now), CodeHostSyncRules.tagsFirstSeen(tags, snapshot(seen = seen), now))
    }
}
