package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class ProjectRepositoryTest {
    private val first = StackProjectItem.Repository("a", CodeHostKind.GITHUB, "northwind/one")
    private val second = StackProjectItem.Repository("a", CodeHostKind.GITHUB, "northwind/two")

    @Test
    fun quickChangesAreAllKept() = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        val dao = database.projectDao()
        dao.save(StackProject("p", "Trailhead", createdAt = Instant.fromEpochMilliseconds(0), sortIndex = 0).toEntities())
        val projects = ProjectRepository(dao)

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
    fun aNewProjectGoesToTheEnd() = runBlocking {
        val database = createInMemoryDatabase(Dispatchers.Default)
        val projects = ProjectRepository(database.projectDao())
        listOf("p", "q").forEach { id ->
            projects.add(StackProject(id, "Trailhead", listOf(first), createdAt = Instant.fromEpochMilliseconds(0), sortIndex = 0))
        }
        assertEquals(listOf("p" to 0, "q" to 1), projects.observe().first().map { it.id to it.sortIndex })
        assertEquals(listOf<StackProjectItem>(first), projects.itemsOf("q"))
        database.close()
    }

    private suspend fun ProjectRepository.itemsOf(id: String) = observe().first().first { it.id == id }.items
}
