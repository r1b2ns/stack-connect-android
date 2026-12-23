package one.zerosixteen.stackconnect.feature.projects

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.data.ProjectPlace
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListViewModel
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListWindow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val TRAILHEAD = "5C0FFEE0-0000-4000-8000-0000000DE770"
private const val LEDGER = "5C0FFEE0-0000-4000-8000-0000000DE771"
private val twoProjects = FakeDataMode(isEnabled = true, seedsProjectIcons = true)

class ProjectListTest {
    private fun Demo.list() = keep(koin.get<ProjectListViewModel>())

    @Test
    fun aRowCountsWhatIsLinkedByService() = demoTest {
        val state = list().state.until { state -> state.rows.any { it.counts.size == 4 } }
        val row = state.rows.single { it.id == TRAILHEAD }
        assertEquals(4, row.count)
        assertEquals(ProjectItemKind.entries, row.counts.keys.toList())
        assertIs<ProjectLook.Content.App>(row.look.content)
        assertTrue(state.showsIntro)
        assertTrue(state.showsTip)
        assertTrue(state.groups.isEmpty())
    }

    @Test
    fun theIntroAndTheTipComeOnce() = demoTest {
        val list = list()
        list.state.until { it.showsIntro }
        list.closeIntro()
        list.state.until { !it.showsIntro && it.showsTip }
        list.open(ProjectListWindow.DeleteProject(TRAILHEAD))
        list.state.until { !it.showsTip }
        assertFalse(list().state.until { !it.isLoading }.showsIntro)
    }

    @Test
    fun aNewGroupTakesTheProjectItWasMadeFor() = demoTest(twoProjects) {
        val list = list()
        list.state.until { it.rows.size == 2 }
        list.addGroup("Mobile", movingId = TRAILHEAD)
        val state = list.state.until {
            it.groups
                .singleOrNull()
                ?.rows
                ?.size == 1
        }
        assertEquals(listOf("Mobile", null), state.sections.map { it.name })
        assertEquals(
            TRAILHEAD,
            state.groups
                .single()
                .rows
                .single()
                .id,
        )

        val groupId = state.groups
            .single()
            .id
            .orEmpty()
        list.renameGroup(groupId, "Team")
        list.state.until { it.groups.single().name == "Team" }
        list.move(setOf(LEDGER), groupId)
        assertEquals(
            listOf(TRAILHEAD, LEDGER),
            list.state
                .until { it.sections.size == 1 }
                .rows
                .map { it.id },
        )
        list.deleteGroup(groupId)
        assertEquals(
            2,
            list.state
                .until { it.groups.isEmpty() }
                .rows.size,
        )
    }

    @Test
    fun theOrderIsKept() = demoTest(twoProjects) {
        val list = list()
        list.state.until { it.rows.size == 2 }
        list.arrange(listOf(ProjectPlace(LEDGER, null), ProjectPlace(TRAILHEAD, null)))
        list.state.until { state -> state.rows.map { it.id } == listOf(LEDGER, TRAILHEAD) }
    }

    @Test
    fun aDeletedProjectTakesItsPhotoAlong() = demoTest {
        val name = koin.get<ProjectPhotoStore>().save(byteArrayOf(1)).getOrThrow()
        koin.get<ProjectRepository>().update(TRAILHEAD) { it.copy(icon = StackProjectIcon.Photo(name)) }
        val list = list()
        list.state.until { it.rows.isNotEmpty() }
        list.delete(TRAILHEAD)
        assertTrue(list.state.until { !it.isLoading && it.isEmpty }.isEmpty)
        list.state.until { photos.list().orEmpty().isEmpty() }
        list.isWriting.until { !it }
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_PROJECT))
    }

    @Test
    fun anEmptyDemoHasNoProjects() = demoTest(FakeDataMode(isEnabled = true, startsEmpty = true)) {
        val state = list().state.until { !it.isLoading }
        assertTrue(state.isEmpty)
        assertFalse(state.showsTip)
    }

    @Test
    fun eachEditorIsANewOne() = demoTest {
        val list = list()
        list.open(ProjectListWindow.Editor(groupId = null))
        val first = list.window.value
        list.close()
        list.open(ProjectListWindow.Editor(groupId = null))
        assertNotEquals(first, list.window.value)
    }
}
