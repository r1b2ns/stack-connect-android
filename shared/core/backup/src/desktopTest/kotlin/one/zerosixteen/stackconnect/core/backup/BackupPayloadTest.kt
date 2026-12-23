package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class BackupPayloadTest {
    private val date = Instant.parse("2026-12-20T10:42:00Z")

    private fun decode(json: String): BackupPayload =
        assertIs<BackupPayload.Decoded.Backup>(BackupPayload.decode(json.encodeToByteArray())).payload

    private fun file(sections: String, rest: String = "") =
        """
        {"kind":"stackconnect.backup","schemaVersion":1,"createdAt":"2026-12-20T10:42:00.250Z","appVersion":"3.0.0",
         "passwordProtected":true$rest,"sections":{$sections}}
        """.trimIndent()

    private fun account(rest: String) = """{"needsSignIn":false,"credentials":{"token":"t"},"account":{"id":"a","name":"A",
        "createdAt":"2026-10-01T09:00:00Z",$rest}}"""

    /** Everything as iOS writes it, down to how Swift writes an enum with values. */
    @Test
    fun readsWhatIosWrites() {
        val payload = decode(IOS_BACKUP)
        val sections = payload.sections
        assertEquals(Instant.parse("2026-12-20T10:42:00.250Z"), payload.createdAt)
        assertEquals("developer", payload.knownProfile)
        assertEquals(
            "https://gitlab.com",
            sections.accounts
                ?.first()
                ?.credentials
                ?.get("instanceURL"),
        )
        assertEquals(
            listOf(AccountPermission.VIEW),
            sections.accounts
                ?.first()
                ?.account
                ?.rules
                ?.apps,
        )
        val projects = checkNotNull(sections.projects)
        assertEquals(StackProjectIcon.Symbol("map.fill"), projects.projects[0].icon?.toModel())
        assertIs<StackProjectItem.Unknown>(projects.projects[0].items[1])
        assertEquals(StackProjectIcon.App(StackProjectItem.AppStoreApp("a", "42")), projects.projects[1].icon?.toModel())
        assertContentEquals(
            byteArrayOf(-1, -40),
            projects.icons.values
                .single()
                .bytes(),
        )
        val now = checkNotNull(sections.home?.nowLayout).toModel()
        assertEquals(listOf(NowWidgetKind.LIVE, NowWidgetKind.REALTIME, NowWidgetKind.PROJECT_SPOTLIGHT), now.widgets.map { it.kind })
        assertEquals(NowWidgetTarget.FirebaseProject("f", "demo"), now.widgets[1].target)
        assertEquals(
            "Demo",
            sections.home.widgetConfigurations
                ?.single()
                ?.firebaseProject
                ?.displayName,
        )
        assertEquals(
            CIPushScope.ALL,
            sections.push
                ?.watchedRepositories
                ?.single()
                ?.scope,
        )
        assertEquals(30.0, sections.authenticator?.single()?.period)
        assertEquals(300, sections.preferences?.appLockInterval)
        assertEquals(payload, decode(payload.encode().decodeToString()))
    }

    @Test
    fun writesWhatIosReads() {
        val payload = BackupPayload(
            createdAt = date,
            appVersion = "3.0.0",
            passwordProtected = false,
            sections = BackupSections(home = BackupHome(collapsedAccountGroupIds = listOf("code"))),
        )
        val json = BackupJson.parseToJsonElement(payload.encode().decodeToString()).jsonObject
        assertEquals("stackconnect.backup", json.getValue("kind").jsonPrimitive.content)
        assertEquals("1", json.getValue("schemaVersion").jsonPrimitive.content)
        assertEquals("2026-12-20T10:42:00.000Z", json.getValue("createdAt").jsonPrimitive.content)
        assertFalse("profile" in json)
        val sections: JsonObject = json.getValue("sections").jsonObject
        assertEquals(setOf("home"), sections.keys)
        assertEquals(setOf("collapsedAccountGroupIds"), sections.getValue("home").jsonObject.keys)
        assertEquals(
            1,
            sections
                .getValue("home")
                .jsonObject
                .getValue("collapsedAccountGroupIds")
                .jsonArray.size,
        )
    }

    @Test
    fun whatIsNotABackupIsToldApart() {
        fun decoded(json: String) = BackupPayload.decode(json.encodeToByteArray())
        assertIs<BackupPayload.Decoded.AccountExport>(decoded("""{"name":"A","providerType":"apple"}"""))
        assertEquals(
            2,
            assertIs<BackupPayload.Decoded.NewerSchema>(decoded("""{"kind":"stackconnect.backup","schemaVersion":2}""")).version,
        )
        listOf(
            """{"hello":"world"}""",
            "not json",
            "[]",
            """{"kind":"stackconnect.backup"}""",
            """{"kind":"stackconnect.backup","schemaVersion":1}""",
        ).forEach { assertIs<BackupPayload.Decoded.Unreadable>(decoded(it), it) }
    }

    @Test
    fun unknownThingsNeverBreakTheFile() {
        val accounts = listOf(
            account(""""providerType":"github","role":"wizard","origin":"found","authMethod":"telepathy","future":1"""),
            account(""""providerType":"newStore""""),
            account(""""providerType":"apple","rules":{"apps":["view","teleport"]}"""),
            """{"broken":true}""",
        )
        val payload = decode(file(""""future":{"a":1},"accounts":$accounts,"home":{"nowLayout":"broken","widgetConfigurations":null}"""))
        val account = checkNotNull(payload.sections.accounts).single().account
        assertEquals(AccountRole.UNSPECIFIED to AccountOrigin.CREATED, account.role to account.origin)
        assertNull(checkNotNull(payload.sections.home).nowLayout)
        assertNull(payload.sections.home.widgetConfigurations)
        assertNull(payload.sections.projects)
    }

    @Test
    fun aCodeThatWouldBeWrongIsDropped() {
        fun code(algorithm: String, period: Int, digits: Int) = """{"id":"1","issuer":"I","accountName":"n","secret":"AAAA",
            "algorithm":"$algorithm","digits":$digits,"period":$period,"sortOrder":0,"createdAt":"2026-10-01T09:00:00Z"}"""
        val codes = listOf(code("SHA1", 30, 6), code("MD5", 30, 6), code("SHA1", 0, 6), code("SHA1", 30, 60))
        assertEquals(1, decode(file(""""authenticator":$codes""")).sections.authenticator?.size)
    }

    @Test
    fun theProfileCanBeInItsEarlierPlace() {
        assertEquals("support", decode(file(""""preferences":{"onboardingProfile":"support"}""")).knownProfile)
        assertNull(decode(file("", rest = ""","profile":"astronaut"""")).knownProfile)
    }

    @Test
    fun theTypeOfAPhotoComesFromItsBytes() {
        assertEquals("png", BackupPhoto.of(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)).type)
        assertEquals("jpeg", BackupPhoto.of(byteArrayOf(1)).type)
        assertNull(BackupPhoto("jpeg", "?").bytes())
    }

    @Test
    fun secretsStayOutOfTexts() {
        val payload = decode(IOS_BACKUP)
        val texts = listOf("$payload", "${payload.sections.accounts?.first()}", "${payload.sections.authenticator?.first()}")
        texts.forEach { assertFalse("fictional-token" in it || "SGVsbG8=" in it, it) }
    }

    private companion object {
        val IOS_BACKUP =
            """
            {"appVersion":"3.0.0","createdAt":"2026-12-20T10:42:00.250Z","kind":"stackconnect.backup","passwordProtected":true,
            "profile":"developer","schemaVersion":1,"sections":{
            "accounts":[{"account":{"authMethod":"accessToken","createdAt":"2026-10-01T09:00:00.000Z","id":"a","name":"Northwind",
            "origin":"created","providerType":"gitlab","role":"unspecified","rules":{"analytics":[],"apps":["view"],"provisioning":[],
            "review":[],"testFlight":[],"users":[],"version":[]}},"credentials":{"host":"gitlab","instanceURL":"https:\/\/gitlab.com",
            "token":"fictional-token"},"needsSignIn":false}],
            "annotations":{"analyticsReports":[],"appFlags":[],"firebaseMenuOrders":[],"records":[]},
            "authenticator":[{"accountName":"ada@example.com","algorithm":"SHA1","createdAt":"2026-10-01T09:00:00.000Z","digits":6,
            "id":"6F0C2B1E-0000-4000-8000-000000000009","issuer":"Contoso","period":30,"secret":"SGVsbG8=","sortOrder":0}],
            "codeRepositories":[{"accountId":"a","isArchived":false,"isFavorite":true,"repositoryId":"gitlab:northwind\/mobile"}],
            "home":{"collapsedAccountGroupIds":["code"],"nowLayout":{"version":1,"widgets":[
            {"id":"6F0C2B1E-0000-4000-8000-00000000000A","kind":"live"},{"id":"6F0C2B1E-0000-4000-8000-00000000000B","kind":"live"},
            {"id":"6F0C2B1E-0000-4000-8000-00000000000C","kind":"future"},
            {"id":"6F0C2B1E-0000-4000-8000-00000000000D","kind":"realtime","target":{"firebaseProject":{"accountId":"f","projectId":"demo"}}},
            {"id":"6F0C2B1E-0000-4000-8000-00000000000E","kind":"projectSpotlight","target":{"project":{"id":"6F0C2B1E-0000-4000-8000-000000000002"}}}]},
            "widgetConfigurations":[{"firebaseProject":{"accountId":"f","displayName":"Demo","projectId":"demo"},
            "id":"6F0C2B1E-0000-4000-8000-00000000000F","kind":"firebaseRealtime","size":"expanded"}]},
            "preferences":{"appLockEnabled":true,"appLockInterval":300,"replyTemplates":[]},
            "projects":{"groups":[],"icons":{"6F0C2B1E-0000-4000-8000-000000000003":{"data":"\/9g=","type":"jpeg"}},"projects":[
            {"color":"blue","createdAt":"2026-10-02T09:00:00.000Z","favoriteItems":[],"icon":{"symbol":"map.fill","type":"symbol"},
            "id":"6F0C2B1E-0000-4000-8000-000000000002","items":[{"accountId":"a","host":"gitlab","path":"northwind\/mobile","type":"repository"},
            {"accountId":"a","board":"7","type":"board"}],"name":"Trailhead","sortIndex":0},
            {"createdAt":"2026-10-02T09:00:00.000Z","favoriteItems":[],"icon":{"item":{"accountId":"a","appId":"42","type":"appStoreApp"},"type":"app"},
            "id":"6F0C2B1E-0000-4000-8000-000000000004","items":[],"name":"Atlas","sortIndex":1}]},
            "push":{"alertCategories":{"star":true},"appStoreApps":[],"appStoreRevenueApps":[],"googlePlayReleaseAlerts":[],"googlePlayRevenue":[],
            "watchedRepositories":[{"accountId":"a","host":"gitlab","repositoryId":"gitlab:northwind\/mobile","repositoryName":"northwind\/mobile","scope":"all"}]}
            }}
            """.trimIndent()
    }
}
