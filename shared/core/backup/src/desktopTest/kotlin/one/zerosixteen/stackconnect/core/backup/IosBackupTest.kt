package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** A file the format code of the iOS app wrote, every section filled with fictional values. */
class IosBackupTest {
    private val container = CoreExportContainer(Dispatchers.Default)
    private val everything = BackupDataItem.entries.toSet()

    private fun file(): ByteArray {
        val hex = checkNotNull(javaClass.classLoader.getResource("ios_scbackup_v1.hex")).readText().trim()
        return hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private suspend fun BackupFixture.open(password: String) = reader(container).open(file(), password)

    /** What the push feature makes of the settings that wait for it, and what a sync brings. */
    private suspend fun BackupFixture.finish() {
        val pending = assertNotNull(
            stores.caches
                .observeAll(CacheTypes.backupPendingPush)
                .first()
                .singleOrNull(),
        )
        val now = clock.now()
        pending.watchedRepositories.forEach {
            val hook =
                CIPushSubscription(it.accountId, it.host, it.repositoryId, it.repositoryName, it.scope, "h", "https://example.com", now)
            database.pushDao().saveSubscription(hook.toEntity())
        }

        suspend fun save(kind: PushHookKind, accountId: String, app: PushHookApp, categories: Map<String, Boolean> = emptyMap()) =
            PushHook(kind.name, kind, accountId, listOf(app), "https://example.com", now).copy(categories = categories).let {
                database.pushDao().saveHook(it.toEntity())
            }
        pending.appStoreApps.forEach { save(PushHookKind.APP_STORE, it.accountId, PushHookApp(it.appId, "")) }
        pending.appStoreRevenueApps.forEach { save(PushHookKind.APP_STORE_REVENUE, it.accountId, PushHookApp(it.appId, "")) }
        pending.googlePlayRevenue.forEach { play ->
            play.apps.forEach {
                save(
                    PushHookKind.GOOGLE_PLAY_REVENUE,
                    play.accountId,
                    PushHookApp(it.packageName, it.name),
                    play.categories,
                )
            }
        }
        database.appStoreDao().saveApps(listOf(AppModel("42", "Trailhead", "com.example.trail", accountId = "a").toEntity()))
    }

    @Test
    fun everythingInItComesBackOutTheSame() = runBlocking {
        BackupFixture(coroutineContext).use { device ->
            with(device) {
                assertIs<BackupOpening.PasswordRequired>(open(""))
                assertIs<BackupOpening.WrongPassword>(open("password"))
                val preview = assertIs<BackupOpening.Opened>(open(PASSWORD)).preview
                val ids = preview.accounts.map { it.fileId }.toSet()
                val report = restorer().restore(preview, BackupImportSelection(ids, dataItems = everything)) {}
                assertEquals(0, report.failedCount, report.toString())
                assertEquals(0, report.unavailableProjectItems + report.droppedWidgets + report.droppedWatchedRepositories)
                assertEquals(false, host.isAnalyticsEnabled)
                preferences.set(PreferenceKeys.analyticsEnabled, false)
                finish()

                val written = exporter(container).export(BackupSelection(), PASSWORD).getOrThrow().file
                val again = assertIs<BackupOpening.Opened>(reader(container).open(written.bytes, PASSWORD)).preview.payload
                assertEquals(comparable(preview.payload), comparable(again))
                assertTrue(again.passwordProtected)
            }
        }
    }

    /** Without what says when and by whom it was written, and the marks of apps, which Android writes in both places. */
    private fun comparable(payload: BackupPayload): JsonElement {
        val annotations = checkNotNull(payload.sections.annotations)
        val records = annotations.records
            .filter { it.storageKey != RecordStorageKey.STORE_APP }
            .map { it.copy(updatedAt = Instant.fromEpochMilliseconds(0)) }
        val sections = payload.sections.copy(annotations = annotations.copy(records = records))
        val same = payload.copy(createdAt = Instant.fromEpochMilliseconds(0), sections = sections)
        return BackupJson.encodeToJsonElement(BackupPayload.serializer(), same).sorted()
    }

    /** The order of a list says nothing here: what has one has an index. */
    private fun JsonElement.sorted(): JsonElement = when (this) {
        is JsonArray -> JsonArray(map { it.sorted() }.sortedBy { it.toString() })
        is JsonObject -> JsonObject(entries.sortedBy { it.key }.associate { it.key to it.value.sorted() })
        else -> this
    }

    private companion object {
        const val PASSWORD = "pässwörd 日本 1"
    }
}
