package one.zerosixteen.stackconnect.core.designsystem.code

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeHighlighterTest {
    private fun parts(file: String, text: String): List<Pair<String, CodeToken>> {
        val lines = text.lines()
        return assertNotNull(CodeHighlighter.of(file))
            .spans(lines)
            .flatMapIndexed { index, spans -> spans.map { lines[index].substring(it.start, it.end) to it.token } }
    }

    @Test
    fun colorsWhatItKnows() {
        assertEquals(
            listOf(
                "val" to CodeToken.KEYWORD,
                "\"a // \\\" b\"" to CodeToken.STRING,
                "1.5" to CodeToken.NUMBER,
                "// end" to CodeToken.COMMENT,
            ),
            parts("Route.kt", "val valid = \"a // \\\" b\" + 1.5 // end"),
        )
    }

    @Test
    fun aCommentGoesOverLines() {
        assertEquals(
            listOf("/* one" to CodeToken.COMMENT, "two */" to CodeToken.COMMENT, "return" to CodeToken.KEYWORD),
            parts("a.swift", "/* one\ntwo */ return"),
        )
    }

    @Test
    fun everyLanguageKeepsToItsLines() {
        val odd = listOf("", "'", "\"\"\"", "/*", "\\", "\"\\", "#", "a#b", "<!--", "`", "1.", "é_1 @", "-- select")
        for (file in listOf("a.kt", "a.py", "a.rb", "a.sh", "a.json", "a.sql", "a.xml", "a.css", "a.rs", "a.ts", "Makefile", "a.toml")) {
            assertNotNull(CodeHighlighter.of(file)).spans(odd).forEachIndexed { index, spans ->
                assertTrue(spans.all { it.start >= 0 && it.start < it.end && it.end <= odd[index].length }, "$file ${odd[index]}")
                assertTrue(spans.zipWithNext().all { (one, two) -> one.end <= two.start })
            }
        }
        assertNull(CodeHighlighter.of("notes.txt"))
    }

    @Test
    fun aDiffReadsTheOldAndTheNewTextApart() {
        val rows = DiffRows
            .of(
                listOf(
                    DiffHunk(
                        "@@ -1,2 +1,2 @@",
                        1,
                        listOf(
                            DiffLine(DiffLine.Kind.REMOVED, 1, null, "/* old"),
                            DiffLine(DiffLine.Kind.ADDED, null, 1, "let a = 1"),
                            DiffLine(DiffLine.Kind.ADDED, null, 2, "let b"),
                        ),
                    ),
                ),
            ).highlighted("a.swift")
        assertEquals(CodeToken.COMMENT, rows.spansOf(rows.all[1]).single().token)
        assertEquals(CodeToken.KEYWORD, rows.spansOf(rows.all[3]).single().token)
    }

    @Test
    fun aLongFileStaysPlain() {
        val rows = DiffRows.ofText("let a\n".repeat(CodeHighlighter.MAX_LINES + 1)).highlighted("a.swift")
        assertTrue(rows.all.all { rows.spansOf(it).isEmpty() })
    }
}
