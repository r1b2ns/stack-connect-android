package one.zerosixteen.stackconnect.feature.projects

import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectState
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectViewModel
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectWindow
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TRAILHEAD = "5C0FFEE0-0000-4000-8000-0000000DE770"

class ProjectTest {
    private fun Demo.project(id: String = TRAILHEAD) = keep(koin.get<ProjectViewModel> { parametersOf(id) })

    private suspend fun Demo.stored() = koin.get<ProjectRepository>().observe(TRAILHEAD).first()

    private fun ProjectState.all() = contents.pinned + contents.groups.values.flatten()

    @Test
    fun theFirebaseProjectsAreReadForTheirNames() = demoTest {
        val state = project().state.until { it.contents.count == 4 && it.all().none { item -> item.isMissing } }
        assertEquals("Trailhead", state.project?.name)
        assertTrue(state.all().any { it.item is StackProjectItem.FirebaseProject && it.title.isNotEmpty() })
    }

    @Test
    fun anItemIsPinnedInTheProjectAndLeavesItsSection() = demoTest {
        val model = project()
        val state = model.state.until { it.contents.groups[ProjectItemKind.CODE] != null }
        val repository = state.contents.groups
            .getValue(ProjectItemKind.CODE)
            .single()
        model.setPinned(repository, isPinned = true)
        val pinned = model.state.until { it.contents.pinned.any { item -> item.item == repository.item } }
        assertFalse(ProjectItemKind.CODE in pinned.contents.groups)
        model.setPinned(repository, isPinned = false)
        model.state.until { ProjectItemKind.CODE in it.contents.groups }
        assertEquals(2, tracker.count(AnalyticsAction.TOGGLE_FAVORITE))
    }

    @Test
    fun unpinningAlsoTakesThePinOffTheListOfTheAccount() = demoTest {
        val apps = koin.get<PlayAppRepository>()
        val item = StackProjectItem.GooglePlayApp(FakeAccountIds.GOOGLE_PLAY, "com.northwind.trailhead")
        apps.setFavorite(item.accountId, item.packageName, isFavorite = true)
        val model = project()
        val pinned = model.state.until { it.contents.pinned.any { candidate -> candidate.item == item } }
        model.setPinned(pinned.contents.pinned.first { it.item == item }, isPinned = false)
        model.state.until { it.contents.pinned.none { candidate -> candidate.item == item } }
        assertFalse(
            apps
                .observeApps()
                .first()
                .first { it.item.packageName == item.packageName }
                .item.isFavorite,
        )
    }

    @Test
    fun aRemovedItemComesBackWithItsPin() = demoTest {
        val model = project()
        val item = model.state
            .until { it.contents.count == 4 }
            .contents.groups.values
            .flatten()
            .first()
        model.setPinned(item, isPinned = true)
        model.state.until { it.contents.pinned.any { pinned -> pinned.item == item.item } }
        model.remove(item)
        model.state.until { it.contents.count == 3 }
        val notice = model.notices.first()
        assertNotNull(notice.actionText)
        notice.onAction()
        model.state.until { it.contents.count == 4 && it.contents.pinned.any { pinned -> pinned.item == item.item } }
    }

    @Test
    fun linkingReplacesTheItems() = demoTest {
        val model = project()
        model.state.until { it.contents.count == 4 }
        model.openItems()
        assertIs<ProjectWindow.Items>(model.window.value)
        model.link(emptyList())
        assertNull(model.window.value)
        model.state.until { it.contents.count == 0 }
        assertEquals(emptyList(), stored()?.items)
    }

    @Test
    fun aDeletedProjectIsSaidToBeSo() = demoTest {
        val model = project()
        model.state.until { it.project != null }
        model.delete()
        model.isDeleted.until { it }
        assertNull(model.state.until { it.project == null }.project)
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_PROJECT))
    }

    @Test
    fun aLinkToAnUnknownProjectFindsNothing() = demoTest {
        val state = project("gone").state.until { !it.isLoading }
        assertNull(state.project)
    }
}
