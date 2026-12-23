package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodePullRequestCount
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.code.CodeRepositoryList
import one.zerosixteen.stackconnect.core.sync.code.ScriptedCodeHost
import one.zerosixteen.stackconnect.core.sync.code.codeRepository
import one.zerosixteen.stackconnect.core.sync.failure
import one.zerosixteen.stackconnect.core.sync.success
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class CodeRepositoryRepositoryTest {
    private class Bench(test: TestScope) {
        val fixture = SyncFixture(test.coroutineContext)
        val host = ScriptedCodeHost()
        val removedHooks = mutableListOf<String>()
        var syncs = 0
        val repository = CodeRepositoryRepository(
            CodeRepositoryDependencies(
                dao = fixture.database.codeRepositoryDao(),
                accounts = fixture.database.accountDao(),
                list = CodeRepositoryList(fixture.database.codeRepositoryDao(), fixture.caches, fixture.clock),
                caches = fixture.caches,
                connections = host,
                annotations = fixture.annotations,
                hooks = listOf(CodeRepositoryHooks { _, repository -> removedHooks += repository.name }),
                syncAgain = { syncs++ },
                clock = fixture.clock,
            ),
        )
        lateinit var account: AccountModel

        suspend fun items(accountId: String = "a") = repository.observe(accountId).first()

        suspend fun scope() = fixture.database
            .accountDao()
            .find("a")
            ?.toModel()
            ?.appsBundles

        suspend fun watch(repository: CodeRepository) = fixture.caches.save(
            CacheTypes.codeHostRepository,
            CacheIds.codeHostRepository("a", repository.id),
            CodeHostRepositorySnapshot("a", repository, fetchedAt = fixture.clock.now()),
            "a",
        )
    }

    private val one = codeRepository("one")
    private val two = codeRepository("two")
    private val three = codeRepository("three")
    private val run = CodePipelineRun("1", state = CodePipelineState.COMPLETED, rawStatus = "")

    private fun bench(scope: List<String>? = null, test: suspend (Bench) -> Unit) = runTest {
        val bench = Bench(this)
        bench.fixture.use {
            bench.account = it.account("a", ProviderType.GITHUB) { account -> account.copy(appsBundles = scope) }
            bench.host.list = success(listOf(one, two, three))
            test(bench)
        }
    }

    @Test
    fun theListIsReadStoredAndMarked() = bench { bench ->
        assertNull(bench.repository.fetchedAt("a"))
        bench.repository.refresh(bench.account).getOrThrow()
        bench.repository.setFavorite("a", two.id, true).getOrThrow()
        bench.repository.setArchived("a", three.id, true).getOrThrow()
        val items = bench.items()
        assertEquals(listOf("one", "two", "three"), items.map { it.repository.name }, "The order of the host")
        assertEquals(listOf(false, true, false), items.map { it.isFavorite })
        assertEquals(listOf(false, false, true), items.map { it.isArchived })
        assertEquals(bench.fixture.clock.now(), bench.repository.fetchedAt("a"))

        bench.host.list = failure(AppError.Network())
        assertIs<AppError.Network>(bench.repository.refresh(bench.account).errorOrNull())
        assertEquals(items, bench.items())
    }

    @Test
    fun aRowIsReadOnceInTenMinutes() = bench { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        bench.host.latestRun = success(run)
        bench.host.openCount = success(CodePullRequestCount(100, isLowerBound = true))
        val summary = bench.repository.loadSummary("a", one).getOrThrow()
        assertEquals("1" to 100, summary.latestRun?.id to summary.openPullRequestCount)
        assertEquals(true, summary.openPullRequestCountIsLowerBound)
        assertEquals(summary, bench.items().first().summary)
        assertEquals(
            summary,
            bench.repository
                .observeAll()
                .first()
                .first()
                .summary,
        )

        bench.fixture.clock.advanceBy(9.minutes)
        bench.repository.loadSummary("a", one).getOrThrow()
        assertEquals(1, bench.host.count("latest"))
        bench.repository.loadSummary("a", one, isForced = true).getOrThrow()
        bench.fixture.clock.advanceBy(10.minutes)
        bench.repository.loadSummary("a", one).getOrThrow()
        assertEquals(3, bench.host.count("latest"))
    }

    @Test
    fun aPartOfARowThatFailsKeepsWhatWasKnown() = bench { bench ->
        bench.host.latestRun = success(run)
        bench.host.openCount = success(CodePullRequestCount(3))
        bench.repository.loadSummary("a", one).getOrThrow()
        bench.host.latestRun = failure(AppError.Forbidden())
        bench.host.openCount = success(CodePullRequestCount(4))
        val summary = bench.repository.loadSummary("a", one, isForced = true).getOrThrow()
        assertEquals("1" to 4, summary.latestRun?.id to summary.openPullRequestCount)
        bench.host.latestRun = success(null)
        assertNull(
            bench.repository
                .loadSummary("a", one, isForced = true)
                .getOrThrow()
                .latestRun,
        )
    }

    @Test
    fun afterALimitTheHostIsLeftAlone() = bench { bench ->
        bench.host.latestRun = failure(AppError.RateLimited(5.minutes))
        assertIs<AppError.RateLimited>(bench.repository.loadSummary("a", one).errorOrNull())
        bench.host.latestRun = success(run)
        bench.fixture.clock.advanceBy(2.minutes)
        assertEquals(3.minutes, assertIs<AppError.RateLimited>(bench.repository.loadSummary("a", two).errorOrNull()).retryAfter)
        assertEquals(1, bench.host.calls.size)
        bench.fixture.clock.advanceBy(3.minutes)
        assertEquals(
            "1",
            bench.repository
                .loadSummary("a", two)
                .getOrThrow()
                .latestRun
                ?.id,
        )
    }

    @Test
    fun aMergeCountsDownWithoutAsking() = bench { bench ->
        bench.repository.recordMerge("a", one.id).getOrThrow()
        bench.host.openCount = success(CodePullRequestCount(1))
        bench.repository.refresh(bench.account).getOrThrow()
        bench.repository.loadSummary("a", one).getOrThrow()
        repeat(2) { bench.repository.recordMerge("a", one.id).getOrThrow() }
        assertEquals(
            0,
            bench
                .items()
                .first()
                .summary
                ?.openPullRequestCount,
        )
        // "100+" is not a count.
        bench.host.openCount = success(CodePullRequestCount(100, isLowerBound = true))
        bench.repository.loadSummary("a", one, isForced = true).getOrThrow()
        bench.repository.recordMerge("a", one.id).getOrThrow()
        assertEquals(
            100,
            bench
                .items()
                .first()
                .summary
                ?.openPullRequestCount,
        )
    }

    @Test
    fun importingTheLastOneMeansAllOfThem() = bench(listOf("northwind/one")) { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        assertEquals(1, bench.items().size)
        val reachable = bench.repository.reachable("a").getOrThrow()
        assertEquals(listOf(two, three), CodeRepositoryScope.notImported(reachable, bench.scope()))
        bench.repository.import("a", two, reachable).getOrThrow()
        assertEquals(listOf("northwind/one", "northwind/two"), bench.scope())
        assertEquals(listOf("one", "two"), bench.items().map { it.repository.name })
        bench.repository.import("a", three, reachable).getOrThrow()
        assertNull(bench.scope())
        assertEquals(2, bench.syncs)
    }

    @Test
    fun whatIsNoLongerImportedLeavesNothingBehind() = bench { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        bench.watch(one)
        bench.repository.loadSummary("a", one).getOrThrow()
        bench.repository.setFavorite("a", one.id, true).getOrThrow()
        bench.repository.stopImporting("a", one).getOrThrow()

        assertEquals(listOf("northwind/three", "northwind/two"), bench.scope())
        assertEquals(listOf("two", "three"), bench.items().map { it.repository.name })
        assertTrue(
            bench.repository
                .observeSnapshots()
                .first()
                .isEmpty(),
        )
        assertEquals(listOf("one") to 1, bench.removedHooks to bench.syncs)

        bench.repository.import("a", one, emptyList()).getOrThrow()
        val again = bench.items().last()
        assertTrue(again.isFavorite)
        assertNull(again.summary)
    }

    @Test
    fun withoutAConnectionTheStoredListIsEverything() = bench { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        bench.host.list = failure(AppError.Offline())
        bench.repository.stopImporting("a", two).getOrThrow()
        assertEquals(listOf("northwind/one", "northwind/three"), bench.scope())
    }

    @Test
    fun theLastRepositoryStays() = bench(listOf("northwind/one")) { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        val error = assertIs<AppError.Validation>(bench.repository.stopImporting("a", one).errorOrNull())
        assertEquals(CodeRepositoryRepository.LAST_REPOSITORY, error.field)
        assertEquals(1 to 0, bench.items().size to bench.syncs)
    }

    @Test
    fun aRenamedRepositoryKeepsWhatTheUserMarked() = bench(listOf("northwind/one", "northwind/two")) { bench ->
        bench.repository.refresh(bench.account).getOrThrow()
        bench.watch(one)
        bench.host.openCount = success(CodePullRequestCount(2))
        bench.repository.loadSummary("a", one).getOrThrow()
        bench.repository.setFavorite("a", one.id, true).getOrThrow()
        val renamed = one.copy(name = "first", fullPath = "northwind/first")
        bench.repository.repositoryChanged("a", one, renamed).getOrThrow()

        val item = bench.items().first()
        assertEquals(renamed, item.repository)
        assertTrue(item.isFavorite)
        assertEquals(2, item.summary?.openPullRequestCount)
        assertEquals(listOf("northwind/first", "northwind/two"), bench.scope())
        assertTrue(
            bench.repository
                .observeSnapshots()
                .first()
                .isEmpty(),
        )

        bench.repository.repositoryChanged("a", renamed, renamed.copy(summary = "Maps")).getOrThrow()
        assertEquals(
            "Maps" to 1,
            bench
                .items()
                .first()
                .repository.summary to bench.syncs,
        )
    }

    @Test
    fun aDeletedAccountGetsNothingBack() = bench { bench ->
        bench.fixture.database
            .accountDao()
            .delete("a")
        bench.repository.refresh(bench.account)
        bench.repository.loadSummary("a", one)
        assertTrue(bench.items().isEmpty())
        assertNull(bench.repository.fetchedAt("a"))
        assertIs<AppError.NotFound>(bench.repository.import("a", one, emptyList()).errorOrNull())
    }
}
