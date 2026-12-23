package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeLines
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownBlock
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownBlocks
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_copy_file
import one.zerosixteen.stackconnect.core.resources.android_view_rendered
import one.zerosixteen.stackconnect.core.resources.android_view_source
import one.zerosixteen.stackconnect.core.resources.code_diff_wrap_lines
import one.zerosixteen.stackconnect.core.resources.code_files_binary_title
import one.zerosixteen.stackconnect.core.resources.code_files_preview_message
import one.zerosixteen.stackconnect.core.resources.code_files_too_large_title
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.codeRef
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.isTag
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class FileActions(
    /** `null` in a pane beside the folder. */
    val onBack: (() -> Unit)?,
    val onOpenOnHost: (String) -> Unit,
    val onCopy: (String) -> Unit,
    val onToggleWrap: () -> Unit,
    val onShowSource: (Boolean) -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun FileScreen(target: RepositoryRef, state: FileState, actions: FileActions, snackbar: StackSnackbarState) {
    val content = state.content.value
    StackScaffold(
        fillsWidth = true,
        topBar = { FileBar(state, actions, it) },
        snackbar = snackbar,
    ) { padding ->
        PartContent(state.content, actions.onRetry, actions.onUpdateToken, padding) {
            when (it) {
                is FileContent.Text -> TextFile(target, state, it, actions, padding)
                is FileContent.Picture -> Picture(target, state, it, actions, Modifier.fillMaxSize().padding(padding))
                is FileContent.NotShown -> NotShown(state.host, it, actions, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun FileBar(state: FileState, actions: FileActions, scroll: TopAppBarScrollBehavior) {
    val content = state.content.value
    val url = content?.webUrl
    val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
    val wrapLabel = stringResource(Res.string.code_diff_wrap_lines)
    val copyLabel = stringResource(Res.string.android_copy_file)
    val menu = if (content is FileContent.Text) {
        val showsLines = content.document == null || state.showsSource
        val wrap =
            StackAction(
                wrapLabel,
                StackIcons.WrapText,
                isEnabled = showsLines,
                isChecked = state.wrapsLines,
                onClick = actions.onToggleWrap,
            )
        listOf(listOf(wrap, StackAction(copyLabel, StackIcons.ContentCopy) { actions.onCopy(content.text) }))
    } else {
        emptyList()
    }
    StackTopAppBar(
        state.path.substringAfterLast('/'),
        subtitle = state.reference.name,
        onBack = actions.onBack,
        actions = listOfNotNull(url?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
        menu = menu,
        scrollBehavior = scroll,
    )
}

@Composable
private fun TextFile(target: RepositoryRef, state: FileState, content: FileContent.Text, actions: FileActions, padding: PaddingValues) {
    if (content.document == null) {
        StackCodeLines(content.lines, Modifier.fillMaxSize(), state.wrapsLines, padding)
        return
    }
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        val rendered = stringResource(Res.string.android_view_rendered)
        val source = stringResource(Res.string.android_view_source)
        StackSegmentedChoice(
            listOf(false, true),
            state.showsSource,
            { if (it) source else rendered },
            actions.onShowSource,
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        )
        if (state.showsSource) {
            StackCodeLines(content.lines, Modifier.weight(1f), state.wrapsLines, padding.withoutTop())
        } else {
            ProvideRepositoryImages(target, state.reference) {
                DocumentText(content.document.blocks, padding.withoutTop(), Modifier.weight(1f))
            }
        }
    }
}

/** A Markdown file, part by part: a long one is never laid out at once. */
@Composable
internal fun DocumentText(blocks: List<MarkdownBlock>, padding: PaddingValues, modifier: Modifier = Modifier) =
    LazyColumn(modifier.fillMaxSize(), contentPadding = padding, horizontalAlignment = Alignment.CenterHorizontally) {
        items(blocks) { block ->
            StackMarkdownBlocks(
                listOf(block),
                Modifier.widthIn(max = READING_WIDTH).fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
            )
        }
    }

/** About 80 characters: longer lines are hard to follow. */
private val READING_WIDTH = 720.dp

@Composable
private fun Picture(target: RepositoryRef, state: FileState, content: FileContent.Picture, actions: FileActions, modifier: Modifier) {
    val request = rememberRepositoryImages(target, state.reference)
    SubcomposeAsyncImage(
        request(state.path),
        contentDescription = state.path.substringAfterLast('/'),
        modifier.padding(screenMargin()),
        contentScale = ContentScale.Inside,
        loading = { StackLoading() },
        error = { NotShown(state.host, FileContent.NotShown(isTooLarge = false, content.webUrl), actions, Modifier) },
    )
}

@Composable
private fun NotShown(host: CodeHostKind, content: FileContent.NotShown, actions: FileActions, modifier: Modifier) = StackEmptyState(
    stringResource(if (content.isTooLarge) Res.string.code_files_too_large_title else Res.string.code_files_binary_title),
    modifier,
    message = stringResource(Res.string.code_files_preview_message, host.displayName).takeIf { content.webUrl != null },
    icon = StackIcons.Description,
    actionText = content.webUrl?.let { stringResource(Res.string.open_on_9e23, host.displayName) },
    onAction = content.webUrl?.let { { actions.onOpenOnHost(it) } },
)

private val previewTarget = RepositoryRef("fake", "github:northwind-labs/trailhead-ios")
private val previewState = FileState(CodeHostKind.GITHUB, codeRef("main", isTag = false), "Trailhead/TileStore.swift")
private val noActions = FileActions({}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun FilePreview() = PreviewTheme {
    val text = "import Foundation\n\n/// Keeps the tiles.\nactor TileStore {\n    let limit = 250 // MB\n}\n"
    val content = FileContent.Text(text, DiffRows.ofText(text).highlighted("a.swift"), null, "https://example.com")
    FileScreen(previewTarget, previewState.copy(content = Part(content, isLoading = false)), noActions, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun FileNotShownPreview() = PreviewTheme {
    val content = FileContent.NotShown(isTooLarge = true, "https://example.com")
    FileScreen(previewTarget, previewState.copy(content = Part(content, isLoading = false)), noActions, rememberStackSnackbarState())
}
