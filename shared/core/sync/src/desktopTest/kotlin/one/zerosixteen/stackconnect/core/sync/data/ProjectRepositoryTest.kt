package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class ProjectRepositoryTest {
    private val first = StackProjectItem.Repository("a", CodeHostKind.GITHUB, "northwind/one")
    private val second = StackProjectItem.Repository("a", CodeHostKind.GITHUB, "northwind/two")
    private val unreadable = StackProjectItem.Unknown(buildJsonObject { put("type", JsonPrimitive("later")) })

    private fun project(id: String, vararg items: StackProjectItem, groupId: String? = null) =
        StackProject(id, "Trailhead", items.toList(), createdAt = Instant.fromEpochMilliseconds(0), sortIndex = 0, groupId = groupId)

    private fun group(id: String) = StackProjectGroup(id, "Clients", Instant.fromEpochMilliseconds(0), sortIndex = 0)

    private fun test(block: suspend ProjectRepository.(StackDatabase) -> Unit) = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        ProjectRepository(database.projectDao()).block(database)
        database.close()
    }

    @Test
    fun quickChangesAreAllKept() = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        val projects = ProjectRepository(database.projectDao())
        projects.add(project("p"))

        listOf(first, second).map { launch(Dispatchers.Default) { projects.setLinked("p", it, isLinked = true) } }.joinAll()
        projects.setLinked("p", first, isLinked = true)
        assertEquals(setOf(first, second), projects.itemsOf("p").toSet())
        assertEquals(2, projects.itemsOf("p").size)

        projects.setLinked("p", first, isLinked = false)
        assertEquals(listOf<StackProjectItem>(second), projects.itemsOf("p"))
        assertIs<AppError.NotFound>(projects.setLinked("gone", first, isLinked = true).errorOrNull())
        database.close()
    }

    @Test
    fun aNewProjectGoesToTheEnd() = test {
        add(project("p", first))
        add(project("q", first, groupId = "gone"))
        assertEquals(listOf("p" to 0, "q" to 1), observe().first().map { it.id to it.sortIndex })
        assertEquals(listOf<StackProjectItem>(first), itemsOf("q"))
        assertEquals(null, observe("q").first()?.groupId)
    }

    @Test
    fun aLinkOfALaterVersionSurvivesNewItems() = test {
        add(project("p", first, unreadable))
        assertEquals(listOf(second, unreadable), setItems("p", listOf(second, second)).getOrNull()?.items)
    }

    @Test
    fun onlyAnItemOfTheProjectCanBePinned() = test {
        add(project("p", first))
        assertEquals(emptyList(), setPinned("p", second, isPinned = true).getOrNull()?.favoriteItems)
        assertEquals(listOf<StackProjectItem>(first), setPinned("p", first, isPinned = true).getOrNull()?.favoriteItems)
        assertEquals(emptyList(), setItems("p", listOf(second)).getOrNull()?.favoriteItems)
    }

    @Test
    fun aMovedProjectGoesToTheEndOfItsGroup() = test {
        addGroup(group("g"))
        listOf("p", "q", "r").forEach { add(project(it)) }
        move(listOf("q", "p"), "g")
        assertEquals(listOf("r" to null, "q" to "g", "p" to "g"), places())
        assertIs<AppError.NotFound>(move("r", "gone").errorOrNull())

        deleteGroup("g")
        assertEquals(listOf("r" to null, "q" to null, "p" to null), places())
    }

    @Test
    fun theListTakesTheOrderOfTheUser() = test {
        addGroup(group("g"))
        listOf("p", "q", "r").forEach { add(project(it)) }
        arrange(listOf(ProjectPlace("q", "g"), ProjectPlace("p", null)))
        assertEquals(listOf("q" to "g", "p" to null, "r" to null), places())
    }

    @Test
    fun groupsAreRenamedAndOrdered() = test {
        listOf("g", "h", "i").forEach { addGroup(group(it)) }
        renameGroup("h", "Team")
        arrangeGroups(listOf("i", "h"))
        assertEquals(listOf("i" to "Clients", "h" to "Team", "g" to "Clients"), observeGroups().first().map { it.id to it.name })
        assertIs<AppError.NotFound>(renameGroup("gone", "Team").errorOrNull())
    }

    private suspend fun ProjectRepository.places() = observe().first().map { it.id to it.groupId }

    private suspend fun ProjectRepository.itemsOf(id: String) = observe().first().first { it.id == id }.items
}
