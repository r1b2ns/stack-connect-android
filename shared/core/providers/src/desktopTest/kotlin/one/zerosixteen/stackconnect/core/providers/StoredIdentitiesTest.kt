package one.zerosixteen.stackconnect.core.providers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class StoredIdentitiesTest {
    private val secrets = FakeSecretStore()
    private val database = createInMemoryDatabase(Dispatchers.Default)
    private val accounts = database.accountDao()
    private val identities = StoredIdentities(accounts, secrets)

    private fun key(email: String, id: String = "k1") =
        """{"type":"service_account","client_email":"$email","private_key_id":"$id","private_key":"pem"}"""

    private suspend fun save(id: String, name: String, type: ProviderType) =
        accounts.save(AccountModel(id, name, type, Instant.fromEpochMilliseconds(0)).toEntity())

    @Test
    fun anotherKeyOfTheSameServiceAccountIsTheSameAccount() = runTest {
        save("p", "Play", ProviderType.GOOGLE_PLAY)
        save("f", "Firebase", ProviderType.FIREBASE)
        secrets.writeObject(SecretKeys.credentials("p"), GooglePlayCredentials(key("Bot@example.iam.gserviceaccount.com")))
        secrets.writeObject(SecretKeys.credentials("f"), GooglePlayCredentials(key("other@example.iam.gserviceaccount.com")))
        assertEquals("p", identities.playAccountUsing(key("bot@example.iam.gserviceaccount.com", id = "k2"))?.id)
        assertNull(identities.playAccountUsing(key("other@example.iam.gserviceaccount.com")))
        assertNull(identities.playAccountUsing("not json"))
    }

    @Test
    fun accountsThatShareAKeyAreNamedTogether() = runTest {
        val names = StoredAuditAccountNames(accounts, identities)
        save("a", "Northwind", ProviderType.APPLE)
        save("b", "Contoso", ProviderType.APPLE)
        for (id in listOf("a", "b")) secrets.writeObject(SecretKeys.credentials(id), AppleCredentials("Issuer-1", "KEY", "pem"))
        assertEquals("Contoso, Northwind", names.nameOf("ISSUER-1"))
        assertEquals("Contoso", names.nameOf("b"))
        assertNull(names.nameOf("nobody"))

        save("b", "Fabrikam", ProviderType.APPLE)
        assertEquals("Fabrikam, Northwind", names.nameOf("issuer-1"))
    }
}
