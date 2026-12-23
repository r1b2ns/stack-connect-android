package one.zerosixteen.stackconnect.core.backup.transfer

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.backup.BackupFixture
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.AppleWebSessionReference
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.add
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CredentialValidatorTest {
    private fun test(body: suspend BackupFixture.() -> Unit) = runTest { BackupFixture(coroutineContext).use { it.body() } }

    private suspend fun BackupFixture.check(provider: ProviderType, vararg values: Pair<String, String>) =
        validator.check(values.toMap(), provider, "Any", accounts.all().filter { it.providerType == provider }, allowsCodeHosts = true)

    @Test
    fun readsWhatAFileCanCarry() = test {
        suspend fun values(account: AccountModel) = assertIs<TransferCredentials.Available>(credentialReader.read(account)).values
        assertEquals(mapOf("issuerID" to "issuer", "privateKeyID" to "KEYID", "privateKey" to "key-a"), values(apple("a")))
        assertEquals(mapOf("serviceAccountJSON" to BackupFixture.serviceAccount("p@example.com")), values(play("p")))
        assertEquals(mapOf("host" to "github", "token" to "token-g"), values(gitHub("g")))

        val azure = AccountModel("z", "Azure", ProviderType.AZURE_DEV_OPS, clock.now(), authMethod = AccountAuthMethod.ACCESS_TOKEN)
        accounts.add(azure, CodeHostCredentials(CodeHostKind.AZURE_DEV_OPS, "t", organization = "contoso"))
        assertEquals(mapOf("host" to "azureDevOps", "token" to "t", "organization" to "contoso"), values(azure))
    }

    @Test
    fun aPersonalLoginNeverLeavesTheDevice() = test {
        val apple = apple("a")
        accounts.add(apple, AppleCredentials("", "", "", AppleWebSessionReference("ada@example.com", 1, "Team")))
        assertIs<TransferCredentials.PersonalLogin>(credentialReader.read(apple))
        assertIs<TransferCredentials.PersonalLogin>(credentialReader.read(apple.copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)))
        val play = play("p")
        accounts.add(play, GooglePlayCredentials("", googleLoginId = "login"))
        assertIs<TransferCredentials.PersonalLogin>(credentialReader.read(play))
    }

    @Test
    fun whatCannotBeReadIsMissing() = test {
        val apple = apple("a")
        val gitHub = gitHub("g")
        assertIs<TransferCredentials.Missing>(credentialReader.read(apple.copy(id = "gone")))
        assertIs<TransferCredentials.Missing>(credentialReader.read(gitHub.copy(providerType = ProviderType.GITLAB)))
        secrets.unreadable = SecretRead.Reason.LOCKED
        assertIs<TransferCredentials.Missing>(credentialReader.read(apple))
    }

    @Test
    fun checksTheShapeOfEachService() = test {
        assertIs<CredentialCheck.Valid>(check(ProviderType.APPLE, "privateKeyID" to "K", "privateKey" to "p8"))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.APPLE, "issuerID" to "i", "privateKey" to "p8"))
        assertIs<CredentialCheck.Valid>(check(ProviderType.FIREBASE, "serviceAccountJSON" to "{}"))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.FIREBASE))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.GOOGLE_PLAY, "serviceAccountJSON" to "{}"))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.GITHUB, "token" to "  "))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.GITHUB, "token" to "t", "host" to "gitlab"))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.GITLAB, "token" to "t", "instanceURL" to "http://git.example.com"))
        assertIs<CredentialCheck.Invalid>(check(ProviderType.AZURE_DEV_OPS, "token" to "t"))
        val gitLab = assertIs<CredentialCheck.Valid>(check(ProviderType.GITLAB, "token" to " t ", "instanceURL" to "")).credentials
        assertEquals(
            CodeHostCredentials(CodeHostKind.GITLAB, "t", instanceUrl = "https://gitlab.com"),
            assertIs<ValidatedCredentials.CodeHost>(gitLab).value,
        )
    }

    @Test
    fun findsTheAccountThatIsAlreadyHere() = test {
        play("p", email = "Robot@example.com")
        gitHub("g", token = "t")
        val play = check(ProviderType.GOOGLE_PLAY, "serviceAccountJSON" to BackupFixture.serviceAccount("robot@example.com"))
        assertEquals("p", assertIs<CredentialCheck.Duplicate>(play).account.id)
        assertEquals("g", assertIs<CredentialCheck.Duplicate>(check(ProviderType.GITHUB, "token" to "t")).account.id)
        assertIs<CredentialCheck.Valid>(check(ProviderType.GITHUB, "token" to "other"))
    }

    @Test
    fun aTokenIsNeverInTheFileOfOneAccount() = test {
        assertIs<CredentialCheck.Invalid>(validator.check(mapOf("token" to "t"), ProviderType.GITHUB, "x", emptyList()))
    }
}
