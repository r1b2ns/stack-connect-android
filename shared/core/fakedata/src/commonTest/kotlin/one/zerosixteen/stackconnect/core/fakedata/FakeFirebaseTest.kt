package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.CloudMessage
import io.github.r1b2ns.stackcore.CloudMessageTarget
import io.github.r1b2ns.stackcore.FirebaseAppKind
import io.github.r1b2ns.stackcore.NewFirebaseApp
import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.common.errorOrNull
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeFirebaseTest {
    private val demo = FakeConnections()
    private val trailhead = "trailhead-prod-4f2a1"
    private val mosaic = "mosaic-notes-91c0e"

    @Test
    fun projectsHaveTheirAppsAndFiles() = runTest {
        val connection = demo.firebase()
        assertEquals(listOf(mosaic, trailhead), connection.projects().value.map { it.projectId })
        val apps = connection.apps(trailhead).value.apps
        assertEquals(4, apps.size)
        apps.forEach { app ->
            val file = connection.configFile(trailhead, app.kind, app.appId).value
            assertContains(file.contents, app.appId)
            assertContains(file.contents, "483920175624")
            if (app.kind != FirebaseAppKind.IOS) assertIs<JsonObject>(Json.parseToJsonElement(file.contents))
        }
    }

    @Test
    fun appsAreCreatedRenamedAndRemoved() = runTest {
        val connection = demo.firebase()
        val before = connection.apps(trailhead).value.apps
        connection.createApp(trailhead, NewFirebaseApp.Android("com.northwind.trailhead.tv", "Trailhead TV")).value
        val created = connection
            .apps(trailhead)
            .value.apps
            .single { it !in before }
        assertTrue(created.appId.startsWith("1:483920175624:android:"))

        connection.renameApp(trailhead, created.kind, created.appId, "Trailhead for TV").value
        assertContains(
            demo
                .firebase()
                .apps(trailhead)
                .value.apps
                .map { it.displayName },
            "Trailhead for TV",
        )
        connection.removeApp(trailhead, created.kind, created.appId).value
        assertEquals(before, connection.apps(trailhead).value.apps)
        assertNotNull(connection.removeApp(trailhead, created.kind, created.appId).errorOrNull())
    }

    @Test
    fun everyProjectHasAFullDashboard() = runTest {
        val connection = demo.firebase()
        listOf(trailhead, mosaic).forEach { project ->
            val dashboard = connection.dashboard(project).value
            assertEquals(31, dashboard.activeUsers.days.size)
            assertEquals(dashboard.activeUsers.latest, dashboard.activeUsers.days.last())
            assertEquals(10, dashboard.topEvents.size)
            assertEquals(dashboard.topEvents.sortedByDescending { it.value }, dashboard.topEvents)
            assertEquals(setOf("iOS", "Android", "web"), dashboard.platforms.map { it.name }.toSet())
            assertTrue(listOf(dashboard.countries, dashboard.appVersions, dashboard.acquisition).all { it.size == 10 })
            assertTrue(assertNotNull(dashboard.crashFreeUsersRate) in 0.9..1.0)
            assertEquals(6, dashboard.retention.size)
            assertEquals(
                1.0,
                dashboard.retention
                    .first()
                    .retention
                    .first(),
            )
            assertEquals(
                2,
                dashboard.retention
                    .last()
                    .retention
                    .filterNotNull()
                    .size,
            )
            assertTrue(assertNotNull(dashboard.realtime).usersPerMinute.all { it > 0 })
            assertEquals(dashboard, connection.dashboard(project).value)
        }
        assertEquals(
            "EUR",
            connection
                .dashboard(mosaic)
                .value.keyMetrics
                ?.currencyCode,
        )
    }

    @Test
    fun theSummaryTellsTheVersionThatCrashes() = runTest {
        val connection = demo.firebase()
        assertNull(connection.summary(trailhead).value.versionStability)
        val current = assertNotNull(connection.summary(trailhead, includesVersionStability = true).value.versionStability).current
        assertTrue(assertNotNull(current.first { it.appVersion == "4.2.0" && it.platform == "iOS" }.crashFreeRate) < 0.98)
    }

    @Test
    fun analyticsCanBeRefusedAlone() = runTest {
        val connection = FakeConnections(FakeDataMode(isEnabled = true, deniesFirebaseAnalytics = true)).firebase()
        assertNotNull(connection.dashboard(trailhead).errorOrNull())
        assertNotNull(connection.analyticsProperty(trailhead).errorOrNull())
        assertEquals(
            4,
            connection
                .apps(trailhead)
                .value.apps.size,
        )
    }

    @Test
    fun theHistoryHasEveryKindOfVersion() = runTest {
        val connection = demo.firebase()
        val versions = connection.versions(trailhead).value.versions
        assertEquals(listOf("47", "46", "45", "44", "43", "42", "41"), versions.map { it.number })
        assertEquals("43", versions[2].rollbackSource)
        assertTrue(versions[3].isForced)
        assertIs<RemoteConfigAuthor.ServiceAccount>(versions[1].author)
        versions.forEach { assertIs<JsonObject>(Json.parseToJsonElement(connection.snapshot(trailhead, it).value.rawJson)) }

        val expired = connection
            .versions(mosaic)
            .value.versions
            .last()
        assertNotNull(connection.snapshot(mosaic, expired).errorOrNull())
    }

    @Test
    fun aPublishAddsAVersionOnlyOnTopOfTheLatest() = runTest {
        val (template, etag) = demo.firebase().template(trailhead).value
        val changed = template.copy(parameters = template.parameters.filterNot { it.name == "welcome_message" })
        val published = demo.firebase().publish(trailhead, changed, etag).value
        assertEquals("48", published.template.version?.number)
        assertEquals(
            "48",
            demo
                .firebase()
                .versions(trailhead)
                .value.versions
                .first()
                .number,
        )
        assertFalse(
            demo
                .firebase()
                .template(trailhead)
                .value.template.parameters
                .any { it.name == "welcome_message" },
        )

        assertNotNull(demo.firebase().publish(trailhead, template, etag).errorOrNull(), "The template moved on")
        assertNotNull(demo.firebase().publish(trailhead, template, etag = null).errorOrNull())
    }

    @Test
    fun aRenamedConditionKeepsItsValues() = runTest {
        val connection = demo.firebase()
        val condition = RemoteConfigConditionInfo("Brasil", "device.country in ['BR']", null, null)
        val template = connection.replaceCondition(trailhead, "Brazil", condition).value.template
        assertContains(
            template.parameters
                .first { it.name == "paywall_variant" }
                .conditionalValues.keys,
            "Brasil",
        )
        assertNotNull(connection.addCondition(trailhead, condition).errorOrNull(), "The name is taken")
        assertEquals(
            "Chile",
            connection
                .addCondition(trailhead, condition.copy(name = "Chile"))
                .value.template.conditions
                .last()
                .name,
        )
    }

    @Test
    fun messagesAreSentAndMeasured() = runTest {
        val connection = demo.firebase()
        val message = CloudMessage(CloudMessageTarget.Topic("news"), "Title", "Body", null, emptyMap(), null)
        assertTrue(connection.send(trailhead, message).value.startsWith("projects/$trailhead/messages/"))
        val android = connection
            .apps(trailhead)
            .value.apps
            .first { it.kind == FirebaseAppKind.ANDROID }
        assertEquals(
            14,
            connection
                .deliveryData(trailhead, android.appId)
                .value.days.size,
        )
        assertEquals(5, connection.releases(android.appId).value.size)
    }

    @Test
    fun pubSubAcceptsEverything() = runTest {
        val key = """{"type":"service_account","client_email":"a@b.example","private_key_id":"1","private_key":"k"}"""
        val connection = demo.factory.pubSub(key)
        assertTrue(connection.createTopic("project", "topic").value)
        connection.deleteSubscription("project", "subscription").value
    }
}
