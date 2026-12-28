package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.CustomCodeModel
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

/** App Store Connect refused a custom code for 10 people and took one for 500: a limit it refuses is never sent. */
class OfferCodeLimitsTest {
    private val sent = mutableListOf<Int>()

    private val connection = object : AppStoreConnection by unused() {
        override suspend fun createCustomCode(offerCodeId: String, code: String, redemptionLimit: Int, expirationDate: LocalDate?) =
            Outcome.Success(CustomCodeModel("cc", code, redemptionLimit, null, null, isActive = true)).also { sent += redemptionLimit }
    }

    private val connections = object : AccountConnections by unused() {
        override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> = Outcome.Success(connection)
    }

    private val account = AccountModel("northwind", "Northwind", ProviderType.APPLE, Instant.fromEpochSeconds(0))

    @Test
    fun aRedemptionLimitOutsideFiveHundredToTwentyFiveThousandIsRefused() = runTest {
        SyncFixture(coroutineContext).use { fixture ->
            val repository = AppStoreOfferCodeRepository(connections, fixture.caches)
            for (limit in listOf(10, 499, 25_001)) {
                assertIs<AppError.Validation>(repository.createCustomCode(account, "offer", "TRAILS$limit", limit, null).errorOrNull())
            }
            for (limit in listOf(500, 25_000)) {
                assertIs<Outcome.Success<CustomCodeModel>>(repository.createCustomCode(account, "offer", "TRAILS$limit", limit, null))
            }
            assertEquals(listOf(500, 25_000), sent)
        }
    }
}
