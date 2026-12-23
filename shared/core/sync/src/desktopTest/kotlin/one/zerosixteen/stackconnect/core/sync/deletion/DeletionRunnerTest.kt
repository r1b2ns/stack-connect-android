package one.zerosixteen.stackconnect.core.sync.deletion

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.database.AccountCleanupDao
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class DeletionRunnerTest {
    private val events = mutableListOf<AnalyticsEvent>()
    private val tracker = object : AnalyticsTracker {
        override fun track(event: AnalyticsEvent) {
            events += event
        }
    }

    private fun test(body: suspend TestScope.(DeletionFixture) -> Unit) =
        runTest { DeletionFixture(coroutineContext).use { body(it) } }

    private fun TestScope.runner(fixture: DeletionFixture, deleter: AccountDeleter = fixture.deleter()): DeletionRunner {
        val reset = fixture.reset(deleter)
        return DeletionRunner(deleter, reset, fixture.interrupted(deleter, reset), tracker, this, time = testScheduler.timeSource)
    }

    private suspend fun DeletionRunner.finished(): Deletion = current.first { it?.outcome != null }.let(::checkNotNull)

    @Test
    fun showsEachStepAndThenTheResult() = test { fixture ->
        val account = fixture.apple("a")
        val runner = runner(fixture)
        runner.current.test {
            assertNull(awaitItem())
            runner.delete(account, AnalyticsScreen.ACCOUNTS_LIST)
            val first = assertIs<Deletion.One>(awaitItem())
            assertEquals(0f, first.progress)
            assertEquals(0, first.account.currentStep)

            val end = assertIs<Deletion.One>(runner.finished())
            assertEquals(Deletion.Outcome.DELETED, end.outcome)
            assertEquals(1f, end.progress)
            assertEquals(2, end.account.result?.itemCount)
            cancelAndIgnoreRemainingEvents()
        }
        runner.close()
        assertNull(runner.current.value)
        val event = events.single()
        assertEquals("delete_account", event.text("action_name"))
        assertEquals("success", event.text("result"))
        assertEquals(ProviderType.APPLE.raw, event.text("kind"))
    }

    @Test
    fun showsForAtLeastASecond() = test { fixture ->
        val account = fixture.apple("a")
        val began = testScheduler.timeSource.markNow()
        val runner = runner(fixture)
        runner.delete(account, AnalyticsScreen.ACCOUNTS_LIST)
        runner.finished()
        assertEquals(1.seconds, began.elapsedNow())
    }

    @Test
    fun aSecondRequestIsIgnoredAndARunningOneCannotBeClosed() = test { fixture ->
        val first = fixture.apple("a")
        val second = fixture.apple("b")
        val gate = CompletableDeferred<Unit>()
        val slow = object : AccountHooks {
            override suspend fun count(account: AccountModel): Int = 1

            override suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks {
                gate.await()
                return RemovedHooks()
            }
        }
        val runner = runner(fixture, fixture.deleter(hooks = listOf(slow)))
        runner.delete(first, AnalyticsScreen.ACCOUNTS_LIST)
        runner.delete(second, AnalyticsScreen.ACCOUNTS_LIST)
        runner.close()
        assertEquals(
            "a",
            runner.current.value
                ?.accounts
                ?.single()
                ?.account
                ?.id,
        )
        // The process could die here: the record says what to finish.
        fixture.preferences.observe(PreferenceKeys.pendingAccountDeletion).first { it == "a" }
        gate.complete(Unit)
        runner.finished()
        assertEquals(
            listOf("b"),
            fixture.database
                .accountDao()
                .all()
                .map { it.id },
        )
        assertEquals("", fixture.preferences.get(PreferenceKeys.pendingAccountDeletion))
    }

    @Test
    fun saysWhetherAnythingWasDeletedAndTriesAgain() = test { fixture ->
        val account = fixture.apple("a")
        var isBroken = true
        val cleanup = object : AccountCleanupDao by fixture.database.accountCleanupDao() {
            override suspend fun versionCount(accountId: String): Int =
                if (isBroken) throw SQLiteException("damaged") else fixture.database.accountCleanupDao().versionCount(accountId)
        }
        val runner = runner(fixture, fixture.deleter(cleanup))
        runner.delete(account, AnalyticsScreen.ACCOUNT_DETAIL)
        assertEquals(Deletion.Outcome.NOTHING_DELETED, runner.finished().outcome)

        isBroken = false
        runner.retry()
        assertNull(runner.current.value?.outcome)
        assertEquals(Deletion.Outcome.DELETED, runner.finished().outcome)
        assertEquals(listOf("failure", "success"), events.map { it.text("result") })
    }

    @Test
    fun anAccountThatStaysIsSaidToStay() = test { fixture ->
        val account = fixture.apple("a")
        fixture.refuseToDeleteAccounts()
        val runner = runner(fixture)
        runner.delete(account, AnalyticsScreen.ACCOUNTS_LIST)
        assertEquals(Deletion.Outcome.ACCOUNT_KEPT, runner.finished().outcome)
    }

    @Test
    fun aWebhookLeftBehindIsAWarning() = test { fixture ->
        val account = fixture.account("g", ProviderType.GITHUB)
        fixture.hooks.targets = 1
        fixture.hooks.removed = RemovedHooks(1, listOf(WebhookLeftover("northwind/trailhead")))
        val runner = runner(fixture)
        runner.delete(account, AnalyticsScreen.ACCOUNTS_LIST)
        val end = runner.finished()
        assertEquals(Deletion.Outcome.DELETED_WITH_LEFTOVERS, end.outcome)
        assertEquals(listOf("northwind/trailhead"), end.leftovers.map { it.second.name })
    }

    @Test
    fun deletesEveryAccountAndTheRest() = test { fixture ->
        fixture.apple("a")
        fixture.play("b")
        val runner = runner(fixture)
        val progress = mutableListOf<Float>()
        runner.current.test {
            runner.deleteAll(AnalyticsScreen.SETTINGS)
            do {
                val deletion = awaitItem()
                deletion?.let { progress += it.progress }
            } while (deletion?.outcome == null)
        }
        val end = assertIs<Deletion.All>(runner.current.value)
        assertEquals(Deletion.Outcome.DELETED, end.outcome)
        assertEquals(2, end.accounts.count { it.result != null })
        assertEquals(1f, progress.last())
        assertTrue(
            fixture.database
                .accountDao()
                .all()
                .isEmpty(),
        )
        assertEquals("", fixture.preferences.get(PreferenceKeys.pendingAccountDeletion))
        assertEquals("delete_all_accounts", events.single().text("action_name"))
    }

    @Test
    fun aResetThatFailsSaysSo() = test { fixture ->
        fixture.apple("a")
        fixture.refuseToDeleteAccounts()
        val runner = runner(fixture)
        runner.deleteAll(AnalyticsScreen.SETTINGS)
        assertEquals(Deletion.Outcome.RESET_FAILED, runner.finished().outcome)
    }

    private fun AnalyticsEvent.text(key: String): String? =
        (parameters[key] as? AnalyticsValue.Text)?.value
}
