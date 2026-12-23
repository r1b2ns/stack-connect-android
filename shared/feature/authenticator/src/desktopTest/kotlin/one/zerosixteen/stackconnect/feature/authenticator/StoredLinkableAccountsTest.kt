package one.zerosixteen.stackconnect.feature.authenticator

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.feature.authenticator.data.StoredLinkableAccounts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class StoredLinkableAccountsTest {
    @Test
    fun accountsComeByProviderThenName() = runTest {
        val database = createInMemoryDatabase(Dispatchers.IO)
        val accounts = listOf(
            "Repovale" to ProviderType.GITLAB,
            "kestrel" to ProviderType.APPLE,
            "Sparkhollow" to ProviderType.FIREBASE,
            "Northwind" to ProviderType.APPLE,
            "Basalt" to ProviderType.GOOGLE_PLAY,
        )
        accounts.forEach { (name, provider) ->
            database.accountDao().save(AccountModel(name, name, provider, Instant.fromEpochSeconds(0)).toEntity())
        }

        val names = StoredLinkableAccounts(database.accountDao()).accounts.first().map { it.name }

        assertEquals(listOf("kestrel", "Northwind", "Basalt", "Sparkhollow", "Repovale"), names)
        database.close()
    }
}
