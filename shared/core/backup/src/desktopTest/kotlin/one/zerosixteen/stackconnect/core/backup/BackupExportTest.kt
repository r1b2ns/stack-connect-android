package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class BackupExportTest {
    private fun test(body: suspend BackupFixture.() -> Unit) = runBlocking { BackupFixture(coroutineContext).use { it.body() } }

    private suspend fun BackupFixture.build(selection: BackupSelection = BackupSelection()) =
        snapshots().build(selection, isProtected = false).getOrThrow()

    @Test
    fun aLoginGoesWithoutItsSecretAndAnAccountWithoutCredentialsStays() = test {
        apple("a")
        val login = apple("b").copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)
        accounts.update(login)
        apple("c")
        secrets.delete(SecretKeys.credentials("c"))
        database.replyTemplateDao().save(ReplyTemplateModel("t", "c", "T", "B", clock.now(), clock.now()).toEntity())

        val snapshot = build()

        assertEquals(BackupExportSummary(listOf("a", "b"), listOf("b"), listOf("c")), snapshot.summary)
        val entry = checkNotNull(snapshot.payload.sections.accounts).last()
        assertTrue(entry.needsSignIn)
        assertNull(entry.credentials)
        assertEquals(
            emptyList(),
            snapshot.payload.sections.preferences
                ?.replyTemplates,
            "It belongs to an account left out",
        )
    }

    @Test
    fun onlyWhatIsSelectedGoes() = test {
        apple("a")
        play("p")
        preferences.set(PreferenceKeys.onboardingProfile, "manager")
        val selection = BackupSelection(setOf(BackupDataItem.PUSH), hasAccounts = true, accountIds = setOf("p"))
        val payload = build(selection).payload
        assertEquals(listOf(BackupDataItem.PUSH), BackupDataItem.entries.filter { it.isIn(payload.sections) })
        assertEquals(listOf("p"), payload.sections.accounts?.map { it.account.id })
        assertEquals(listOf(BackupReleaseAlerts("p", isOn = true)), payload.sections.push?.googlePlayReleaseAlerts)
        assertEquals("manager", payload.profile, "It always goes")
        assertNull(build(selection.copy(hasAccounts = false)).payload.sections.accounts)
    }

    @Test
    fun marksOfAppsAreWrittenWhereIosReadsThem() = test {
        apple("a")
        database.appStoreDao().saveApps(listOf(AppModel("42", "Trailhead", "com.example.app", accountId = "a").toEntity()))
        preferences.set(PreferenceKeys.analyticsFavorites("42"), setOf("sales"))
        val now = clock.now()
        database.recordAnnotationDao().save(
            listOf(
                RecordAnnotation(RecordStorageKey.STORE_APP, "a.42", "a", isFavorite = true, updatedAt = now),
                RecordAnnotation(RecordStorageKey.CODE_REPOSITORY, "a.github:northwind/app", "a", isArchived = true, updatedAt = now),
            ).map { it.toEntity() },
        )
        val sections = build().payload.sections
        assertEquals(
            listOf(BackupAppFlags("appStore", "a", "42", isFavorite = true, isArchived = false)),
            sections.annotations?.appFlags,
        )
        assertEquals(listOf("a.42"), sections.annotations?.records?.map { it.recordId })
        assertEquals("github:northwind/app", sections.codeRepositories?.single()?.repositoryId)
        assertEquals(listOf(BackupAnalyticsReports("42", listOf("sales"), emptyList())), sections.annotations?.analyticsReports)
    }

    @Test
    fun settingsNeverChangedAreAbsent() = test {
        preferences.set(PreferenceKeys.appLockEnabled, false)
        preferences.set(PreferenceKeys.appLockInterval, 60)
        val sections = build().payload.sections
        val expected = BackupPreferences(appLockEnabled = false, appLockInterval = 60)
        assertEquals(expected, sections.preferences)
        assertNull(sections.push?.alertCategories)
        preferences.set(PreferenceKeys.pushAlertCategory("star", false), true)
        assertEquals(
            mapOf("star" to true),
            build()
                .payload.sections.push
                ?.alertCategories,
        )
    }

    @Test
    fun nothingOfTheHooksOrTheDeviceGoes() = test {
        play("p")
        gitHub("g")
        val now = clock.now()
        database.pushDao().saveSubscription(
            CIPushSubscription(
                "g",
                CodeHostKind.GITHUB,
                "github:northwind/app",
                "northwind/app",
                CIPushScope.ALL,
                "hook-1",
                "https://relay.example/hook-1",
                now,
            ).toEntity(),
        )
        val apps = listOf(PushHookApp("com.example.app", "App"))
        val hook =
            PushHook("hook-2", PushHookKind.GOOGLE_PLAY_REVENUE, "p", apps, "https://relay.example/hook-2", now, "cloud", "subscription")
        database.pushDao().saveHook(hook.copy(categories = mapOf("refund" to true)).toEntity())
        secrets.write(SecretKeys.PUSH_RELAY_IDENTITY, "identity-secret")

        val payload = build().payload
        assertEquals(
            "northwind/app",
            payload.sections.push
                ?.watchedRepositories
                ?.single()
                ?.repositoryName,
        )
        assertEquals(
            mapOf("refund" to true),
            payload.sections.push
                ?.googlePlayRevenue
                ?.single()
                ?.categories,
        )
        val json = payload.encode().decodeToString()
        listOf(
            "hook-1",
            "hook-2",
            "relay.example",
            "identity-secret",
            "\"cloud\"",
            "\"subscription\"",
        ).forEach { assertFalse(it in json, it) }
    }

    @Test
    fun aPhotoGoesWithItsBytesAndALostOneAsInitials() = test {
        val name = photos.save(byteArrayOf(1, 2, 3)).getOrThrow()
        project("6f0c2b1e-0000-4000-8000-000000000001", icon = StackProjectIcon.Photo(name))
        project("demo", icon = StackProjectIcon.Photo("lost.jpg"))
        val snapshot = build()
        val section = assertNotNull(snapshot.payload.sections.projects)
        assertEquals(setOf("6F0C2B1E-0000-4000-8000-000000000001"), section.icons.keys)
        assertEquals(listOf("photo", "initials"), section.projects.sortedByDescending { it.id in section.icons }.map { it.icon?.type })
        assertEquals(1, snapshot.summary.missingPhotoCount)
        assertTrue(section.projects.all { it.id.length == 36 }, "iOS refuses any other id")
    }

    @Test
    fun aCodeGoesWithItsRawKey() = test {
        codes.add(listOf(NewAuthenticatorCode("Contoso", "ada@example.com", "JBSWY3DP"))).getOrThrow()
        val code = assertNotNull(build().payload.sections.authenticator).single()
        assertEquals("SGVsbG8=", code.secret)
        assertEquals("SHA1", code.algorithm)
    }

    @Test
    fun whatCannotBeReadFailsTheExport() = test {
        codes.add(listOf(NewAuthenticatorCode("Contoso", "ada@example.com", "JBSWY3DP"))).getOrThrow()
        secrets.unreadable = one.zerosixteen.stackconnect.core.secrets.SecretRead.Reason.LOCKED
        assertIs<AppError.Storage>(snapshots().build(BackupSelection(), isProtected = false).errorOrNull())
        assertIs<AppError.Validation>(exporter().export(BackupSelection(emptySet(), hasAccounts = false)).errorOrNull())
    }

    @Test
    fun aFileOpensWithItsPasswordOnly() = test {
        apple("a")
        val container = CoreExportContainer(Dispatchers.Default)
        val events = mutableListOf<BackupExportEvent>()
        val selection = BackupSelection(emptySet())
        val file = exporter(container).export(selection, "pw", events::add).getOrThrow().file
        assertEquals(
            BackupExportStep.of(selection).dropLast(1).flatMap { listOf(it, it) },
            events.map {
                when (it) {
                    is BackupExportEvent.Started -> it.step
                    is BackupExportEvent.Finished -> it.step
                }
            },
        )
        val reader = reader(container)
        assertIs<BackupOpening.PasswordRequired>(reader.open(file.bytes))
        assertIs<BackupOpening.WrongPassword>(reader.open(file.bytes, "no"))
        assertTrue(assertIs<BackupOpening.Opened>(reader.open(file.bytes, "pw")).preview.payload.passwordProtected)

        val open = exporter(container).export(selection).getOrThrow().file
        assertFalse(assertIs<BackupOpening.Opened>(reader.open(open.bytes)).preview.payload.passwordProtected)
    }

    @Test
    fun theFileIsNamedAfterTheDay() {
        assertEquals("StackConnect-2026-12-20.scbackup", BackupExporter.fileName(Instant.parse("2026-12-20T23:30:00Z"), ZoneOffset.UTC))
        assertEquals(
            "StackConnect-2026-12-21.scbackup",
            BackupExporter.fileName(Instant.parse("2026-12-20T23:30:00Z"), ZoneOffset.ofHours(2)),
        )
    }
}
