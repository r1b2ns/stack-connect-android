package one.zerosixteen.stackconnect.core.backup.transfer

import io.github.r1b2ns.stackcore.ScexportFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.backup.BackupFixture
import one.zerosixteen.stackconnect.core.backup.CoreExportContainer
import one.zerosixteen.stackconnect.core.backup.ExportPassword
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.readObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class AccountTransferTest {
    private val container = CoreExportContainer(Dispatchers.Default)
    private val rules = AccountRules(apps = listOf(AccountPermission.VIEW, AccountPermission.EDIT))

    private fun test(body: suspend BackupFixture.() -> Unit) = runBlocking { BackupFixture(coroutineContext).use { it.body() } }

    private suspend fun file(change: (ScexportFile) -> ScexportFile = { it }): ByteArray {
        val file = ScexportFile(
            id = "old",
            name = "Contoso",
            providerType = "apple",
            createdAt = null,
            role = "admin",
            expirationDate = null,
            rules = null,
            appsBundles = null,
            googlePlayDeveloperId = null,
            credentials = mapOf("privateKeyID" to "K", "privateKey" to "p8"),
        )
        return container.sealAccount(change(file), "pw")
    }

    private fun AccountImport.rejection() = assertIs<AccountImport.Rejected>(this).reason

    @Test
    fun anAccountGoesToAnotherDevice() = test {
        val account = apple("a").copy(googlePlayDeveloperId = null)
        val expiry = Instant.parse("2027-01-01T10:00:00.750Z")
        val exported = accountExporter(container)
            .export(AccountExportRequest(account, "For Ada", rules, "pw", expiry, listOf("com.example.app")))
            .getOrThrow()
        assertTrue(Regex("export-[0-9A-F-]{36}\\.scexport").matches(exported.name))

        BackupFixture(kotlinx.coroutines.currentCoroutineContext()).use { other ->
            val imported = assertIs<AccountImport.Imported>(other.accountImporter(container).import(exported.bytes, "pw")).account
            assertNotEquals("a", imported.id)
            assertEquals("For Ada", imported.name)
            assertEquals(AccountOrigin.IMPORTED, imported.origin)
            assertEquals(rules, imported.rules)
            assertEquals(listOf("com.example.app"), imported.appsBundles)
            // Whole seconds: the only form iOS reads.
            assertEquals(Instant.parse("2027-01-01T10:00:00Z"), imported.expirationDate)
            assertEquals(imported, other.accounts.find(imported.id))
            val credentials = other.secrets.readObject<AppleCredentials>(SecretKeys.credentials(imported.id))
            assertEquals("key-a", assertIs<SecretRead.Found<AppleCredentials>>(credentials).value.privateKey)
        }
    }

    /** Written by the iOS app, with a password that is not ASCII. */
    @Test
    fun readsAFileOfIos() = test {
        val hex = checkNotNull(javaClass.classLoader.getResource("ios_scexport_v3.hex")).readText().trim()
        val imported = accountImporter(container).import(hex.hexToByteArray(), "senha-fictícia-ção-日本")
        val account = assertIs<AccountImport.Imported>(imported).account
        assertEquals("Equipe Fictícia", account.name)
        assertEquals(AccountRole.DEVELOPER, account.role)
        assertEquals(rules, account.rules)
        assertEquals(Instant.parse("2027-12-31T23:59:59Z"), account.expirationDate)
        assertEquals(listOf("com.example.alpha", "com.example.beta"), account.appsBundles)
    }

    @Test
    fun onlyKeysOfOwnAccountsCanBeExported() = test {
        suspend fun error(account: AccountModel) =
            accountExporter(container).export(AccountExportRequest(account, "x", rules, "pw")).errorOrNull()
        val own = apple("a")
        assertIs<AppError.Unsupported>(error(own.copy(origin = AccountOrigin.IMPORTED)))
        assertIs<AppError.Unsupported>(error(own.copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)))
        assertIs<AppError.Unsupported>(error(gitHub("g")))
        secrets.delete(SecretKeys.credentials("a"))
        assertIs<AppError.Storage>(error(own))
    }

    @Test
    fun aFileCanBeLookedAtBeforeItIsSaved() = test {
        val importer = accountImporter(container)
        val opened = assertIs<AccountFileOpening.Opened>(importer.open(file(), "pw")).file
        assertEquals("Contoso" to ProviderType.APPLE, opened.name to opened.provider)
        assertTrue(accounts.all().isEmpty() && secrets.keys().isEmpty())
        assertTrue("p8" !in opened.toString())

        val imported = assertIs<AccountImport.Imported>(importer.import(opened, AccountImportOptions(customName = " Tailspin "))).account
        assertEquals("Tailspin", accounts.find(imported.id)?.name)
        val refusal = assertIs<AccountFileOpening.Refused>(importer.open(file(), "no")).rejection
        assertEquals(AccountImport.Reason.WRONG_PASSWORD, refusal.reason)
    }

    @Test
    fun saysWhyAFileIsRefused() = test {
        val importer = accountImporter(container)
        assertEquals(AccountImport.Reason.WRONG_PASSWORD, importer.import(file(), "no").rejection())
        assertEquals(AccountImport.Reason.INVALID_FILE, importer.import(byteArrayOf(), "pw").rejection())
        assertEquals(AccountImport.Reason.INVALID_FILE, importer.import("nothing like it".encodeToByteArray(), "pw").rejection())
        assertEquals(AccountImport.Reason.INVALID_FILE, importer.import(file { it.copy(providerType = "newStore") }, "pw").rejection())
        assertEquals(AccountImport.Reason.INVALID_FILE, importer.import(file { it.copy(providerType = "github") }, "pw").rejection())
        assertEquals(
            AccountImport.Reason.WRONG_PROVIDER,
            importer.import(file(), "pw", AccountImportOptions(expectedProvider = ProviderType.GOOGLE_PLAY)).rejection(),
        )
        available = { it != ProviderType.APPLE }
        assertEquals(AccountImport.Reason.INVALID_FILE, importer.import(file(), "pw").rejection())
        assertTrue(accounts.all().isEmpty() && secrets.keys().isEmpty())
    }

    @Test
    fun theSameKeyIsADuplicateOnlyUnderTheSameName() = test {
        apple("a", name = "Contoso", key = "p8")
        val importer = accountImporter(container)
        assertEquals(AccountImport.Reason.DUPLICATE, importer.import(file(), "pw").rejection())
        assertIs<AccountImport.Imported>(importer.import(file(), "pw", AccountImportOptions(customName = " Contoso EU ")))
        assertEquals(setOf("Contoso", "Contoso EU"), accounts.all().map { it.name }.toSet())
    }

    @Test
    fun aRenewedAccountKeepsItsId() = test {
        apple("a", name = "Contoso", key = "p8")
        available = { false }
        val renewed = accountImporter(container).import(file(), "pw", AccountImportOptions(replacingAccountId = "a"))
        assertEquals("a", assertIs<AccountImport.Imported>(renewed).account.id)
        assertEquals(1, accounts.all().size)
    }

    @Test
    fun anAccountThatCannotBeSavedLeavesNoSecret() = test {
        refuse("account")
        assertEquals(AccountImport.Reason.STORAGE, accountImporter(container).import(file(), "pw").rejection())
        assertTrue(secrets.keys().isEmpty())
    }

    @Test
    fun theContainerKeepsTheBytes() = test {
        val content = byteArrayOf(0, 1, -1)
        assertContentEquals(content, container.open(container.seal(content, ""), ""))
    }

    @Test
    fun passwordsAreLongAndReadable() {
        val passwords = List(50) { ExportPassword.generate() }
        assertEquals(50, passwords.toSet().size)
        assertTrue(passwords.all { password -> password.length == 24 && password.none { it in "IOl01" } })
    }
}
