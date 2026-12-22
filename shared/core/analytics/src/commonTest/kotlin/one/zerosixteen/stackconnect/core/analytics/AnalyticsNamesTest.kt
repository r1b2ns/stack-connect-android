package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Dashboards depend on these names. */
class AnalyticsNamesTest {
    private val snakeCase = Regex("[a-z][a-z0-9]*(_[a-z0-9]+)*")

    @Test
    fun namesAreUniqueSnakeCase() {
        val lists = listOf(
            AnalyticsScreen.entries.map { it.value },
            AnalyticsButton.entries.map { it.value },
            AnalyticsAction.entries.map { it.value },
            AnalyticsUserProperty.entries.map { it.value },
        )

        lists.forEach { names ->
            assertEquals(names.size, names.toSet().size)
            names.forEach { assertTrue(it.matches(snakeCase) && it.length <= AnalyticsPayload.MAX_TEXT, it) }
        }
    }

    @Test
    fun theWholeCatalogueOfIosIsThere() {
        assertTrue(AnalyticsScreen.entries.size >= 271)
        assertTrue(AnalyticsButton.entries.size >= 501)
        assertTrue(AnalyticsAction.entries.size >= 227)
    }

    @Test
    fun userPropertyNamesFitFirebase() =
        AnalyticsUserProperty.entries.forEach { assertEquals(it.value, AnalyticsPayload.userProperty(it.value, "x")?.first) }
}
