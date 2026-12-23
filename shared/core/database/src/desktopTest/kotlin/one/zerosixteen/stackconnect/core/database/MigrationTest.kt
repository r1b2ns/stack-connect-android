package one.zerosixteen.stackconnect.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** A database of an installed app opens in this one, with what is in it. The old one is made from its exported schema. */
class MigrationTest {
    private val file = File.createTempFile("stackconnect", ".db")

    @AfterTest
    fun delete() = listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }

    @Test
    fun theVersionsOfTheFirstSchemaStayAndCanHaveAReleaseDate() = runTest {
        create(schema = 1) { old ->
            old.execSQL(
                "INSERT INTO account (id, name, provider_type, created_at, rules, origin, role, has_pending_agreements, auth_method) " +
                    "VALUES ('a1', 'Northwind Labs', 'apple', 0, '{}', 'created', 'admin', 0, 'apiKey')",
            )
            old.execSQL("INSERT INTO app_store_version (account_id, version_id, app_id, version_string) VALUES ('a1', 'v1', '42', '4.3.0')")
        }
        val database = createDesktopDatabase(file.path, Dispatchers.IO)
        try {
            val dao = database.appStoreDao()
            val old = dao.versions("a1", "42").single().toModel()
            assertEquals(AppStoreVersionModel("v1", versionString = "4.3.0", appId = "42"), old)
            val scheduled = old.copy(releaseType = "SCHEDULED", earliestReleaseDate = Instant.parse("2026-02-01T15:00:00Z"))
            dao.saveVersions(listOf(scheduled.toEntity("a1")))
            assertEquals(scheduled, dao.versions("a1", "42").single().toModel())
        } finally {
            database.close()
        }
    }

    private fun create(schema: Int, fill: (SQLiteConnection) -> Unit) {
        val export = File("schemas/${StackDatabase::class.qualifiedName}/$schema.json").readText()
        val schemaExport = Json.parseToJsonElement(export).jsonObject
        val database = schemaExport.getValue("database").jsonObject
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            database.getValue("entities").jsonArray.forEach { entity ->
                val table = entity.jsonObject
                val name = table.getValue("tableName").jsonPrimitive.content
                val statements = listOf<JsonElement>(table) + table["indices"]?.jsonArray.orEmpty()
                statements.forEach { connection.execSQL(it.sql("createSql").replace("\${TABLE_NAME}", name)) }
            }
            database.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            connection.execSQL("PRAGMA user_version = $schema")
            fill(connection)
        } finally {
            connection.close()
        }
    }

    private fun JsonElement.sql(key: String) = jsonObject.getValue(key).jsonPrimitive.content
}
