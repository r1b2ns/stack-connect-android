package one.zerosixteen.stackconnect.feature.code.diff

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.code.DiffHunk
import one.zerosixteen.stackconnect.core.designsystem.code.DiffLine
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeDiffHunk
import one.zerosixteen.stackconnect.core.model.CodeDiffLineKind
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.toProblem

/** What shows in the place of the diff of one file. */
@Immutable
sealed interface DiffContent {
    data object Loading : DiffContent

    data class Lines(val rows: DiffRows) : DiffContent

    data object Binary : DiffContent

    data object TooLarge : DiffContent

    /** Only its name changed. */
    data object OnlyRenamed : DiffContent

    data object Unchanged : DiffContent

    data class Failed(val problem: Problem) : DiffContent
}

/** The rows of a diff with their colors, worked out off the main thread. */
internal suspend fun Outcome<CodeDiff>.content(file: CodeFileChange, host: CodeHostKind): DiffContent = when (this) {
    is Outcome.Failure -> DiffContent.Failed(error.toProblem(host))
    is Outcome.Success -> withContext(Dispatchers.Default) { value.content(file) }
}

private fun CodeDiff.content(file: CodeFileChange): DiffContent = when {
    isBinary || file.isBinary -> DiffContent.Binary
    isTooLarge || file.isTooLarge -> DiffContent.TooLarge
    hunks.isNotEmpty() -> DiffContent.Lines(DiffRows.of(hunks.map(CodeDiffHunk::toRows)).highlighted(file.path))
    file.kind == CodeFileChangeKind.RENAMED -> DiffContent.OnlyRenamed
    else -> DiffContent.Unchanged
}

private fun CodeDiffHunk.toRows() = DiffHunk(
    header = listOfNotNull("@@ -$oldStart,$oldCount +$newStart,$newCount @@", section).joinToString(" "),
    newStart = newStart,
    lines = lines.map { DiffLine(it.kind.row, it.oldNumber, it.newNumber, it.text) },
)

private val CodeDiffLineKind.row: DiffLine.Kind
    get() = when (this) {
        CodeDiffLineKind.CONTEXT -> DiffLine.Kind.CONTEXT
        CodeDiffLineKind.ADDED -> DiffLine.Kind.ADDED
        CodeDiffLineKind.REMOVED -> DiffLine.Kind.REMOVED
    }
