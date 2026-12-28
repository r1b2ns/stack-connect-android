package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionGroupModel
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The entry of an app shows the last known answer at once. Only a real answer changes it: no subscriptions, a key without
 * the role and a connection without the capability hide it; a failed check keeps it.
 */
class OfferCodeAvailabilityTest {
    private var answer: Outcome<List<SubscriptionGroupModel>> = Outcome.Success(listOf(group(withSubscription = true)))

    private val connection = object : AppStoreConnection by unused() {
        override suspend fun subscriptionGroups(appId: String) = answer
    }

    private val connections = object : AccountConnections by unused() {
        override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> = Outcome.Success(connection)
    }

    private val monthly = SubscriptionModel("s", "Monthly", "com.example.monthly", "ONE_MONTH", null)

    private fun group(withSubscription: Boolean) = SubscriptionGroupModel(
        id = "g",
        name = "Trail passes",
        subscriptions = if (withSubscription) listOf(monthly) else emptyList(),
    )

    private suspend fun SyncFixture.stored(repository: AppStoreOfferCodeRepository) = repository.observeOffered(ACCOUNT, APP).first()

    private fun fixtureTest(test: suspend SyncFixture.(AppStoreOfferCodeRepository) -> Unit) = runTest {
        SyncFixture(coroutineContext).use { fixture ->
            fixture.account(ACCOUNT, ProviderType.APPLE)
            fixture.test(AppStoreOfferCodeRepository(connections, fixture.caches))
        }
    }

    @Test
    fun nothingIsKnownBeforeTheFirstAnswer() = fixtureTest { repository ->
        assertNull(stored(repository))
    }

    @Test
    fun anAppWithSubscriptionsIsRemembered() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(true, stored(repository))
    }

    @Test
    fun aFailedCheckKeepsTheLastAnswer() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        answer = Outcome.Failure(AppError.Offline())
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(true, stored(repository))
        answer = Outcome.Failure(AppError.Server(500))
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(true, stored(repository))
    }

    @Test
    fun anAppWithoutSubscriptionsHidesTheEntry() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        answer = Outcome.Success(listOf(group(withSubscription = false)))
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(false, stored(repository))
    }

    @Test
    fun aKeyWithoutTheRoleHidesTheEntry() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        answer = Outcome.Failure(AppError.Forbidden())
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(false, stored(repository))
    }

    @Test
    fun withoutTheCapabilityTheEntryIsHidden() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        answer = Outcome.Failure(AppError.Unsupported("This account does not offer it"))
        repository.refreshOffered(ACCOUNT, APP)
        assertEquals(false, stored(repository))
    }

    @Test
    fun theAnswerGoesWithTheAccount() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        database.accountDao().delete(ACCOUNT)
        assertNull(stored(repository))
    }

    @Test
    fun theAnswerGoesWithAReset() = fixtureTest { repository ->
        repository.refreshOffered(ACCOUNT, APP)
        database.maintenanceDao().deleteEverything()
        assertNull(stored(repository))
    }

    private companion object {
        const val ACCOUNT = "northwind"
        const val APP = "app"
    }
}
