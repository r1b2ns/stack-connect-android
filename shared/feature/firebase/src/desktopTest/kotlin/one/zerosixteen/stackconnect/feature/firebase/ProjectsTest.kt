package one.zerosixteen.stackconnect.feature.firebase

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.data.FirebaseService
import one.zerosixteen.stackconnect.feature.firebase.data.ServiceOrder
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.projects.ProjectListViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectsTest {
    private fun Demo.list() = keep(koin.get<ProjectListViewModel> { parametersOf(NORTHWIND) })

    private fun Demo.detail(projectId: String = TRAILHEAD) =
        keep(koin.get<ProjectDetailViewModel> { parametersOf(NORTHWIND, projectId) })

    private class NoProjects(real: FirebaseConnection, private val answer: Outcome.Failure) : FirebaseConnection by real {
        override suspend fun projects() = answer
    }

    @Test
    fun projectsShowByName() = demoTest {
        val state = list().state.until { it.projects != null && !it.load.isSyncing }
        assertEquals(listOf(MOSAIC, TRAILHEAD), state.projects?.map { it.projectId })
        assertNull(state.issue)
    }

    @Test
    fun theLastListStaysWhenGoogleCannotBeReached() = demoTest {
        list().state.until { it.projects != null && !it.load.isSyncing }
        answer { NoProjects(it, offline()) }
        val again = list()
        val state = again.state.until { it.load.failure != null }
        assertEquals(2, state.projects?.size)
        assertNull(state.load.blocking(hasContent = true))
        assertNotNull(again.notices.first().actionText)
    }

    @Test
    fun withoutAListTheFailureTakesTheScreen() = demoTest {
        forgetLists()
        answer { NoProjects(it, offline()) }
        val state = list().state.until { it.load.failure != null }
        assertNull(state.projects)
        assertIs<FirebaseFailure.Other>(state.load.blocking(hasContent = false))
    }

    @Test
    fun anExpiredLoginTakesTheScreenAlsoOverAList() = demoTest {
        list().state.until { it.projects != null && !it.load.isSyncing }
        answer { NoProjects(it, Outcome.Failure(AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED))) }
        val state = list().state.until { it.load.failure != null }
        assertIs<FirebaseFailure.SignIn>(state.load.blocking(hasContent = true))
    }

    @Test
    fun aLimitedAccountShowsOnlyItsProjects() = demoTest {
        val accounts = koin.get<AccountRepository>()
        accounts.find(NORTHWIND)?.let { accounts.update(it.copy(appsBundles = listOf(MOSAIC))) }
        val state = list().state.until { it.projects != null && !it.load.isSyncing }
        assertEquals(listOf(MOSAIC), state.projects?.map { it.projectId })
        assertTrue(detail().state.until { !it.load.isSyncing }.isGone)
    }

    @Test
    fun aProjectOpenedFromElsewhereReadsTheList() = demoTest {
        val state = detail().state.until { it.project != null }
        assertEquals("Trailhead", state.project?.displayName)
        assertEquals(FirebaseService.entries, state.services)
    }

    @Test
    fun theOrderOfTheServicesIsKept() = demoTest {
        val detail = detail()
        detail.state.until { it.project != null }
        detail.move(FirebaseService.ANALYTICS, FirebaseService.APPS)
        detail.saveOrder()
        val stored = koin.get<ServiceOrder>().observe(TRAILHEAD).until { it.first() == FirebaseService.ANALYTICS }
        assertEquals(FirebaseService.APPS, stored[1])
        assertEquals(1, tracker.count(AnalyticsAction.REORDER_SERVICES))
    }

    @Test
    fun aServiceTheStoredOrderDoesNotKnowComesLast() = demoTest {
        val order = koin.get<ServiceOrder>()
        order.save(TRAILHEAD, listOf(FirebaseService.MESSAGING))
        val services = order.observe(TRAILHEAD).first()
        assertEquals(FirebaseService.MESSAGING, services.first())
        assertEquals(FirebaseService.entries.size, services.size)
    }
}
