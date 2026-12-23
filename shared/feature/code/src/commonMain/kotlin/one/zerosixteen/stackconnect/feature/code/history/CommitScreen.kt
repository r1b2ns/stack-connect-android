package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_check_status
import one.zerosixteen.stackconnect.core.resources.android_show_more
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_commit_branch
import one.zerosixteen.stackconnect.core.resources.code_commit_checks
import one.zerosixteen.stackconnect.core.resources.code_commit_copy_sha
import one.zerosixteen.stackconnect.core.resources.code_commit_files_changed
import one.zerosixteen.stackconnect.core.resources.code_commit_files_truncated
import one.zerosixteen.stackconnect.core.resources.code_commit_no_files
import one.zerosixteen.stackconnect.core.resources.code_commit_parent
import one.zerosixteen.stackconnect.core.resources.copied
import one.zerosixteen.stackconnect.core.resources.files
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.core.resources.share_link
import one.zerosixteen.stackconnect.core.resources.show_less
import one.zerosixteen.stackconnect.core.resources.unknown
import one.zerosixteen.stackconnect.feature.code.browsing.initials
import one.zerosixteen.stackconnect.feature.code.browsing.previewCommits
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.asDateTime
import one.zerosixteen.stackconnect.feature.code.common.day
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.diff.FileChangeItem
import one.zerosixteen.stackconnect.feature.code.diff.previewFiles
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import kotlin.time.Clock

@Immutable
internal class CommitActions(
    /** `null` in a pane beside the list. */
    val onBack: (() -> Unit)?,
    val onOpenFile: (CodeFileChange) -> Unit,
    val onOpenChecks: (CommitChecks) -> Unit,
    val onCopySha: () -> Unit,
    val onShare: (String) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun CommitScreen(state: CommitState, actions: CommitActions, snackbar: StackSnackbarState, selectedPath: String? = null) =
    StackScaffold(
        topBar = { scroll ->
            val url = state.webUrl
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            val shareLabel = stringResource(Res.string.share_link)
            StackTopAppBar(
                state.sha.shortSha,
                onBack = actions.onBack,
                actions = listOfNotNull(url?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                menu = listOfNotNull(url?.let { listOf(StackAction(shareLabel, StackIcons.Share) { actions.onShare(it) }) }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        val hasHeader = state.row != null || state.detail.value != null
        if (!hasHeader) {
            PartContent(state.detail, actions.onRetry, actions.onUpdateToken, padding) { }
            return@StackScaffold
        }
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "header") { CommitHeader(state, actions) }
                state.checks?.let { checks -> item(key = "checks") { Checks(checks) { actions.onOpenChecks(checks) } } }
                files(state, actions, selectedPath)
            }
        }
    }

@Composable
private fun CommitHeader(state: CommitState, actions: CommitActions) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    val detail = state.detail.value
    val commit = detail?.commit?.toRow() ?: state.row ?: return@Column
    Text(commit.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    val body = detail
        ?.message
        ?.substringAfter('\n', "")
        ?.trim()
        .orEmpty()
    if (body.isNotEmpty()) LongText(body)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        StackAvatar(initials(commit.author))
        Column {
            Text(commit.author ?: stringResource(Res.string.unknown), style = MaterialTheme.typography.titleSmall)
            commit.date?.let {
                Text(
                    if (it.day() == LocalDate.now()) it.ago() else it.asDateTime(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val copyLabel = stringResource(Res.string.code_commit_copy_sha)
        var isCopied by remember { mutableStateOf(false) }
        LaunchedEffect(isCopied) {
            delay(COPIED_MS)
            isCopied = false
        }
        StackButton(
            if (isCopied) stringResource(Res.string.copied) else state.sha.shortSha,
            {
                actions.onCopySha()
                isCopied = true
            },
            emphasis = ButtonEmphasis.OUTLINED,
            size = ButtonSize.EXTRA_SMALL,
            icon = if (isCopied) StackIcons.Check else StackIcons.ContentCopy,
            description = copyLabel,
        )
        state.branch?.let {
            val label = stringResource(Res.string.code_commit_branch, it)
            StackTag(it, Modifier.clearAndSetSemantics { contentDescription = label }, StackIcons.GitBranch)
        }
        detail?.parentShas?.forEach { StackTag(stringResource(Res.string.code_commit_parent, it.shortSha), isMonospaced = true) }
    }
}

/** A long message starts short: the files are what one looks for. */
@Composable
private fun LongText(text: String) = Column {
    var isWhole by rememberSaveable(text) { mutableStateOf(false) }
    var isCut by remember(text) { mutableStateOf(false) }
    SelectionContainer {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (isWhole) Int.MAX_VALUE else LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!isWhole) isCut = it.hasVisualOverflow },
        )
    }
    if (isCut) {
        StackButton(
            stringResource(if (isWhole) Res.string.show_less else Res.string.android_show_more),
            { isWhole = !isWhole },
            emphasis = ButtonEmphasis.TEXT,
        )
    }
}

private const val LINES = 8
private const val COPIED_MS = 1_500L

@Composable
private fun Checks(checks: CommitChecks, onOpen: () -> Unit) {
    StackListRow(
        stringResource(Res.string.code_commit_checks),
        subtitle = checks.summary(),
        leading = { StackRunIcon(checks.status.runState, label = null) },
        // Without a run in this app the page of the commit has them.
        trailing = if (checks.runs.isEmpty()) ({ StackIcon(StackIcons.OpenInNew, contentDescription = null) }) else null,
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
}

/** "Tests: Passed · UI tests: Failed". */
@Composable
internal fun CommitChecks.summary(): String {
    val runs = runs.map { stringResource(Res.string.android_check_status, it.checkName, it.pipelineStatus.text.asString()) }
    return runs.joinToString(" · ").ifEmpty { status.text.asString() }
}

private val CodePipelineRun.checkName: String get() = name ?: title ?: "#$id"

private fun LazyListScope.files(state: CommitState, actions: CommitActions, selectedPath: String?) {
    val detail = state.detail.value
    item(key = "files header") {
        val files = detail?.files.orEmpty()
        val title = if (detail == null || files.isEmpty()) {
            stringResource(Res.string.files)
        } else {
            pluralStringResource(Res.plurals.code_commit_files_changed, files.size, files.size)
        }
        StackSectionHeader(title) {
            val additions = files.mapNotNull { it.additions }
            if (additions.isNotEmpty()) StackLineCounts(additions.sum(), files.sumOf { it.deletions ?: 0 })
        }
    }
    state.detail.problem?.let { problem ->
        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    when {
        detail == null -> {
            if (state.detail.isLoading) item(key = "loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.l)) }
        }

        detail.files.isEmpty() -> {
            item(key = "none") {
                StackPlaceholderRow(stringResource(Res.string.code_commit_no_files), Modifier.padding(horizontal = screenMargin()))
            }
        }

        else -> {
            stackGroup(detail.files, key = CodeFileChange::path) { file, position ->
                FileChangeItem(file, { actions.onOpenFile(file) }, position = position, isSelected = selectedPath?.let { it == file.path })
            }
        }
    }
    if (detail?.filesTruncated == true) {
        item(key = "cut") { StackSectionFooter(stringResource(Res.string.code_commit_files_truncated, state.host.displayName)) }
    }
}

private val previewState = CommitState(
    CodeHostKind.GITHUB,
    "8db10b9c2f",
    detail = Part(
        CodeCommitDetail(
            CodeCommit("8db10b9c2f", "Keep the camera where it was after a rotation", "avery-j", Clock.System.now(), "https://example.com"),
            "Keep the camera where it was after a rotation\n\nThe view model holds the position now.",
            parentShas = listOf("1f22e7a001"),
            files = previewFiles,
            filesTruncated = true,
        ),
        isLoading = false,
    ),
    checks = CommitChecks(CodePipelineStatus.FAILED),
)
private val noActions = CommitActions({}, {}, {}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun CommitPreview() = PreviewTheme { CommitScreen(previewState, noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun CommitLoadingPreview() = PreviewTheme {
    CommitScreen(CommitState(CodeHostKind.GITLAB, "8db10b9c2f", previewCommits.first()), noActions, rememberStackSnackbarState())
}
