package one.zerosixteen.stackconnect.core.sync.code

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.failure
import one.zerosixteen.stackconnect.core.sync.success
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class CodeHostAccountSyncTest {
    private class Bench(test: TestScope) {
        val fixture = SyncFixture(test.coroutineContext)
        val clock = fixture.clock
        val host = ScriptedCodeHost()
        val list = CodeRepositoryList(fixture.database.codeRepositoryDao(), fixture.caches, clock)
        val sync = CodeHostAccountSync(
            CodeHostSyncDependencies(host, scriptedRules, list, fixture.annotations, fixture.caches, fixture.records, clock),
        )
        lateinit var account: AccountModel

        suspend fun run() = sync.sync(account, SyncMode.FULL)

        suspend fun snapshots(): List<CodeHostRepositorySnapshot> = fixture.caches.observeAll(CacheTypes.codeHostRepository).first()

        suspend fun snapshot(name: String) = snapshots().first { it.repository.name == name }

        suspend fun stored() = fixture.caches.find(CacheTypes.codeHostAccount, CacheIds.codeHostAccount("a"))

        fun run(id: String, state: CodePipelineState = CodePipelineState.COMPLETED) =
            CodePipelineRun(id, state = state, rawStatus = "", startedAt = clock.now())
    }

    private fun bench(change: (AccountModel) -> AccountModel = { it }, test: suspend (Bench) -> Unit) = runTest {
        val bench = Bench(this)
        bench.fixture.use {
            bench.account = it.account("a", ProviderType.GITHUB, change)
            bench.host.list = success(listOf(codeRepository("one", it.clock.now()), codeRepository("two", it.clock.now() - 1.days)))
            test(bench)
        }
    }

    @Test
    fun onlyCodeHostsAreSynced() = bench { bench ->
        val supported = ProviderType.entries.filter(bench.sync::supports)
        assertEquals(setOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS), supported.toSet())
    }

    @Test
    fun everythingOfAWatchedRepositoryIsStored() = bench { bench ->
        val now = bench.clock.now()
        bench.host.runs = { success(if (it == "one") listOf(bench.run("1"), bench.run("2", CodePipelineState.RUNNING)) else emptyList()) }
        bench.host.jobs = success(listOf(CodePipelineJob("j", "2", "Build", state = CodePipelineState.RUNNING, rawStatus = "")))
        bench.host.pulls = { success(listOf(CodePullRequest(7, "Maps"))) }
        bench.host.tags = success(List(130) { CodeTag("v$it") })
        bench.host.comments = success(listOf(CodeComment("c", 7, body = "Why?", createdAt = now)))
        bench.host.events = success(listOf(CodeActivityEvent("e", CodeActivityKind.MERGE, number = 7, date = now)))

        assertFalse(bench.run().failures.isNotEmpty())
        val one = bench.snapshot("one")
        assertEquals(listOf("1", "2"), one.runs.map { it.id }.sorted())
        assertEquals(setOf("2"), one.runProgress?.keys)
        assertEquals(
            "Build",
            one.runProgress
                ?.values
                ?.single()
                ?.segments
                ?.single()
                ?.name,
        )
        assertEquals(100, one.tags.size)
        assertEquals("Why?", one.comments?.single()?.body)
        assertEquals("Maps", one.events?.single()?.title)
        assertNull(bench.snapshot("two").runProgress)

        val account = assertNotNull(bench.stored())
        assertEquals("dana", account.user?.login)
        assertEquals(listOf("one", "two").map { codeRepository(it).id }, account.watchedRepositoryIds)
        assertEquals(1, bench.host.count("jobs"), "Only what is live")
        assertNull(bench.fixture.lastError("a"))
    }

    @Test
    fun theListAndTheUserAreNotReadEveryTime() = bench { bench ->
        bench.run()
        bench.clock.advanceBy(5.hours)
        bench.run()
        assertEquals(1 to 1, bench.host.count("list") to bench.host.count("user"))
        bench.clock.advanceBy(2.hours)
        bench.run()
        assertEquals(2 to 1, bench.host.count("list") to bench.host.count("user"))
        bench.clock.advanceBy(1.days)
        bench.run()
        assertEquals(2, bench.host.count("user"))
    }

    @Test
    fun aPartThatFailsKeepsWhatWasStored() = bench { bench ->
        bench.host.runs = { success(listOf(bench.run("1"))) }
        bench.host.comments = success(listOf(CodeComment("c", 7, body = "Why?", createdAt = bench.clock.now())))
        bench.run()
        val before = bench.snapshot("one")
        bench.clock.advanceBy(10.minutes)
        bench.host.runs = { failure(AppError.Forbidden()) }
        bench.host.comments = failure(AppError.Server(500))
        bench.host.pulls = { success(listOf(CodePullRequest(8, "New"))) }

        assertFalse(bench.run().failures.isNotEmpty())
        val after = bench.snapshot("one")
        assertEquals(before.runs to before.comments, after.runs to after.comments)
        assertEquals(before.commentsFetchedAt, after.commentsFetchedAt, "The next read starts from there")
        assertEquals(8, after.pullRequests.single().number)
    }

    @Test
    fun aTokenThatIsNoLongerAcceptedLeavesTheSnapshots() = bench { bench ->
        bench.host.runs = { success(listOf(bench.run("1"))) }
        bench.run()
        val before = bench.snapshots() to bench.stored()
        bench.host.runs = { if (it == "two") failure(AppError.Unauthorized()) else success(emptyList()) }
        assertTrue(bench.run().failures.isNotEmpty())
        assertEquals(before, bench.snapshots() to bench.stored())
        assertEquals("Unauthorized", bench.fixture.lastError("a"))
    }

    @Test
    fun aLimitStopsTheAccountUntilItEnds() = bench { bench ->
        bench.host.pulls = { failure(AppError.RateLimited(20.minutes)) }
        assertTrue(bench.run().failures.isNotEmpty())
        assertEquals(bench.clock.now() + 20.minutes, bench.stored()?.rateLimitedUntil)

        val asked = bench.host.calls.size
        bench.host.pulls = { success(emptyList()) }
        bench.clock.advanceBy(19.minutes)
        assertTrue(bench.run().failures.isNotEmpty())
        assertEquals(asked, bench.host.calls.size, "Nothing is asked")
        assertEquals("RateLimited", bench.fixture.lastError("a"))

        bench.clock.advanceBy(2.minutes)
        assertFalse(bench.run().failures.isNotEmpty())
        assertNull(bench.stored()?.rateLimitedUntil)
        assertNull(bench.fixture.lastError("a"))
    }

    @Test
    fun aLimitWithoutATimePausesForAWhile() = bench { bench ->
        bench.host.user = failure(AppError.RateLimited())
        bench.run()
        assertEquals(bench.clock.now() + 15.minutes, bench.stored()?.rateLimitedUntil)
    }

    @Test
    fun aHostThatIsNotAvailableIsSaid() = bench { bench ->
        bench.host.connect = failure(AppError.Refused(Reason.HOST_NOT_AVAILABLE))
        assertTrue(bench.run().failures.isNotEmpty())
        assertEquals("Refused", bench.fixture.lastError("a"))
        assertTrue(bench.host.calls.isEmpty())
    }

    @Test
    fun jobsThatFailCostNothing() = bench { bench ->
        bench.host.runs = { success(listOf(bench.run("$it-live", CodePipelineState.RUNNING))) }
        bench.host.jobs = failure(AppError.RateLimited(1.hours))
        assertFalse(bench.run().failures.isNotEmpty())
        assertEquals(1, bench.host.count("jobs"), "The second is not asked after a limit")
        assertNull(bench.snapshot("one").runProgress)
    }

    @Test
    fun whatIsNoLongerWatchedIsForgotten() = bench { bench ->
        bench.run()
        assertEquals(2, bench.snapshots().size)
        bench.fixture.annotations.change("a", codeRepository("two").id, RecordStorageKey.CODE_REPOSITORY) { it.copy(isArchived = true) }
        bench.run()
        assertEquals(listOf("one"), bench.snapshots().map { it.repository.name })
    }

    @Test
    fun onlyTheRepositoriesOfTheAccountAreListed() = bench({ it.copy(appsBundles = listOf("northwind/two")) }) { bench ->
        bench.run()
        assertEquals(listOf("two"), bench.list.stored("a").map { it.name })
        assertEquals(listOf("two"), bench.snapshots().map { it.repository.name })
    }
}
