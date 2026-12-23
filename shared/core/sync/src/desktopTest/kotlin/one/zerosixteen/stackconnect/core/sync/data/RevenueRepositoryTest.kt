package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.days

class RevenueRepositoryTest {
    private val clock = FixedClock()

    private fun event(id: String, daysAgo: Int, accountId: String = "a") = RevenueEvent(
        id = id,
        provider = RevenueEventProvider.APP_STORE,
        accountId = accountId,
        appId = "1",
        kind = RevenueEventKind.PURCHASE,
        date = clock.now() - daysAgo.days,
    )

    @Test
    fun anAlertIsKeptOnceForThirtyDays() = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        database.accountDao().save(AccountModel("a", "Northwind Labs", ProviderType.APPLE, createdAt = clock.now()).toEntity())
        val revenue = RevenueRepository(database.revenueEventDao(), database.pushDao(), clock)

        revenue.record(listOf(event("new", 0), event("old", 31), event("older", 5)))
        revenue.record(listOf(event("new", 2)))
        assertEquals(
            listOf("new" to clock.now(), "older" to clock.now() - 5.days),
            revenue.observe("a", "1").first().map { it.id to it.date },
        )

        // The account was removed while the alert was on its way.
        assertIs<Outcome.Success<Unit>>(revenue.record(listOf(event("orphan", 0, accountId = "gone"))))
        database.close()
    }

    @Test
    fun alertsAreOnForOneAppOfTheAppStoreAndForAllOfGooglePlay() = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        listOf("a" to ProviderType.APPLE, "g" to ProviderType.GOOGLE_PLAY).forEach { (id, provider) ->
            database.accountDao().save(AccountModel(id, "Northwind Labs", provider, createdAt = clock.now()).toEntity())
        }
        val hooks = listOf("a" to PushHookKind.APP_STORE_REVENUE, "g" to PushHookKind.GOOGLE_PLAY_REVENUE)
        hooks.forEach { (id, kind) ->
            database.pushDao().saveHook(
                PushHook("hook-$id", kind, id, listOf(PushHookApp("1", "Trailhead")), enabledAt = clock.now()).toEntity(),
            )
        }
        val revenue = RevenueRepository(database.revenueEventDao(), database.pushDao(), clock)
        assertEquals(true, revenue.observeAlertsOn(RevenueEventProvider.APP_STORE, "a", "1").first())
        assertEquals(false, revenue.observeAlertsOn(RevenueEventProvider.APP_STORE, "a", "2").first())
        assertEquals(true, revenue.observeAlertsOn(RevenueEventProvider.GOOGLE_PLAY, "g", "2").first())
        assertEquals(false, revenue.observeAlertsOn(RevenueEventProvider.GOOGLE_PLAY, "a", "1").first())
        database.close()
    }
}
