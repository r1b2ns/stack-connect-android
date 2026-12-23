package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import one.zerosixteen.stackconnect.core.designsystem.code.CodeHighlighter
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeTreeEntry
import one.zerosixteen.stackconnect.core.model.CodeTreeEntryKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_files_code
import one.zerosixteen.stackconnect.core.resources.code_files_empty_folder
import one.zerosixteen.stackconnect.core.resources.code_files_submodule
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.codeRef
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.asFileSize
import one.zerosixteen.stackconnect.feature.code.isTag
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class FilesActions(
    val onBack: () -> Unit,
    val onOpen: (CodeTreeEntry) -> Unit,
    /** Goes this many folders up. */
    val onUp: (Int) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun FilesScreen(
    repositoryName: String,
    state: FilesState,
    actions: FilesActions,
    snackbar: StackSnackbarState,
    selectedPath: String? = null,
) = StackScaffold(
    topBar = {
        val folder = state.path.substringAfterLast('/')
        StackTopAppBar(
            folder.ifEmpty { stringResource(Res.string.code_files_code) },
            subtitle = state.reference.name,
            onBack = actions.onBack,
            scrollBehavior = it,
        )
    },
    snackbar = snackbar,
) { padding ->
    PartContent(state.entries, actions.onRetry, actions.onUpdateToken, padding) { entries ->
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                if (state.path.isNotEmpty()) item(key = "path") { Breadcrumb(repositoryName, state.path, actions.onUp) }
                state.entries.problem?.let { problem ->
                    item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin())) }
                }
                if (entries.isEmpty()) {
                    item(key = "empty") { StackEmptyState(stringResource(Res.string.code_files_empty_folder), icon = StackIcons.Folder) }
                }
                stackGroup(entries, key = CodeTreeEntry::path) { entry, position ->
                    EntryRow(entry, position, selectedPath?.let { it == entry.path }) { actions.onOpen(entry) }
                }
            }
        }
    }
}

/** The way from the root to this folder. Each part goes back to its folder. */
@Composable
private fun Breadcrumb(repositoryName: String, path: String, onUp: (Int) -> Unit) {
    val parts = listOf(repositoryName) + path.split('/')
    val list = rememberLazyListState(initialFirstVisibleItemIndex = parts.lastIndex)
    LazyRow(state = list, contentPadding = PaddingValues(horizontal = screenMargin()), verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(parts) { index, part ->
            val isLast = index == parts.lastIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                StackButton(part, { onUp(parts.lastIndex - index) }, emphasis = ButtonEmphasis.TEXT, enabled = !isLast)
                if (!isLast) Text("/", Modifier.clearAndSetSemantics { }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EntryRow(entry: CodeTreeEntry, position: RowPosition, isSelected: Boolean?, onOpen: () -> Unit) {
    val isSubmodule = entry.kind == CodeTreeEntryKind.SUBMODULE
    StackListRow(
        entry.name,
        value = if (isSubmodule) stringResource(Res.string.code_files_submodule) else entry.sizeBytes?.asFileSize(),
        leading = {
            val isFolder = entry.kind == CodeTreeEntryKind.DIRECTORY
            StackIcon(
                entry.icon,
                contentDescription = null,
                tint = if (isFolder) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        },
        onClick = if (isSubmodule) null else onOpen,
        isSelected = isSelected,
        position = position,
    )
}

private val CodeTreeEntry.icon: DrawableResource
    get() = when (kind) {
        CodeTreeEntryKind.DIRECTORY -> StackIcons.Folder
        CodeTreeEntryKind.SYMLINK -> StackIcons.Link
        CodeTreeEntryKind.SUBMODULE -> StackIcons.Package2
        CodeTreeEntryKind.FILE -> iconOf(name)
    }

private fun iconOf(name: String): DrawableResource = when (name.substringAfterLast('.', "").lowercase()) {
    in pictures, "svg", "pdf" -> StackIcons.Image
    "zip", "gz", "tar", "xcframework", "a", "aar", "jar" -> StackIcons.Package2
    "md", "markdown", "txt", "" -> StackIcons.Description
    else -> if (CodeHighlighter.of(name) == null) StackIcons.Description else StackIcons.Code
}

private val previewEntries = listOf(
    CodeTreeEntry("docs", "docs", CodeTreeEntryKind.DIRECTORY),
    CodeTreeEntry("map-style", "map-style", CodeTreeEntryKind.SUBMODULE),
    CodeTreeEntry("Package.swift", "Package.swift", CodeTreeEntryKind.FILE, 1_840),
    CodeTreeEntry("README.md", "README.md", CodeTreeEntryKind.FILE, 820),
)
private val noActions = FilesActions({}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun FilesPreview() = PreviewTheme {
    val state = FilesState(CodeHostKind.GITHUB, codeRef("main", isTag = false), "Trailhead/Map", Part(previewEntries, isLoading = false))
    FilesScreen("trailhead-ios", state, noActions, rememberStackSnackbarState())
}
