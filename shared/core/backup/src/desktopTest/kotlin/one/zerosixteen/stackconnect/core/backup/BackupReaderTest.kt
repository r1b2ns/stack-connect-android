package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupReaderTest {
    private fun test(body: suspend BackupFixture.() -> Unit) = runTest { BackupFixture(coroutineContext).use { it.body() } }

    private fun BackupFixture.entry(
        id: String,
        name: String,
        provider: ProviderType,
        credentials: Map<String, String>?,
    ) = BackupAccountEntry(
        BackupAccount(AccountModel(id, name, provider, clock.now(), authMethod = AccountAuthMethod.KEY_FILE)),
        credentials,
        needsSignIn = credentials == null,
    )

    private suspend fun BackupFixture.preview(vararg entries: BackupAccountEntry) =
        preview(
            BackupPayload(
                createdAt = clock.now(),
                appVersion = "3",
                passwordProtected = false,
                sections = BackupSections(entries.toList()),
            ),
        )

    @Test
    fun tellsAFileThatIsNotABackup() = test {
        assertIs<BackupOpening.AccountExport>(reader().open(byteArrayOf(), fileName = "export-1.SCEXPORT"))
        assertIs<BackupOpening.AccountExport>(reader().open("""{"providerType":"apple"}""".encodeToByteArray()))
        assertIs<BackupOpening.NewerVersion>(reader().open("""{"kind":"stackconnect.backup","schemaVersion":9}""".encodeToByteArray()))
        assertIs<BackupOpening.Unreadable>(reader().open("{}".encodeToByteArray()))
        val real = CoreExportContainer(kotlinx.coroutines.Dispatchers.Default)
        assertIs<BackupOpening.Unreadable>(reader(real).open(byteArrayOf(0, 1, 2)))
    }

    @Test
    fun findsWhoIsAlreadyHere() = test {
        apple("a", key = "same")
        gitHub("g", token = "t")
        val login = AccountModel("p", "Ada", ProviderType.GOOGLE_PLAY, clock.now(), authMethod = AccountAuthMethod.KEY_FILE)
        accounts.update(login)

        val preview = preview(
            entry("1", "Northwind", ProviderType.APPLE, mapOf("privateKeyID" to "K", "privateKey" to "same")),
            entry("2", "Northwind", ProviderType.APPLE, mapOf("privateKeyID" to "K", "privateKey" to "other")),
            entry("3", "x", ProviderType.GITHUB, mapOf("token" to "t")),
            entry("4", "Ada", ProviderType.GOOGLE_PLAY, null),
            entry("5", "x", ProviderType.APPLE, mapOf("privateKeyID" to "K")),
        )

        assertEquals(listOf("a", null, "g", "p", null), preview.accounts.map { it.existing?.id })
        assertEquals(listOf(false, false, false, false, true), preview.accounts.map { it.isUnusable })
        assertEquals(3, accounts.all().size, "Reading writes nothing")
    }

    @Test
    fun anAccountOfAServiceThisBuildDoesNotOfferIsOnlyCounted() = test {
        available = { it != ProviderType.GOOGLE_PLAY }
        val preview = preview(entry("4", "Ada", ProviderType.GOOGLE_PLAY, null), entry("5", "Bo", ProviderType.APPLE, null))
        assertEquals(1, preview.hiddenAccountCount)
        assertEquals(listOf("5"), preview.accounts.map { it.fileId })
    }

    @Test
    fun countsWhatTheFileHas() {
        val sections = BackupSections(
            projects = BackupProjects(emptyList(), emptyList(), emptyMap()),
            annotations = BackupAnnotations(appFlags = listOf(BackupAppFlags("appStore", "a", "1", isFavorite = true, isArchived = false))),
            codeRepositories = listOf(BackupCodeRepository("a", "github:a/b", isFavorite = true, isArchived = false)),
            push = BackupPush(alertCategories = mapOf("star" to true)),
        )
        val counts = BackupCounts(sections)
        assertEquals(2, counts.favorites)
        assertEquals(1, counts.alertCategories)
        assertEquals(0, counts.projects)
        assertTrue(BackupDataItem.HOME.isIn(sections).not() && BackupDataItem.PUSH.isIn(sections))
        assertNull(sections.home)
    }

    @Test
    fun theStepsFollowTheSelectionAndTheFile() = test {
        val preview = preview(
            BackupPayload(
                createdAt = clock.now(),
                appVersion = "3",
                passwordProtected = false,
                sections = BackupSections(home = BackupHome(), push = BackupPush()),
            ),
        )
        val selection = BackupImportSelection(setOf("a"), dataItems = setOf(BackupDataItem.PUSH, BackupDataItem.PROJECTS))
        assertEquals(
            listOf(BackupImportStep.PREPARING, BackupImportStep.ACCOUNTS, BackupImportStep.PUSH, BackupImportStep.FINISHING),
            BackupImportStep.of(selection, preview),
        )
    }
}
