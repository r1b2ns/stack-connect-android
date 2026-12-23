package one.zerosixteen.stackconnect.core.designsystem.code

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiffRowsTest {
    private val rows = DiffRows.of(
        listOf(
            DiffHunk(
                "@@ -98,3 +98,3 @@",
                98,
                listOf(
                    DiffLine(DiffLine.Kind.CONTEXT, 98, 98, "a"),
                    DiffLine(DiffLine.Kind.REMOVED, 99, null, "\told\r"),
                    DiffLine(DiffLine.Kind.ADDED, null, 99, "new"),
                    DiffLine(DiffLine.Kind.CONTEXT, 100, 100, "b"),
                ),
            ),
        ),
    )

    @Test
    fun aHunkIsAHeaderAndItsLines() {
        assertEquals(listOf(0, 1, 2, 3, 4), rows.all.map { it.id })
        assertEquals(DiffRow.Kind.HUNK, rows.all.first().kind)
        assertEquals(98, rows.all.first().number)
        assertEquals("    old", rows.all[2].text)
        assertEquals(99, rows.all[2].number)
        assertEquals(1, rows.additions)
        assertEquals(1, rows.deletions)
    }

    @Test
    fun onlyChangesKeepsHeadersAndIds() {
        assertEquals(listOf(0, 2, 3), rows.changes.map { it.id })
    }

    @Test
    fun columnsFitTheLargestNumberAndTheLongestLine() {
        assertEquals(3, rows.numberDigits)
        assertEquals("@@ -98,3 +98,3 @@".length, rows.widestColumns)
        assertEquals(2, DiffRows.of(emptyList()).numberDigits)
    }

    @Test
    fun aPlainFileIsNumberedFromOne() {
        val file = DiffRows.ofText("one\ntwo\n")
        assertEquals(listOf(1, 2), file.all.map { it.newNumber })
        assertTrue(file.changes.isEmpty())
    }

    @Test
    fun aMinifiedLineIsCut() {
        val text = DiffRows
            .ofText("x".repeat(5_000))
            .all
            .single()
            .text
        assertEquals(DiffRows.MAX_COLUMNS + 1, text.length)
        assertTrue(text.endsWith("…"))
    }

    @Test
    fun everyMergeDrawingIsWhole() {
        MergeMethod.entries.forEach { method ->
            val scene = method.scene
            scene.edges.forEach { edge ->
                val from = scene.node(edge.from)
                val to = scene.node(edge.to)
                assertTrue(from.x < to.x, "$method ${edge.from}-${edge.to} goes back in time")
            }
            assertTrue(scene.nodes.all { it.x in 0f..MergeScene.WIDTH })
            assertEquals(method == MergeMethod.MERGE_COMMIT || method == MergeMethod.SEMI_LINEAR, scene.nodes.any { it.isMerge })
        }
    }
}
