package one.zerosixteen.stackconnect.feature.code.diff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.designsystem.code.DiffHunk
import one.zerosixteen.stackconnect.core.designsystem.code.DiffLine
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRow
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.code.StackDiffLines
import one.zerosixteen.stackconnect.core.designsystem.code.StackFileChangeBadge
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChip
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_diff_binary
import one.zerosixteen.stackconnect.core.resources.code_diff_content_unchanged
import one.zerosixteen.stackconnect.core.resources.code_diff_next_file
import one.zerosixteen.stackconnect.core.resources.code_diff_no_changes
import one.zerosixteen.stackconnect.core.resources.code_diff_only_changes
import one.zerosixteen.stackconnect.core.resources.code_diff_position
import one.zerosixteen.stackconnect.core.resources.code_diff_previous_file
import one.zerosixteen.stackconnect.core.resources.code_diff_renamed_from
import one.zerosixteen.stackconnect.core.resources.code_diff_too_large
import one.zerosixteen.stackconnect.core.resources.code_diff_wrap_lines
import one.zerosixteen.stackconnect.core.resources.code_review_review_button
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.common.ProblemState
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.stringResource

/** One file of several that changed together. */
@Immutable
data class FileDiffState(
    val host: CodeHostKind,
    val file: CodeFileChange? = null,
    val content: DiffContent = DiffContent.Loading,
    /** Of the file among [total], from zero. */
    val index: Int = 0,
    val total: Int = 0,
    val wrapsLines: Boolean = false,
    val showsOnlyChanges: Boolean = false,
    val webUrl: String? = null,
)

@Immutable
class FileDiffActions(
    /** `null` in a pane beside the files. */
    val onBack: (() -> Unit)?,
    /** One step back or forward; after the last file comes the first. */
    val onStep: (Int) -> Unit,
    val onSetWrapsLines: (Boolean) -> Unit,
    val onSetOnlyChanges: (Boolean) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

/** What the lines of a diff offer in a review. */
@Immutable
class DiffLineActions(
    /** `null` when nothing can be added anymore. */
    val selectLabel: String?,
    val onSelect: ((DiffRow) -> Unit)?,
    val selectedId: Int? = null,
    /** The lines with something under them: they show too when only the changes do. */
    val annotatedIds: Set<Int> = emptySet(),
    /** Comments under a line. */
    val annotation: (@Composable (DiffRow) -> Unit)? = null,
)

/**
 * The diff of one file, with the way to the next. A commit and a pull request use the same screen: what a review adds comes
 * in as [lines], [header] and [menu].
 */
@Composable
internal fun FileDiffScreen(
    state: FileDiffState,
    actions: FileDiffActions,
    snackbar: StackSnackbarState,
    lines: DiffLineActions? = null,
    menu: List<List<StackAction>> = emptyList(),
    /** Comments that wait to be sent, with the way to send them. */
    reviewCount: Int = 0,
    onReview: () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
) = StackScaffold(
    fillsWidth = true,
    topBar = { scroll ->
        val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
        StackTopAppBar(
            state.file
                ?.path
                ?.substringAfterLast('/')
                .orEmpty(),
            subtitle = if (state.total > 1) stringResource(Res.string.code_diff_position, state.index + 1, state.total) else null,
            onBack = actions.onBack,
            actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
            menu = menu,
            scrollBehavior = scroll,
        )
    },
    snackbar = snackbar,
    bottomBar = { if (state.total > 1 || reviewCount > 0) FileSteps(state, actions.onStep, reviewCount, onReview) },
) { padding ->
    val content = state.content
    val fileHeader = @Composable {
        FileHeader(state, actions, header)
    }
    if (content is DiffContent.Lines) {
        val listState = key(state.file?.path) { rememberLazyListState() }
        StackDiffLines(
            content.rows,
            Modifier.fillMaxSize(),
            onlyChanges = state.showsOnlyChanges,
            keptIds = lines?.annotatedIds.orEmpty(),
            wrapsLines = state.wrapsLines,
            contentPadding = padding,
            listState = listState,
            selectedId = lines?.selectedId,
            selectLabel = lines?.selectLabel,
            onSelect = lines?.onSelect,
            header = fileHeader,
            annotation = lines?.annotation,
        )
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
            fileHeader()
            NoLines(state, actions)
        }
    }
}

@Composable
private fun FileSteps(state: FileDiffState, onStep: (Int) -> Unit, reviewCount: Int, onReview: () -> Unit) = StackActionBar {
    val position = stringResource(Res.string.code_diff_position, state.index + 1, state.total)
    StackIconButton(StackIcons.ExpandLess, stringResource(Res.string.code_diff_previous_file), { onStep(-1) })
    Text(position, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelLarge)
    StackIconButton(StackIcons.ExpandMore, stringResource(Res.string.code_diff_next_file), { onStep(1) })
    if (reviewCount > 0) {
        Spacer(Modifier.weight(1f))
        StackButton(stringResource(Res.string.code_review_review_button) + " · $reviewCount", onReview)
    }
}

@Composable
private fun FileHeader(state: FileDiffState, actions: FileDiffActions, extra: (@Composable () -> Unit)?) = Column(
    Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    val file = state.file ?: return@Column
    val rows = (state.content as? DiffContent.Lines)?.rows
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        StackFileChangeBadge(file.kind.change)
        Text(
            file.path.substringBeforeLast('/', "/"),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // A host may leave the counts out: they are known once the file was compared.
        val additions = file.additions ?: rows?.additions
        val deletions = file.deletions ?: rows?.deletions
        if (additions != null && deletions != null) StackLineCounts(additions, deletions)
    }
    file.previousPath?.takeIf { file.kind == CodeFileChangeKind.RENAMED }?.let {
        Text(stringResource(Res.string.code_diff_renamed_from, it), style = MaterialTheme.typography.bodyMedium)
    }
    extra?.invoke()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackFilterChip(
            stringResource(Res.string.code_diff_wrap_lines),
            state.wrapsLines,
            { actions.onSetWrapsLines(!state.wrapsLines) },
            enabled = rows != null,
        )
        StackFilterChip(
            stringResource(Res.string.code_diff_only_changes),
            state.showsOnlyChanges,
            { actions.onSetOnlyChanges(!state.showsOnlyChanges) },
            enabled = rows != null,
        )
    }
}

@Composable
private fun NoLines(state: FileDiffState, actions: FileDiffActions) {
    val message = when (val content = state.content) {
        DiffContent.Loading -> return StackLoading(Modifier.fillMaxWidth().padding(Spacing.xl))
        is DiffContent.Failed -> return ProblemState(content.problem, actions.onRetry, actions.onUpdateToken)
        DiffContent.Binary -> Res.string.code_diff_binary
        DiffContent.TooLarge -> Res.string.code_diff_too_large
        DiffContent.OnlyRenamed -> Res.string.code_diff_content_unchanged
        DiffContent.Unchanged, is DiffContent.Lines -> Res.string.code_diff_no_changes
    }
    val url = state.webUrl?.takeIf { state.content == DiffContent.TooLarge || state.content == DiffContent.Binary }
    StackEmptyState(
        stringResource(message),
        icon = StackIcons.Description,
        actionText = url?.let { stringResource(Res.string.open_on_9e23, state.host.displayName) },
        onAction = url?.let { { actions.onOpenOnHost(it) } },
    )
}

private val previewRows = DiffRows
    .of(
        listOf(
            DiffHunk(
                "@@ -1,4 +1,5 @@ func start()",
                1,
                listOf(
                    DiffLine(DiffLine.Kind.CONTEXT, 1, 1, "// The map and what lies on it."),
                    DiffLine(DiffLine.Kind.ADDED, null, 2, "let maxRegions = 12"),
                    DiffLine(DiffLine.Kind.REMOVED, 2, null, "map.cache.clear()"),
                    DiffLine(DiffLine.Kind.ADDED, null, 3, "map.cache.evict(by: .region, keeping: \"north\")"),
                ),
            ),
        ),
    ).highlighted("Map.swift")
private val previewState =
    FileDiffState(CodeHostKind.GITHUB, previewFiles.first(), DiffContent.Lines(previewRows), 1, 4, webUrl = "https://example.com")
private val noActions = FileDiffActions({}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun FileDiffPreview() = PreviewTheme { FileDiffScreen(previewState, noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun FileTooLargePreview() = PreviewTheme {
    FileDiffScreen(previewState.copy(content = DiffContent.TooLarge), noActions, rememberStackSnackbarState())
}
