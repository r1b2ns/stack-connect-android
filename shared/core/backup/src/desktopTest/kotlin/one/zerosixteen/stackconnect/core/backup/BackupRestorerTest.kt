package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.BackupWatchedRepositoryDTO
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetFirebaseTarget
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class BackupRestorerTest {
    private val everything = BackupDataItem.entries.toSet()
    private val projectId = "6F0C2B1E-0000-4000-8000-000000000001"

    private fun test(body: suspend BackupFixture.() -> Unit) = runTest { BackupFixture(coroutineContext).use { it.body() } }

    private fun BackupFixture.appleEntry(id: String = "file", key: String = "p8") = BackupAccountEntry(
        BackupAccount(AccountModel(id, "Northwind", ProviderType.APPLE, clock.now() - 100.days)),
        mapOf("issuerID" to "i", "privateKeyID" to "K", "privateKey" to key),
        needsSignIn = false,
    )

    private fun BackupFixture.payload(sections: BackupSections, profile: String? = null) =
        BackupPayload(createdAt = clock.now(), appVersion = "3", passwordProtected = false, sections = sections, profile = profile)

    private suspend fun BackupFixture.restore(
        sections: BackupSections,
        choice: ConflictChoice? = null,
        items: Set<BackupDataItem> = everything,
        profile: String? = null,
        progress: (BackupImportEvent) -> Unit = {},
    ): BackupImportReport {
        val ids = sections.accounts
            .orEmpty()
            .map { it.account.id }
            .toSet()
        val choices = if (choice == null) emptyMap() else ids.associateWith { choice }
        return restorer().restore(preview(payload(sections, profile)), BackupImportSelection(ids, choices, items), progress)
    }

    private suspend fun BackupFixture.key(accountId: String) =
        (secrets.read(SecretKeys.credentials(accountId)) as? SecretRead.Found)?.value

    private fun BackupFixture.project(vararg items: StackProjectItem, icon: BackupProjectIcon? = null, groupId: String? = null) =
        BackupProject(projectId, "Trailhead", items.toList(), clock.now(), 0, items.toList(), "blue", groupId = groupId, icon = icon)

    private suspend fun BackupFixture.stored(id: String = projectId) = assertNotNull(database.projectDao().observe(id).first()).toModel()

    @Test
    fun aNewAccountKeepsItsIdOrGetsOneThatIsFree() = test {
        val report = restore(BackupSections(listOf(appleEntry())))
        assertEquals(1, report.importedCount)
        assertEquals("none", report.conflictChoice)
        assertTrue("p8" in assertNotNull(key("file")))
        assertEquals(setOf("file"), restored.recentIds.first())

        val second = restore(BackupSections(listOf(appleEntry(key = "other"))))
        assertNotEquals(
            "file",
            second.accounts
                .single()
                .account
                ?.id,
        )
        assertEquals(2, accounts.all().size)
        clock.advanceBy(8.days)
        assertEquals(emptySet(), restored.recentIds.first())
    }

    @Test
    fun replacingKeepsTheIdAndTheDataHere() = test {
        val local = apple("local", key = "p8")
        accounts.update(local.copy(hasPendingAgreements = true)).getOrThrow()
        val report = restore(BackupSections(listOf(appleEntry())), ConflictChoice.REPLACE)
        val account = accounts.all().single()
        assertEquals("local", account.id)
        assertEquals(local.createdAt, account.createdAt)
        assertTrue(account.hasPendingAgreements)
        assertEquals("replace", report.conflictChoice)
    }

    @Test
    fun keepingBothAddsACopyWithAnotherName() = test {
        apple("local", key = "p8")
        apple("two", name = "Northwind (2)")
        restore(BackupSections(listOf(appleEntry())), ConflictChoice.KEEP_BOTH)
        assertEquals(setOf("Northwind", "Northwind (2)", "Northwind (3)"), accounts.all().map { it.name }.toSet())
    }

    @Test
    fun aSkippedAccountStaysAndTheRestPointsAtIt() = test {
        apple("local", key = "p8")
        val before = key("local")
        val sections = BackupSections(
            accounts = listOf(appleEntry()),
            projects = BackupProjects(emptyList(), listOf(project(StackProjectItem.AppStoreApp("file", "42"))), emptyMap()),
        )
        val report = restore(sections, ConflictChoice.SKIP)
        assertEquals(ImportOutcome.SKIPPED, report.accounts.single().outcome)
        assertEquals(before, key("local"))
        assertEquals("local", stored().items.single().accountId)
        assertEquals(0, report.unavailableProjectItems)
    }

    @Test
    fun aPersonalLoginComesWithoutCredentialsAndABadKeyDoesNotCome() = test {
        val login = appleEntry("login").copy(credentials = null, needsSignIn = true)
        val broken = appleEntry("broken").copy(credentials = mapOf("privateKey" to ""))
        val report = restore(BackupSections(listOf(login, broken)))
        assertEquals(listOf(ImportOutcome.IMPORTED, ImportOutcome.INVALID_CREDENTIALS), report.accounts.map { it.outcome })
        assertTrue(report.accounts.first().needsSignIn)
        assertNull(key("login"))
        assertEquals(listOf("login"), accounts.all().map { it.id })
    }

    @Test
    fun aDeviceThatRefusesEverythingIsLeftAsItWas() = test {
        refuse("account")
        val report = restore(BackupSections(listOf(appleEntry()), home = BackupHome()), profile = "manager")
        assertTrue(report.stoppedWithoutChanges)
        assertEquals(2, report.failedCount)
        assertEquals(emptySet(), secrets.keys())
        assertEquals(emptySet(), preferences.names)
        assertNull(host.profile)
    }

    @Test
    fun aPartThatFailsDoesNotStopTheRest() = test {
        refuse("stack_project")
        val photo = BackupPhoto.of(byteArrayOf(1))
        val icon = BackupProjectIcon(BackupProjectIcon.PHOTO)
        val report = restore(
            BackupSections(
                listOf(appleEntry()),
                projects = BackupProjects(emptyList(), listOf(project(icon = icon)), mapOf(projectId to photo)),
                home = BackupHome(),
            ),
        )
        assertEquals(
            listOf(BackupDataItem.PROJECTS to ImportOutcome.STORAGE_FAILED, BackupDataItem.HOME to ImportOutcome.IMPORTED),
            report.data.map { it.item to it.outcome },
        )
        assertEquals(0, folder.listFiles().orEmpty().size, "The photo of a project that was not saved goes too")
    }

    @Test
    fun tellsItsStepsInOrder() = test {
        val events = mutableListOf<BackupImportEvent>()
        restore(BackupSections(listOf(appleEntry()), home = BackupHome(), push = BackupPush()), progress = events::add)
        assertEquals(
            listOf(BackupImportStep.PREPARING, BackupImportStep.ACCOUNTS, BackupImportStep.HOME, BackupImportStep.PUSH),
            events.filterIsInstance<BackupImportEvent.Finished>().map { it.step },
        )
        assertEquals("file", assertIs<BackupImportEvent.AccountFinished>(events[4]).account.fileId)
    }

    @Test
    fun projectsOfAMissingAccountKeepTheirItems() = test {
        val item = StackProjectItem.AppStoreApp("elsewhere", "42")
        val group = BackupProjectGroup("6F0C2B1E-0000-4000-8000-0000000000AA", "Clients", clock.now(), 0)
        val icon = BackupProjectIcon(BackupProjectIcon.APP, item = item)
        val report = restore(
            BackupSections(projects = BackupProjects(listOf(group), listOf(project(item, icon = icon, groupId = group.id)), emptyMap())),
        )
        assertEquals(1, report.unavailableProjectItems)
        assertEquals(listOf(projectId), report.importedProjectIds)
        val stored = stored()
        assertEquals(listOf<StackProjectItem>(item), stored.items)
        assertEquals(group.id, stored.groupId)
        assertEquals(StackProjectIcon.Initials, stored.icon, "Its account has the icon")
    }

    @Test
    fun aReplacedProjectKeepsItsIdAndLosesItsOldPhoto() = test {
        val old = photos.save(byteArrayOf(1)).getOrThrow()
        val localId = projectId.lowercase()
        project(localId, icon = StackProjectIcon.Photo(old))
        val bytes = byteArrayOf(9, 8, 7)
        val icon = BackupProjectIcon(BackupProjectIcon.PHOTO)
        restore(
            BackupSections(projects = BackupProjects(emptyList(), listOf(project(icon = icon)), mapOf(projectId to BackupPhoto.of(bytes)))),
        )
        val name = assertIs<StackProjectIcon.Photo>(stored(localId).icon).fileName
        assertContentEquals(bytes, photos.read(name))
        assertNull(photos.read(old))
        assertEquals(1, database.projectDao().projectIds().size)
    }

    @Test
    fun theHomeIsReplacedWithoutTheWidgetsOfMissingAccounts() = test {
        preferences.set(PreferenceKeys.nowWidgetLayout, "{}")
        apple("local", key = "p8")

        fun target(account: String) = BackupNowTarget(BackupNowTarget.FirebaseProject(account, "demo"))
        val home = BackupHome(
            BackupNowLayout(
                widgets = listOf(
                    BackupNowWidget("1", NowWidgetKind.LIVE),
                    BackupNowWidget("2", NowWidgetKind.REALTIME, target("file")),
                    BackupNowWidget("3", NowWidgetKind.REALTIME, target("elsewhere")),
                ),
            ),
            listOf(
                HomeWidgetConfiguration(
                    "4",
                    HomeWidgetKind.FIREBASE_REALTIME,
                    firebaseProject = HomeWidgetFirebaseTarget("elsewhere", "demo", "Demo"),
                ),
            ),
            listOf("code"),
        )
        val report = restore(BackupSections(listOf(appleEntry()), home = home), ConflictChoice.SKIP)
        assertEquals(2, report.droppedWidgets)
        val layout = StackJson.decodeFromString<NowWidgetLayout>(preferences.get(PreferenceKeys.nowWidgetLayout))
        assertEquals(listOf("1", "2"), layout.widgets.map { it.id })
        assertTrue("local" in "${layout.widgets.last().target}")
        assertEquals("[]", preferences.get(PreferenceKeys.homeWidgetConfigurations))
        assertEquals(setOf("code"), preferences.get(PreferenceKeys.collapsedAccountGroupIds))

        restore(BackupSections(home = BackupHome()))
        assertEquals("", preferences.get(PreferenceKeys.nowWidgetLayout), "The default board")
    }

    @Test
    fun marksOfAppsNeverReadHereApplyAtOnce() = test {
        val record =
            BackupRecord("stores.app", "file.42", "file", isFavorite = false, isArchived = false, sortIndex = 3, updatedAt = clock.now())
        val sections = BackupSections(
            accounts = listOf(appleEntry("file")),
            annotations = BackupAnnotations(
                records = listOf(record),
                appFlags = listOf(
                    BackupAppFlags("appStore", "file", "42", isFavorite = true, isArchived = false),
                    BackupAppFlags("appStore", "elsewhere", "7", isFavorite = true, isArchived = false),
                ),
                firebaseMenuOrders = listOf(BackupFirebaseMenuOrder("demo", listOf("messaging"))),
                analyticsReports = listOf(BackupAnalyticsReports("42", listOf("sales"), emptyList())),
            ),
            codeRepositories = listOf(BackupCodeRepository("file", "github:northwind/app", isFavorite = true, isArchived = false)),
        )
        apple("file", name = "Someone else", key = "another")
        val id = restore(sections)
            .accounts
            .single()
            .account
            ?.id
        val marks = database.recordAnnotationDao().all().associateBy { it.recordId }
        assertEquals(setOf("$id.42", "$id.github:northwind/app"), marks.keys)
        assertEquals(true to 3, marks["$id.42"]?.let { it.isFavorite to it.sortIndex })
        assertEquals(listOf("messaging"), caches.find(CacheTypes.firebaseMenuOrder, CacheIds.firebaseMenuOrder("demo"))?.orderedItems)
        assertEquals(setOf("sales"), preferences.get(PreferenceKeys.analyticsFavorites("42")))
        assertEquals("100", MarksRestorer.recordId("100", "file", "local"))
    }

    @Test
    fun pushSettingsApplyAndTheirHooksWait() = test {
        fun watched(account: String) =
            BackupWatchedRepositoryDTO(account, CodeHostKind.GITHUB, "github:northwind/app", "northwind/app", CIPushScope.MINE)
        play("play")
        val push = BackupPush(
            alertCategories = mapOf("star" to true, "future" to true),
            googlePlayReleaseAlerts = listOf(BackupReleaseAlerts("play", isOn = false)),
            watchedRepositories = listOf(watched("play"), watched("elsewhere")),
            appStoreApps = listOf(BackupPushAppDTO("elsewhere", "42")),
        )
        val report = restore(BackupSections(push = push))
        assertTrue(report.hasPendingPush)
        assertEquals(1, report.droppedWatchedRepositories)
        assertEquals(emptySet(), accounts.releaseAlertAccountIds.first())
        assertTrue(preferences.get(PreferenceKeys.pushAlertCategory("star", false)))
        val pending = assertNotNull(caches.find(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH))
        assertEquals(listOf(watched("play")), pending.watchedRepositories)
        assertEquals(emptyList(), pending.appStoreApps)
        assertEquals(false, restore(BackupSections(push = BackupPush())).hasPendingPush)
    }

    @Test
    fun settingsApplyThroughWhoOwnsThem() = test {
        play("play")
        val templates = listOf("play", "elsewhere").map { BackupReplyTemplate("t-$it", it, "T", "B", clock.now(), clock.now()) }
        val section = BackupPreferences(
            analyticsEnabled = false,
            appLockEnabled = true,
            appLockInterval = 300,
            networkAuditRetentionDays = 7,
            replyTemplates = templates,
        )
        host.hasScreenLock = false
        val report = restore(BackupSections(preferences = section), profile = "support")
        assertTrue(report.appLockNotApplied && !report.turnedOnAppLock)
        assertEquals(false, preferences.get(PreferenceKeys.appLockEnabled))
        assertEquals(300, preferences.get(PreferenceKeys.appLockInterval))
        assertEquals(false, host.isAnalyticsEnabled)
        assertEquals("support", host.profile)
        assertEquals("support", report.restoredProfile)
        assertEquals(listOf("t-play"), database.replyTemplateDao().all().map { it.id })

        host.hasScreenLock = true
        assertTrue(restore(BackupSections(preferences = section)).turnedOnAppLock)
        assertTrue(preferences.get(PreferenceKeys.appLockEnabled))
    }

    @Test
    fun codesComeOnlyWhenSelected() = test {
        val code = BackupCode(projectId, "Contoso", "ada@example.com", "SGVsbG8=", "SHA256", 6, 30.0, 4, "elsewhere", clock.now())
        val sections = BackupSections(authenticator = listOf(code))
        restore(sections, items = everything - BackupDataItem.AUTHENTICATOR)
        assertEquals(emptyList(), codes.all().getOrThrow())
        restore(sections)
        restore(sections)
        val stored = codes.all().getOrThrow().single()
        assertEquals("JBSWY3DP", stored.secret)
        assertEquals(30 to 4, stored.period to stored.sortOrder)
        assertNull(stored.linkedAccountId)
    }

    @Test
    fun aDeviceComesBackWhole() = test {
        apple("a")
        play("p")
        val photo = photos.save(byteArrayOf(1, 2)).getOrThrow()
        project(projectId, StackProjectItem.AppStoreApp("a", "42"), icon = StackProjectIcon.Photo(photo))
        preferences.set(PreferenceKeys.authenticatorHideCodes, true)
        val file = exporter().export(BackupSelection()).getOrThrow().file

        BackupFixture(kotlinx.coroutines.currentCoroutineContext()).use { other ->
            val preview = assertIs<BackupOpening.Opened>(other.reader().open(file.bytes)).preview
            val report = other.restorer().restore(preview, BackupImportSelection(setOf("a", "p"), dataItems = everything))
            assertEquals(report.totalCount, report.importedCount)
            assertEquals(accounts.all(), other.accounts.all())
            assertEquals(key("a"), other.key("a"))
            val icon = assertIs<StackProjectIcon.Photo>(other.stored().icon)
            assertContentEquals(byteArrayOf(1, 2), other.photos.read(icon.fileName))
            assertEquals(stored().copy(icon = icon), other.stored())
            assertTrue(other.preferences.get(PreferenceKeys.authenticatorHideCodes))
        }
    }
}
