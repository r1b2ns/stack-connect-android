package one.zerosixteen.stackconnect.feature.code.diff

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.designsystem.code.FileChange
import one.zerosixteen.stackconnect.core.designsystem.code.StackFileChangeBadge
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind

/** A file that a commit or a pull request changed. */
@Composable
internal fun FileChangeItem(
    file: CodeFileChange,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    isSelected: Boolean? = null,
    /** More about the file, below its folder. */
    facts: (@Composable () -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
) {
    val folder = file.path.substringBeforeLast('/', "")
    StackRow(
        modifier,
        RowAction.Click(isSelected, onOpen),
        position,
        leading = { StackFileChangeBadge(file.kind.change) },
        trailing = {
            val additions = file.additions
            val deletions = file.deletions
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (additions != null && deletions != null) StackLineCounts(additions, deletions)
                menu?.invoke()
            }
        },
        supporting = if (folder.isEmpty() && facts == null) {
            null
        } else {
            {
                Column {
                    if (folder.isNotEmpty()) Text(folder, maxLines = 1, overflow = TextOverflow.StartEllipsis)
                    facts?.invoke()
                }
            }
        },
    ) { Text(file.path.substringAfterLast('/')) }
}

internal val CodeFileChangeKind.change: FileChange
    get() = when (this) {
        CodeFileChangeKind.ADDED -> FileChange.ADDED
        CodeFileChangeKind.MODIFIED -> FileChange.MODIFIED
        CodeFileChangeKind.DELETED -> FileChange.DELETED
        CodeFileChangeKind.RENAMED -> FileChange.RENAMED
    }

internal val previewFiles = listOf(
    CodeFileChange("Trailhead/Map/MapScreen.swift", kind = CodeFileChangeKind.MODIFIED, additions = 12, deletions = 4),
    CodeFileChange("docs/caching.md", kind = CodeFileChangeKind.ADDED, additions = 40, deletions = 0),
    CodeFileChange("docs/architecture.md", "docs/design.md", CodeFileChangeKind.RENAMED, 0, 0),
    CodeFileChange("Package.resolved", kind = CodeFileChangeKind.DELETED, additions = 0, deletions = 812),
)
