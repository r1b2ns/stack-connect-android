package one.zerosixteen.stackconnect.core.now

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheBlobDao
import one.zerosixteen.stackconnect.core.database.CacheBlobEntity
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.deliveries.DeliveryBuildPolling
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class NowLiveRefresherTest {
    private class MemoryDao : CacheBlobDao {
        private val rows = MutableStateFlow<Map<Pair<String, String>, CacheBlobEntity>>(emptyMap())

        override fun observe(typeName: String, identifier: String): Flow<CacheBlobEntity?> = rows.map { it[typeName to identifier] }

        override suspend fun find(typeName: String, identifier: String) = rows.value[typeName to identifier]

        override fun observeType(typeName: String) = rows.map { all -> all.values.filter { it.typeName == typeName } }

        override suspend fun ofAccount(typeName: String, accountId: String) =
            rows.value.values.filter { it.typeName == typeName && it.accountId == accountId }

        override suspend fun save(blobs: List<CacheBlobEntity>) = rows.update { all ->
            all +
                blobs.associateBy { it.typeName to it.identifier }
        }

        override suspend fun delete(typeName: String, identifier: String) = rows.update { it - (typeName to identifier) }

        override suspend fun deleteOfAccount(typeName: String, accountId: String) =
            rows.update { all -> all.filterValues { it.typeName != typeName || it.accountId != accountId } }
    }

    private class Builds(var isProcessing: Boolean = false) : DeliveryBuildPolling {
        var polls = 0

        override suspend fun processing(now: Instant) = isProcessing

        override suspend fun poll(now: Instant): Boolean {
            polls++
            return false
        }
    }

    private val isActive = MutableStateFlow(true)
    private val syncEnds = MutableStateFlow<Instant?>(null)
    private val builds = Builds()
    private val asked = mutableListOf<String>()
    private var answer: Outcome<CodePipelineRun?> = Outcome.Success(run("1"))

    private suspend fun TestScope.follow(vararg runs: CodePipelineRun): Pair<CacheStore, Job> {
        val clock = object : Clock {
            override fun now() = now + currentTime.milliseconds
        }
        val caches = CacheStore(MemoryDao(), clock)
        val stored = snapshot(*runs)
        val _ = caches.save(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(GITHUB, stored.repository.id), stored, GITHUB)
        val refresher = NowLiveRefresher(
            source = { _, _, id ->
                asked += id
                answer
            },
            builds = builds,
            caches = caches,
            conditions = NowLiveRefresher.Conditions(isActive, FakeConnectivity(), syncEnds),
            clock = clock,
        )
        val job = backgroundScope.launch { refresher.follow() }
        runCurrent()
        return caches to job
    }

    @Test
    fun aLiveRunIsAskedEvery30SecondsUntilItEnds() = runTest {
        val (caches, _) = follow(run("1"), run("2", CodePipelineConclusion.SUCCEEDED))
        assertEquals(emptyList(), asked, "The sync has just read it")
        advanceTimeBy(61.seconds)
        assertEquals(listOf("1", "1"), asked)
        answer = Outcome.Success(run("1", CodePipelineConclusion.FAILED))
        advanceTimeBy(300.seconds)
        assertEquals(3, asked.size)
        val id = CacheIds.codeHostRepository(GITHUB, repository().id)
        val runs = caches.find(CacheTypes.codeHostRepository, id)?.runs.orEmpty()
        assertEquals(listOf(CodePipelineConclusion.FAILED, CodePipelineConclusion.SUCCEEDED), runs.map { it.conclusion })
    }

    @Test
    fun nothingIsAskedInTheBackground() = runTest {
        val _ = follow(run("1"))
        isActive.value = false
        advanceTimeBy(300.seconds)
        assertEquals(emptyList(), asked)
        isActive.value = true
        advanceTimeBy(31.seconds)
        assertEquals(listOf("1"), asked)
    }

    @Test
    fun aRateLimitEndsItUntilTheNextSync() = runTest {
        answer = Outcome.Failure(AppError.RateLimited())
        val _ = follow(run("1"))
        advanceTimeBy(300.seconds)
        assertEquals(1, asked.size)
        syncEnds.value = now + currentTime.milliseconds
        advanceTimeBy(31.seconds)
        assertEquals(2, asked.size)
    }

    @Test
    fun aBuildThatProcessesIsAskedEvery2Minutes() = runTest {
        builds.isProcessing = true
        val _ = follow()
        advanceTimeBy(241.seconds)
        assertEquals(2, builds.polls)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun leavingTheScreenStopsIt() = runTest {
        val (_, job) = follow(run("1"))
        job.cancel()
        advanceTimeBy(300.seconds)
        assertEquals(emptyList(), asked)
    }
}
