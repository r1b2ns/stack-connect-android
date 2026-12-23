package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DeliveryRulesTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private fun matches(repository: String, name: String, identifier: String, store: DeliveryStore = DeliveryStore.TEST_FLIGHT) =
        DeliveryLinks.isNamedLike(repository(repository), DeliveryCatalogApp(DeliveryApp(store, "a", "1", name), identifier))

    @Test
    fun aRepositoryIsNamedLikeItsApp() {
        assertTrue(matches("acme/clinica-vida", "Clínica Vida", "com.acme.cv"))
        assertTrue(matches("acme/lumen", "Lights", "com.acme.lumen.qa"), "The end of the identifier, without the variant")
        assertTrue(matches("acme/lumen-ios", "Lights", "com.acme.lumen"))
        assertFalse(matches("acme/lumen-android", "Lights", "com.acme.lumen"))
        assertTrue(matches("acme/lumen-android", "Lights", "com.acme.lumen", DeliveryStore.GOOGLE_PLAY))
        assertFalse(matches("acme/lumen-website", "Lights", "com.acme.lumen"))
        assertFalse(matches("acme/pay-ios", "Wallet", "com.acme.pay"), "Too short to tell")
        assertFalse(matches("acme/---", "···", "com.acme.wallet"))
        assertEquals("com.test", DeliveryLinks.baseIdentifier("com.test"))
    }

    @Test
    fun theProcessingEndsWhenItIsSeen() {
        fun build(id: String, state: String, minutesAgo: Int) =
            BuildModel(id, version = id, processingState = state, uploadedDate = now - minutesAgo.minutes)
        val first = null.merged(listOf(build("1", "valid", 60), build("2", "PROCESSING", 5)), "a", "app", now)
        assertEquals(listOf("2", "1"), first.builds.map { it.id })
        assertTrue(first.builds.all { it.processedAt == null })
        val later = now + 90.seconds
        val second = first.merged(listOf(build("2", "VALID", 5), build("1", "VALID", 60)), "a", "app", later)
        assertEquals(listOf(later, null), second.builds.map { it.processedAt })
        val third = second.merged(List(12) { build("${it + 1}", "VALID", 60 - it) }, "a", "app", later + 1.minutes)
        assertEquals(BUILD_LIMIT, third.builds.size)
        assertEquals(listOf(DeliveryStoreBuild.State.READY), second.storeBuilds("k").map { it.state }.distinct())
        assertNull(second.copy(builds = second.builds.map { it.copy(processingState = "NEW") }).storeBuilds("k").firstOrNull())
    }

    @Test
    fun theMemoryForgets() {
        val many = List(MEMORY_SIZE + 5) { "r$it" to now - it.minutes }.toMap() + ("old" to now - 31.days)
        val pruned = DeliveryMemory(matchedRuns = many, endedDeliveries = mapOf("e" to now)).pruned(now)
        assertEquals(MEMORY_SIZE, pruned.matchedRuns.size)
        assertTrue("r0" in pruned.matchedRuns && "old" !in pruned.matchedRuns)
        assertEquals(1, pruned.endedDeliveries.size)
    }
}
