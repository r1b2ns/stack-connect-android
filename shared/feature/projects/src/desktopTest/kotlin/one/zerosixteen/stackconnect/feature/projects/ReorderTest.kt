package one.zerosixteen.stackconnect.feature.projects

import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectPlace
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListSection
import one.zerosixteen.stackconnect.feature.projects.list.ProjectRow
import one.zerosixteen.stackconnect.feature.projects.list.canMoveTo
import one.zerosixteen.stackconnect.feature.projects.list.places
import one.zerosixteen.stackconnect.feature.projects.list.reorderLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The rules of the list that is dragged. */
class ReorderTest {
    private fun row(id: String, groupId: String? = null) = ProjectRow(id, id, ProjectLook.Default, emptyMap(), groupId)

    private val sections = listOf(
        ProjectListSection("g", "Mobile", listOf(row("1", "g"))),
        ProjectListSection("e", "Empty", emptyList()),
        ProjectListSection(null, null, listOf(row("2"))),
    )

    @Test
    fun aProjectBelongsToTheHeaderAboveIt() {
        val lines = reorderLines(sections)
        assertEquals(listOf("header.g", "1", "header.e", "header.null", "2"), lines.map { it.key })
        assertEquals(listOf(ProjectPlace("1", "g"), ProjectPlace("2", null)), places(lines))

        val moved = lines.toMutableList().apply { add(2, removeAt(4)) }
        assertEquals(listOf(ProjectPlace("1", "g"), ProjectPlace("2", "g")), places(moved))
    }

    @Test
    fun nothingGoesAboveTheFirstHeader() {
        val lines = reorderLines(sections)
        assertFalse(lines.canMoveTo(0))
        assertTrue(lines.canMoveTo(1))
        assertFalse(lines.canMoveTo(lines.size))
    }

    @Test
    fun withoutGroupsThereAreNoHeadersAndTheFirstPlaceIsFree() {
        val lines = reorderLines(sections.drop(2))
        assertEquals(listOf("2"), lines.map { it.key })
        assertTrue(lines.canMoveTo(0))
        assertEquals(listOf(ProjectPlace("2", null)), places(lines))
    }

    @Test
    fun aGroupCanStillLoseItsLastProjectToNone() {
        val lines = reorderLines(sections.take(1))
        assertEquals(listOf("header.g", "1", "header.null"), lines.map { it.key })
    }
}
