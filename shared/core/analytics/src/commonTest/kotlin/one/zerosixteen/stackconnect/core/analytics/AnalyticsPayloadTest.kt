package one.zerosixteen.stackconnect.core.analytics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnalyticsPayloadTest {
    @Test
    fun reservedAndMalformedNamesAreDropped() {
        listOf("firebase_x", "GA_x", "session_start", "1abc", "has space", "").forEach { assertNull(AnalyticsPayload.eventName(it), it) }
        assertEquals("a".repeat(40), AnalyticsPayload.eventName("a".repeat(60)))
    }

    @Test
    fun valuesAreFitted() {
        val fitted = AnalyticsPayload.parameters(
            mapOf("text" to "x".repeat(200).analytics, "flag" to true.analytics, "bad" to Double.NaN.analytics, "n" to 3.analytics),
        )

        assertEquals("x".repeat(100).analytics, fitted["text"])
        assertEquals("true".analytics, fitted["flag"])
        assertEquals(3.analytics, fitted["n"])
        assertTrue("bad" !in fitted)
    }

    @Test
    fun keepsTheFirst25InAlphabeticalOrder() {
        val fitted = AnalyticsPayload.parameters((10 until 50).associate { "p$it" to it.analytics })

        assertEquals((10 until 35).map { "p$it" }, fitted.keys.toList())
    }

    @Test
    fun userPropertiesAreCut() {
        assertEquals("v".repeat(36), AnalyticsPayload.userProperty("ui_layout", "v".repeat(50))?.second)
        assertNull(AnalyticsPayload.userProperty("user_id", "x"))
    }
}
