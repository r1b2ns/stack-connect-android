package one.zerosixteen.stackconnect.core.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SyncServiceTest {
    private class ScriptedSync : AccountSync {
        val calls = mutableListOf<String>()
        var answer: suspend (AccountModel, SyncMode) -> SyncChange = { account, _ ->
            SyncChange(loadedApps = listOf(SyncChange.LoadedApps(account.providerType, 2)))
        }

        override fun supports(provider: ProviderType) = provider != ProviderType.FIREBASE

        override suspend fun sync(account: AccountModel, mode: SyncMode): SyncChange {
            calls += account.id
            return answer(account, mode)
        }
    }

    private class ScriptedStep(override val phase: PostSyncPhase, private val log: MutableList<String>) : PostSyncStep {
        var work: suspend () -> Unit = {}

        override suspend fun run(mode: SyncMode, changes: SyncChange) {
            work()
            log += phase.name
        }
    }

    private class Notifications(private val log: MutableList<String>) : SyncNotifications {
        val shown = mutableListOf<SyncChange>()
        var pushedAppIds = emptySet<String>()

        override suspend fun withoutPushed(changes: List<SyncChange.StatusChange>) = changes.filterNot { it.appId in pushedAppIds }

        override suspend fun show(changes: SyncChange) {
            shown += changes
            log += "NOTIFICATIONS"
        }
    }

    private class Bench(test: TestScope) {
        val fixture = SyncFixture(test.coroutineContext)
        val sync = ScriptedSync()
        val log = mutableListOf<String>()
        val steps = PostSyncPhase.entries.associateWith { ScriptedStep(it, log) }
        val notifications = Notifications(log)
        val connectivity = FakeConnectivity()
        val analytics = RecordingAnalytics()
        var expired = emptySet<String>()
        val dependencies = SyncDependencies(
            accounts = fixture.database.accountDao(),
            syncs = listOf(sync),
            steps = steps.values.toList(),
            notifications = notifications,
            expiredSessions = { it.id in expired },
            connectivity = connectivity,
            analytics = analytics,
            firstAppsLoaded = FirstAppsLoaded(FakePreferenceStore(), analytics),
            clock = fixture.clock,
            timeSource = test.testScheduler.timeSource,
        )
        val service = SyncService(dependencies, test.backgroundScope)
        val state get() = service.state.value
        val lastRun get() = checkNotNull(service.state.value.lastRun)
    }

    private fun bench(test: suspend TestScope.(Bench) -> Unit) = runTest {
        val bench = Bench(this)
        bench.fixture.use { test(bench) }
    }

    private val news = SyncChange(statusChanges = listOf(SyncChange.StatusChange("a", "1", "Skylight", AppStoreState.IN_REVIEW)))
    private val background = SyncRequest(SyncMode.LIGHTWEIGHT)

    @Test
    fun withoutAccountsTheRunSucceeds() = bench { bench ->
        assertEquals(SyncState(), bench.state)
        bench.service.sync().join()
        assertEquals(bench.fixture.clock.now(), bench.state.lastSyncedAt)
        assertTrue(bench.lastRun.hasSucceeded)
        assertEquals(0f, bench.state.progress)
        assertFalse(bench.state.isSyncing)
        assertEquals(PostSyncPhase.entries.map { it.name }, bench.log)
    }

    @Test
    fun onlyAccountsWithASyncAreSynced() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.fixture.account("f", ProviderType.FIREBASE)
        bench.service.sync().join()
        assertEquals(listOf("a"), bench.sync.calls)
        assertEquals(1, bench.state.accountCount)
    }

    @Test
    fun offlineNothingStarts() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.connectivity.isOnline.value = false
        bench.service.sync().join()
        assertEquals(SyncState(), bench.state)
        assertTrue(bench.sync.calls.isEmpty())
    }

    @Test
    fun aFailedAccountDoesNotStopTheOthers() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.fixture.account("g", ProviderType.GOOGLE_PLAY)
        bench.fixture.account("h", ProviderType.GITHUB)
        bench.sync.answer = { account, _ ->
            when (account.id) {
                "a" -> SyncChange.failed("a", AnalyticsErrorCategory.NETWORK)
                "h" -> error("a bug")
                else -> SyncChange()
            }
        }
        bench.service.sync().join()
        assertEquals(3, bench.state.completedAccountCount)
        assertEquals(1f, bench.state.progress)
        assertTrue(bench.state.accountsInProgress.isEmpty())
        // Repositories are not store accounts.
        assertEquals(2 to 1, bench.lastRun.accountCount to bench.lastRun.failedAccountCount)
        assertEquals(1, bench.lastRun.syncedAccountCount)
        assertFalse(bench.lastRun.hasSucceeded)
        assertEquals(AnalyticsErrorCategory.NETWORK, bench.lastRun.errorCategory)
        assertNull(bench.lastRun.error)
    }

    @Test
    fun aTimeoutInsideAnAccountIsItsOwnFailure() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { _, _ -> withTimeout(10.milliseconds) { awaitCancellation() } }
        bench.service.sync().join()
        assertEquals(1, bench.lastRun.failedAccountCount)
    }

    @Test
    fun atMostFourAccountsAtOnce() = bench { bench ->
        repeat(6) { bench.fixture.account("$it", ProviderType.APPLE) }
        bench.sync.answer = { _, _ ->
            delay(1.seconds)
            SyncChange()
        }
        val job = bench.service.sync()
        advanceTimeBy(500.milliseconds)
        assertEquals(4, bench.state.accountsInProgress.size)
        assertEquals(mapOf(ProviderType.APPLE to 4), bench.state.inProgressCounts)
        advanceTimeBy(1.seconds)
        assertEquals(4f / 6, bench.state.progress)
        job.join()
        assertEquals(6, bench.sync.calls.size)
    }

    @Test
    fun aSecondCallJoinsTheRunAndALaterOneStartsAnother() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        val first = bench.service.sync()
        assertEquals(first, bench.service.sync())
        first.join()
        bench.service.sync().join()
        assertEquals(2, bench.sync.calls.size)
    }

    @Test
    fun syncAgainRunsOnceAfterTheRunInProgress() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { _, _ ->
            delay(1.seconds)
            SyncChange()
        }
        bench.service.syncAgain().join()
        assertEquals(1, bench.sync.calls.size, "Nothing was running: it starts right away")
        val run = bench.service.sync()
        val again = bench.service.syncAgain()
        assertEquals(again, bench.service.syncAgain())
        run.join()
        again.join()
        assertEquals(3, bench.sync.calls.size)
        runCurrent()
        // During the follow-up run, one more can be asked for.
        bench.service.sync()
        bench.service.syncAgain().join()
        assertEquals(5, bench.sync.calls.size)
    }

    /** Whether coming to the front [after] this long starts a sync. */
    private suspend fun Bench.syncsOnReturn(after: Duration = Duration.ZERO): Boolean {
        fixture.clock.advanceBy(after)
        val before = sync.calls.size
        service.syncOnForeground().join()
        return sync.calls.size > before
    }

    @Test
    fun aColdStartSyncs() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        assertTrue(bench.syncsOnReturn())
        val nextProcess = SyncService(bench.dependencies, backgroundScope)
        nextProcess.syncOnForeground().join()
        assertEquals(2, bench.sync.calls.size, "What the last process synced does not count")
    }

    @Test
    fun aReturnSyncsOnceEveryFiveMinutes() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        assertTrue(bench.syncsOnReturn())
        assertFalse(bench.syncsOnReturn(after = 5.minutes - 1.milliseconds))
        assertTrue(bench.syncsOnReturn(after = 1.milliseconds), "Exactly five minutes")
        assertFalse(bench.syncsOnReturn(after = 1.minutes))
        assertTrue(bench.syncsOnReturn(after = (-1).minutes - 1.seconds), "The clock was set back")
    }

    @Test
    fun aRefreshByHandIsImmediateAndCounts() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        assertTrue(bench.syncsOnReturn())
        bench.fixture.clock.advanceBy(4.minutes)
        bench.service.sync(SyncRequest(trigger = SyncTrigger.MANUAL)).join()
        assertEquals(2, bench.sync.calls.size)
        assertFalse(bench.syncsOnReturn(after = 4.minutes))
        assertTrue(bench.syncsOnReturn(after = 1.minutes))
    }

    @Test
    fun aFailedSyncIsTriedAgainOnTheNextReturn() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { account, _ -> SyncChange.failed(account.id, AnalyticsErrorCategory.NETWORK) }
        assertTrue(bench.syncsOnReturn())
        assertTrue(bench.syncsOnReturn())
        bench.sync.answer = { _, _ -> SyncChange() }
        assertTrue(bench.syncsOnReturn())
        assertFalse(bench.syncsOnReturn())
        bench.fixture.clock.advanceBy(5.minutes)
        bench.connectivity.isOnline.value = false
        assertFalse(bench.syncsOnReturn())
        bench.connectivity.isOnline.value = true
        assertTrue(bench.syncsOnReturn(), "Nothing had started without a connection")
    }

    @Test
    fun anAccountWithoutAccessDoesNotSyncTheOthersOnEveryReturn() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.fixture.account("g", ProviderType.GOOGLE_PLAY)
        bench.sync.answer = { account, _ ->
            if (account.id == "a") SyncChange.failed("a", AnalyticsErrorCategory.INVALID_CREDENTIALS) else SyncChange()
        }
        assertTrue(bench.syncsOnReturn())
        assertFalse(bench.syncsOnReturn(after = 1.minutes))
    }

    @Test
    fun theBackgroundDoesNotHoldTheSyncOfAReturn() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.service.sync(background).join()
        assertTrue(bench.syncsOnReturn())
        assertFalse(bench.syncsOnReturn())
        bench.service.sync(background).join()
        assertEquals(3, bench.sync.calls.size, "The background has no such limit")
    }

    @Test
    fun aChangedAccountIsNeverHeldBack() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        assertTrue(bench.syncsOnReturn())
        bench.service.syncAgain().join()
        assertEquals(2, bench.sync.calls.size)
        assertFalse(bench.syncsOnReturn())
        bench.connectivity.isOnline.value = false
        bench.service.syncAgain().join()
        assertEquals(2, bench.sync.calls.size)
        bench.connectivity.isOnline.value = true
        assertTrue(bench.syncsOnReturn(), "It was changed without a connection")
    }

    @Test
    fun theBackgroundSkipsAccountsThatHaveToSignIn() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.fixture.account("b", ProviderType.APPLE)
        bench.expired = setOf("a")
        bench.service.sync(background).join()
        assertEquals(listOf("b"), bench.sync.calls)
        bench.service.sync().join()
        assertEquals(listOf("b", "a", "b"), bench.sync.calls)
    }

    @Test
    fun onlyTheBackgroundNotifies() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { _, _ -> news }
        bench.service.sync().join()
        assertTrue(bench.notifications.shown.isEmpty())
        bench.log.clear()
        bench.service.sync(background).join()
        assertEquals(listOf(news), bench.notifications.shown)
        assertEquals(PostSyncPhase.entries.map { it.name } + "NOTIFICATIONS", bench.log)
        bench.notifications.pushedAppIds = setOf("1")
        bench.service.sync(background).join()
        assertEquals(1, bench.notifications.shown.size, "The relay already sent a push for it")
    }

    @Test
    fun atTheDeadlineTheFinishedAccountsCount() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.fixture.account("slow", ProviderType.GOOGLE_PLAY)
        bench.sync.answer = { account, _ ->
            // Not even an account that ignores being cancelled can hold the run.
            if (account.id == "slow") withContext(NonCancellable) { delay(60.seconds) }
            news
        }
        bench.service.sync(background.copy(timeout = 5.seconds)).join()
        assertEquals(5_000, currentTime)
        assertEquals(listOf(news), bench.notifications.shown)
        assertEquals(listOf("NOTIFICATIONS"), bench.log, "No time left for the rest")
        assertTrue(bench.lastRun.hasTimedOut)
        assertEquals(2 to 1, bench.lastRun.accountCount to bench.lastRun.unfinishedAccountCount)
        assertTrue(bench.state.accountsInProgress.isEmpty())
        advanceTimeBy(60.seconds)
        assertEquals(1, bench.state.completedAccountCount, "A late account does not touch the state")
    }

    @Test
    fun withADeadlineTheNotificationsComeFirst() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { _, _ -> news }
        bench.service.sync(background.copy(timeout = 5.seconds)).join()
        assertEquals(listOf("NOTIFICATIONS", "WIDGETS", "DELIVERIES", "PUSH", "WIDGET_ICONS"), bench.log)
        assertTrue(bench.lastRun.hasSucceeded)
    }

    @Test
    fun aSlowStepStopsAtTheDeadline() = bench { bench ->
        bench.steps.getValue(PostSyncPhase.DELIVERIES).work = { awaitCancellation() }
        bench.service.sync(background.copy(timeout = 5.seconds)).join()
        assertEquals(5_000, currentTime)
        assertEquals(listOf("WIDGETS"), bench.log)
    }

    @Test
    fun aBrokenStepDoesNotStopTheNext() = bench { bench ->
        bench.steps.getValue(PostSyncPhase.WIDGETS).work = { error("a bug") }
        bench.service.sync().join()
        assertEquals(listOf("WIDGET_ICONS", "DELIVERIES", "PUSH"), bench.log)
    }

    @Test
    fun aPushJoinsARunButWaitsOnlyUntilItsDeadline() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        bench.sync.answer = { _, _ ->
            delay(30.seconds)
            news
        }
        val run = bench.service.sync()
        val push = bench.service.sync(background.copy(timeout = 5.seconds))
        push.join()
        assertEquals(5_000, currentTime)
        assertTrue(run.isActive)
        run.join()
        assertEquals(listOf(news), bench.notifications.shown, "The push asked for notifications")
        bench.service.sync().join()
        assertEquals(1, bench.notifications.shown.size, "Only for that run")
    }

    @Test
    fun everyRunIsReportedOnce() = bench { bench ->
        bench.fixture.account("a", ProviderType.APPLE)
        launch { bench.service.sync(SyncRequest(trigger = SyncTrigger.MANUAL)).join() }.join()
        val (sync, firstApps) = bench.analytics.events.partition { it.isAction(AnalyticsAction.SYNC) }
        val details = mapOf(
            "trigger" to "manual".analytics,
            "duration_bucket" to "under_5s".analytics,
            "count" to 1.analytics,
            "failed_count" to 0.analytics,
        )
        assertEquals(
            listOf(AnalyticsEvent.action(AnalyticsAction.SYNC, AnalyticsResult.SUCCESS, AnalyticsScreen.HOME, details)),
            sync,
        )
        assertEquals(1, firstApps.size)
        bench.analytics.events.clear()
        bench.sync.answer = { account, _ -> SyncChange.failed(account.id, AnalyticsErrorCategory.FORBIDDEN) }
        bench.service.sync(background).join()
        val failed = bench.analytics.events.single()
        assertEquals("background".analytics, failed.parameters["trigger"])
        assertEquals("failure".analytics, failed.parameters["result"])
        assertEquals("forbidden".analytics, failed.parameters["error_category"])
        assertNull(failed.parameters["screen_name"])
    }

    @Test
    fun theDominantFailureIsTheMostFrequentThenTheFirstByName() {
        fun change(vararg categories: AnalyticsErrorCategory) =
            SyncChange(failures = categories.withIndex().associate { "${it.index}" to it.value })
        assertNull(change().dominantFailure)
        val network = AnalyticsErrorCategory.NETWORK
        val server = AnalyticsErrorCategory.SERVER
        assertEquals(server, change(network, server, server).dominantFailure)
        assertEquals(network, change(server, network).dominantFailure)
    }

    private fun AnalyticsEvent.isAction(action: AnalyticsAction) = parameters["action_name"] == action.value.analytics
}
