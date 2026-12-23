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
class DiffRows private constructor(val all: List<DiffRow>) {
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
