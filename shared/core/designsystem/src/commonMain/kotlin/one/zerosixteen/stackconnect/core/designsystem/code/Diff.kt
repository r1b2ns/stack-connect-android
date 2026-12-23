package one.zerosixteen.stackconnect.core.designsystem.code

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.kind

/** One changed part of a file, as a code host gives it. */
data class DiffHunk(val header: String, val newStart: Int, val lines: List<DiffLine>)

data class DiffLine(val kind: Kind, val oldNumber: Int?, val newNumber: Int?, val text: String) {
    enum class Kind { CONTEXT, ADDED, REMOVED }
}

/** A row of the diff viewer, ready to draw. [id] is its place in the whole file, also when only changes show. */
@Immutable
data class DiffRow(val id: Int, val kind: Kind, val oldNumber: Int?, val newNumber: Int?, val text: String) {
    enum class Kind { HUNK, CONTEXT, ADDED, REMOVED }

    /** The number TalkBack reads: the new one, the old one of a removed line. */
    val number: Int get() = newNumber ?: oldNumber ?: 0

    val isChange: Boolean get() = kind == Kind.ADDED || kind == Kind.REMOVED
}

/** The rows of a file. Build it once, off the main thread. */
@Immutable
class DiffRows private constructor(val all: List<DiffRow>, private val spans: Map<Int, List<CodeSpan>> = emptyMap()) {
    /** Headers and changed lines. */
    val changes: List<DiffRow> = all.filter { it.kind != DiffRow.Kind.CONTEXT }
    val additions: Int = all.count { it.kind == DiffRow.Kind.ADDED }
    val deletions: Int = all.count { it.kind == DiffRow.Kind.REMOVED }

    /** Length of the longest row and digits of the largest number: they size the columns without measuring. */
    val widestColumns: Int = all.maxOfOrNull { it.text.length } ?: 0
    val numberDigits: Int = maxOf(
        2,
        all
            .maxOfOrNull { maxOf(it.oldNumber ?: 0, it.newNumber ?: 0) }
            ?.toString()
            .orEmpty()
            .length,
    )

    fun spansOf(row: DiffRow): List<CodeSpan> = spans[row.id].orEmpty()

    /**
     * The same rows with the colors of the language of [fileName]. Off the main thread as well. The old and the new text are
     * read apart: a comment that a change opens does not color what it replaced.
     */
    fun highlighted(fileName: String): DiffRows {
        val highlighter = CodeHighlighter.of(fileName)?.takeIf { all.size <= CodeHighlighter.MAX_LINES } ?: return this
        val colored = mutableMapOf<Int, List<CodeSpan>>()

        fun color(rows: List<DiffRow>) = highlighter.spans(rows.map { it.text }).forEachIndexed { index, spans ->
            if (spans.isNotEmpty()) colored[rows[index].id] = spans
        }
        for (hunk in hunks()) {
            color(hunk.filter { it.kind != DiffRow.Kind.ADDED })
            color(hunk.filter { it.kind != DiffRow.Kind.REMOVED })
        }
        return DiffRows(all, colored)
    }

    /** What lies between two headers. */
    private fun hunks(): List<List<DiffRow>> = buildList {
        var current = mutableListOf<DiffRow>()
        for (row in all) {
            if (row.kind == DiffRow.Kind.HUNK) {
                add(current)
                current = mutableListOf()
            } else {
                current += row
            }
        }
        add(current)
    }

    companion object {
        fun of(hunks: List<DiffHunk>): DiffRows {
            var id = 0
            val rows = hunks.flatMap { hunk ->
                listOf(DiffRow(id++, DiffRow.Kind.HUNK, null, hunk.newStart, hunk.header)) +
                    hunk.lines.map { DiffRow(id++, it.kind.row, it.oldNumber, it.newNumber, displayText(it.text)) }
            }
            return DiffRows(rows)
        }

        /** A file without changes. */
        fun ofText(text: String): DiffRows = DiffRows(
            text.removeSuffix("\n").split('\n').mapIndexed { index, line ->
                DiffRow(index, DiffRow.Kind.CONTEXT, null, index + 1, displayText(line))
            },
        )

        private val DiffLine.Kind.row: DiffRow.Kind
            get() = when (this) {
                DiffLine.Kind.CONTEXT -> DiffRow.Kind.CONTEXT
                DiffLine.Kind.ADDED -> DiffRow.Kind.ADDED
                DiffLine.Kind.REMOVED -> DiffRow.Kind.REMOVED
            }

        /** Tabs as spaces, no carriage return, minified lines cut. */
        internal fun displayText(raw: String): String {
            val text = raw.removeSuffix("\r").replace("\t", " ".repeat(TAB_WIDTH))
            return if (text.length > MAX_COLUMNS) text.take(MAX_COLUMNS) + "…" else text
        }

        private const val TAB_WIDTH = 4
        internal const val MAX_COLUMNS = 1_000
    }
}
