package one.zerosixteen.stackconnect.feature.firebase

import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsPropertyInfo
import io.ktor.client.request.request
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_ga_minutes
import one.zerosixteen.stackconnect.core.resources.android_ga_seconds
import one.zerosixteen.stackconnect.feature.firebase.analytics.DashboardViewModel
import one.zerosixteen.stackconnect.feature.firebase.analytics.columnsFor
import one.zerosixteen.stackconnect.feature.firebase.analytics.duration
import one.zerosixteen.stackconnect.feature.firebase.analytics.money
import one.zerosixteen.stackconnect.feature.firebase.common.AccessRequest
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DashboardTest {
    private fun Demo.dashboard() = keep(koin.get<DashboardViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    private class NoDashboard(
        private val real: FirebaseConnection,
        private val answer: Outcome.Failure,
        private val property: Outcome<AnalyticsPropertyInfo?>? = null,
    ) : FirebaseConnection by real {
        override suspend fun dashboard(projectId: String): Outcome<AnalyticsDashboardInfo> = answer

        override suspend fun analyticsProperty(projectId: String) = property ?: real.analyticsProperty(projectId)
    }

    private val forbidden = Outcome.Failure(AppError.Forbidden("no"))

    @Test
    fun theNumbersLoadAndAreLeftForTheNowTab() = demoTest {
        val id = CacheIds.firebaseNumbers(NORTHWIND, TRAILHEAD)
        val caches = koin.get<CacheStore>()
        caches.delete(CacheTypes.firebaseNumbers, id)
        val dashboard = checkNotNull(dashboard().state.until { it.dashboard != null && !it.load.isSyncing }.dashboard)
        assertTrue(dashboard.topEvents.isNotEmpty())
        val metrics = assertNotNull(caches.find(CacheTypes.firebaseNumbers, id)?.metrics)
        assertEquals(dashboard.activeUsers.latest?.daily, metrics.daily)
    }

    @Test
    fun aMissingRoleIsAskedForWhereItIsMissing() = demoTest {
        answer { NoDashboard(it, forbidden) }
        val property = dashboard()
            .state
            .until { it.load.failure != null }
            .load.failure
        assertEquals(AccessRequest.Kind.ANALYTICS_PROPERTY, assertIs<FirebaseFailure.Refused>(property).request?.kind)
        answer { NoDashboard(it, forbidden, forbidden) }
        val project = dashboard()
            .state
            .until { it.load.failure != null }
            .load.failure
        assertEquals(AccessRequest.Kind.ANALYTICS, assertIs<FirebaseFailure.Refused>(project).request?.kind)
    }

    @Test
    fun theLastNumbersStayWhenARefreshFails() = demoTest {
        val model = dashboard()
        val before = model.state.until { it.dashboard != null && !it.load.isSyncing }.dashboard
        answer { NoDashboard(it, offline()) }
        model.refresh()
        val state = model.state.until { it.load.failure != null }
        assertEquals(before, state.dashboard)
        assertNull(state.load.blocking(hasContent = true))
        assertNotNull(model.notices.first().actionText)
    }

    @Test
    fun noTileIsLeftAloneWhenTwoRowsAreEven() {
        assertEquals(listOf(1, 2, 2, 4, 4), listOf(0.8f, 2.1f, 3.4f, 4f, 9f).map { columnsFor(4, it) })
        assertEquals(listOf(1, 2, 3), listOf(1f, 2f, 3.2f).map { columnsFor(3, it) })
    }

    @Test
    fun durationsAndUnknownCurrenciesAreWritten() {
        assertEquals(UiText.of(Res.string.android_ga_minutes, 2, 14), duration(134.2))
        assertEquals(UiText.of(Res.string.android_ga_seconds, 8), duration(8.0))
        assertTrue("XX1" in money(4.0, "XX1"))
    }
}
