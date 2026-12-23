package one.zerosixteen.stackconnect.feature.projects

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.deliveries.DeliverySource
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.navigation.DeliveryLookup
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.feature.projects.common.isAvailable
import one.zerosixteen.stackconnect.feature.projects.common.route
import one.zerosixteen.stackconnect.feature.projects.delivery.DeliveryLink
import one.zerosixteen.stackconnect.feature.projects.delivery.DeliveryViewModel
import one.zerosixteen.stackconnect.feature.projects.delivery.playConsoleUrl
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class DeliveryTest {
    private suspend fun Demo.route(runId: String): DeliveryRoute {
        val delivery = koin.get<DeliverySource>().deliveries(Clock.System.now()).first { it.run.id == runId }
        return DeliveryRoute(delivery.accountId, delivery.repository.id, runId)
    }

    private fun Demo.tracker(route: DeliveryRoute): DeliveryViewModel {
        val model = keep(koin.get<DeliveryViewModel> { parametersOf(route) })
        launch { model.follow() }
        return model
    }

    @Test
    fun aReadyDeliveryLeadsToTheStoreAndTheHost() = demoTest {
        val state = tracker(route("8119")).state.until { it.job != null }
        assertEquals(DeliveryState.READY, state.delivery?.state)
        assertEquals("Archive and upload to TestFlight", state.job)
        assertNotNull(state.testers)
        val build = assertNotNull(state.delivery)
            .targets
            .single()
            .build.id
        assertEquals(build, assertIs<DeliveryLink.TestFlight>(state.links.first()).buildId)
        assertEquals(listOf("8119"), reportedRuns.value)
        assertIs<DeliveryLink.CodeHost>(state.links.last())
        assertEquals(1, tracker.count(AnalyticsAction.DELIVERY_OPENED))
    }

    @Test
    fun aFailedDeliveryCountsAsSeen() = demoTest {
        val state = tracker(route("8102")).state.until { it.delivery != null && it.links.isNotEmpty() }
        val delivery = assertNotNull(state.delivery)
        assertEquals(DeliveryState.FAILED, delivery.state)
        assertTrue(state.links.none { it is DeliveryLink.TestFlight })
        koin
            .get<StackDatabase>()
            .nowCardDao()
            .observeAll()
            .until { all -> all.any { it.cardId == delivery.cardId && it.seenAt != null } }
    }

    @Test
    fun googlePlayOpensTheListOfTheDeveloper() = demoTest {
        val state = tracker(route("42001-run-internal")).state.until { it.delivery != null && it.links.isNotEmpty() }
        assertIs<DeliveryLink.PlayConsole>(state.links.first())
        assertEquals("https://play.google.com/console", playConsoleUrl(null))
        assertEquals("https://play.google.com/console", playConsoleUrl("abc"))
        assertEquals("https://play.google.com/console/u/0/developers/123/app-list", playConsoleUrl("123"))
    }

    @Test
    fun aLinkKnowsWhichDeliveriesAreHere() = demoTest {
        val lookup = koin.get<DeliveryLookup>()
        val route = route("8119")
        assertTrue(lookup.isAvailable(route.accountId, route.repositoryId, route.runId))
        assertFalse(lookup.isAvailable(route.accountId, route.repositoryId, "gone"))
        val state = tracker(route.copy(runId = "gone")).state.until { !it.isLoading }
        assertNull(state.delivery)
    }

    @Test
    fun aPullSyncsAndReadsTheJobAgain() = demoTest {
        val model = tracker(route("8119"))
        model.state.until { it.job != null }
        model.refresh()
        model.state.until { it.isRefreshing }
        assertNotNull(model.state.until { !it.isRefreshing }.job)
    }
}
