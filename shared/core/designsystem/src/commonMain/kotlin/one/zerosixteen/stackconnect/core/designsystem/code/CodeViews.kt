package one.zerosixteen.stackconnect.core.designsystem.code

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.CodeBlockColors
import one.zerosixteen.stackconnect.core.designsystem.theme.CodeColors
import one.zerosixteen.stackconnect.core.designsystem.theme.DiffColors
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.model.with
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_diff_blank_line
import one.zerosixteen.stackconnect.core.resources.code_diff_hunk
import one.zerosixteen.stackconnect.core.resources.code_diff_line_added
import one.zerosixteen.stackconnect.core.resources.code_diff_line_removed
import one.zerosixteen.stackconnect.core.resources.code_diff_line_unchanged
import one.zerosixteen.stackconnect.core.resources.code_file_kind_added
import one.zerosixteen.stackconnect.core.resources.code_file_kind_deleted
import one.zerosixteen.stackconnect.core.resources.code_file_kind_modified
import one.zerosixteen.stackconnect.core.resources.code_file_kind_renamed
import one.zerosixteen.stackconnect.core.resources.code_lines_accessibility
import org.jetbrains.compose.resources.stringResource

/** Code or a log on a dark surface. It scrolls sideways: lines are never broken or made smaller. */
@Composable
fun StackCodeBlock(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, onCopy: (() -> Unit)? = null) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = CodeBlockColors.background,
        contentColor = CodeBlockColors.text,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            SelectionContainer(Modifier.weight(1f)) {
                Text(
                    text,
                    Modifier.horizontalScroll(rememberScrollState()).padding(Spacing.m),
                    style = MaterialTheme.typography.bodySmall.monospace(),
                    maxLines = maxLines,
                    softWrap = false,
                )
            }
            if (onCopy != null) StackCopyButton(onCopy)
        }
    }
}

/** `+38 −11`. */
@Composable
fun StackLineCounts(additions: Int, deletions: Int, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.code_lines_accessibility, additions, deletions)
    val diff = DiffColors.current
    Row(modifier.clearAndSetSemantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val style = MaterialTheme.typography.labelMedium.tabularNumbers()
        Text("+$additions", style = style, color = diff.added.text)
        Text("−$deletions", style = style, color = diff.removed.text)
    }
}

/** What a commit did to a file, with the letter of git, which is the same in every language. */
enum class FileChange(internal val letter: String) { ADDED("A"), MODIFIED("M"), DELETED("D"), RENAMED("R") }

@Composable
fun StackFileChangeBadge(change: FileChange, modifier: Modifier = Modifier) {
    val diff = DiffColors.current
    val (colors, text) = when (change) {
        FileChange.ADDED -> diff.added to Res.string.code_file_kind_added
        FileChange.MODIFIED -> diff.changed to Res.string.code_file_kind_modified
        FileChange.DELETED -> diff.removed to Res.string.code_file_kind_deleted
        FileChange.RENAMED -> diff.hunk to Res.string.code_file_kind_renamed
    }
    val label = stringResource(text)
    Box(
        modifier
            .size(24.dp.scaledWithText())
            .background(colors.background, MaterialTheme.shapes.extraSmall)
            .clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(change.letter, style = MaterialTheme.typography.labelMedium.monospace(), color = colors.text) }
}

/**
 * The lines of a diff. They scroll both ways, or wrap.
 *
 * A tap on a line works with a finger; a line is lower than 48 dp, so TalkBack and the keyboard get the action by
 * name, and the screen must offer it in a menu too.
 *
 * @param keptIds the unchanged rows that show with [onlyChanges] too: those with an annotation.
 * @param annotation what shows under a line, such as a comment: as wide as the screen, it does not scroll sideways.
 */
@Composable
fun StackDiffLines(
    rows: DiffRows,
    modifier: Modifier = Modifier,
    onlyChanges: Boolean = false,
    keptIds: Set<Int> = emptySet(),
    wrapsLines: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
    selectedId: Int? = null,
    selectLabel: String? = null,
    onSelect: ((DiffRow) -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    annotation: (@Composable (DiffRow) -> Unit)? = null,
) {
    val style = MaterialTheme.typography.bodySmall.monospace()
    val measurer = rememberTextMeasurer()
    val charWidth = with(LocalDensity.current) { (measurer.measure("0".repeat(SAMPLE), style).size.width / SAMPLE.toFloat()).toDp() }
    val gutter = charWidth * rows.numberDigits + Spacing.s
    val shown = remember(rows, onlyChanges, keptIds) {
        when {
            !onlyChanges -> rows.all
            keptIds.isEmpty() -> rows.changes
            else -> rows.all.filter { it.kind != DiffRow.Kind.CONTEXT || it.id in keptIds }
        }
    }
    BoxWithConstraints(modifier) {
        val viewport = maxWidth
        val lineWidth = if (wrapsLines) viewport else maxOf(viewport, gutter * 2 + charWidth * (rows.widestColumns + 2) + Spacing.l)
        val sideways = rememberScrollState()
        val pinned = Modifier.width(viewport).graphicsLayer { translationX = sideways.value.toFloat() }
        LazyColumn(
            if (wrapsLines) Modifier.fillMaxSize() else Modifier.fillMaxHeight().horizontalScroll(sideways).width(lineWidth),
            state = listState,
            contentPadding = contentPadding,
        ) {
            if (header != null) item(key = "header") { Box(pinned) { header() } }
            items(shown.size, key = { shown[it].id }) { index ->
                val row = shown[index]
                Column {
                    DiffLineRow(row, rows.spansOf(row), style, gutter, wrapsLines, row.id == selectedId, selectLabel, onSelect)
                    if (annotation != null) Box(pinned) { annotation(row) }
                }
            }
        }
    }
}

private const val SAMPLE = 20

/**
 * The text of a file with its line numbers, which stay in view while the lines scroll sideways.
 *
 * Only the lines on screen can be selected: offer a copy of the whole text as well.
 */
@Composable
fun StackCodeLines(
    rows: DiffRows,
    modifier: Modifier = Modifier,
    wrapsLines: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    val style = MaterialTheme.typography.bodySmall.monospace()
    val measurer = rememberTextMeasurer()
    val charWidth = with(LocalDensity.current) { (measurer.measure("0".repeat(SAMPLE), style).size.width / SAMPLE.toFloat()).toDp() }
    val gutter = charWidth * rows.numberDigits + Spacing.l
    BoxWithConstraints(modifier) {
        val lineWidth = if (wrapsLines) maxWidth else maxOf(maxWidth, gutter + charWidth * (rows.widestColumns + 1) + Spacing.l)
        val sideways = rememberScrollState()
        SelectionContainer {
            LazyColumn(
                if (wrapsLines) Modifier.fillMaxSize() else Modifier.fillMaxHeight().horizontalScroll(sideways).width(lineWidth),
                state = listState,
                contentPadding = contentPadding,
            ) {
                items(rows.all.size, key = { it }) { index ->
                    val row = rows.all[index]
                    // The lines have one height, so that the gutter has no gaps between them.
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        DisableSelection {
                            Box(
                                Modifier
                                    .zIndex(1f)
                                    .graphicsLayer { translationX = if (wrapsLines) 0f else sideways.value.toFloat() }
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .clearAndSetSemantics {},
                            ) { LineNumber(row.newNumber, gutter, style) }
                        }
                        Text(
                            row.text.colored(rows.spansOf(row)),
                            Modifier.padding(start = Spacing.s).then(if (wrapsLines) Modifier.weight(1f) else Modifier),
                            style = style,
                            softWrap = wrapsLines,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun String.colored(spans: List<CodeSpan>): AnnotatedString {
    if (spans.isEmpty()) return AnnotatedString(this)
    val colors = CodeColors.current
    return remember(this, spans, colors) {
        buildAnnotatedString {
            append(this@colored)
            for (span in spans) {
                val color = when (span.token) {
                    CodeToken.KEYWORD -> colors.keyword
                    CodeToken.STRING -> colors.string
                    CodeToken.NUMBER -> colors.number
                    CodeToken.COMMENT -> colors.comment
                }
                addStyle(SpanStyle(color = color), span.start, span.end)
            }
        }
    }
}

@Composable
private fun DiffLineRow(
    row: DiffRow,
    spans: List<CodeSpan>,
    style: TextStyle,
    gutter: Dp,
    wraps: Boolean,
    isSelected: Boolean,
    selectLabel: String?,
    onSelect: ((DiffRow) -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val diff = DiffColors.current
    val label = spokenLine(row)
    val background = when (row.kind) {
        DiffRow.Kind.ADDED -> diff.added.background
        DiffRow.Kind.REMOVED -> diff.removed.background
        DiffRow.Kind.HUNK -> diff.hunk.background
        DiffRow.Kind.CONTEXT -> scheme.surface
    }
    val select = onSelect?.takeIf { row.kind != DiffRow.Kind.HUNK }
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .then(if (isSelected) Modifier.border(2.dp, scheme.primary) else Modifier)
            .then(if (select == null) Modifier else Modifier.clickable(onClickLabel = selectLabel) { select(row) })
            .padding(horizontal = Spacing.s, vertical = Spacing.xxs)
            .clearAndSetSemantics {
                contentDescription = label
                if (select != null && selectLabel != null) {
                    onClick(selectLabel) {
                        select(row)
                        true
                    }
                }
            },
    ) {
        if (row.kind == DiffRow.Kind.HUNK) {
            Text(row.text, style = style, color = diff.hunk.text, softWrap = wraps)
            return@Row
        }
        LineNumber(row.oldNumber, gutter, style)
        LineNumber(row.newNumber, gutter, style)
        val (sign, signColor) = when (row.kind) {
            DiffRow.Kind.ADDED -> "+" to diff.added.text
            DiffRow.Kind.REMOVED -> "−" to diff.removed.text
            else -> " " to scheme.onSurfaceVariant
        }
        Text("$sign ", style = style, color = signColor)
        Text(
            row.text.colored(spans),
            if (wraps) Modifier.weight(1f) else Modifier,
            style = style,
            color = scheme.onSurface,
            softWrap = wraps,
        )
    }
}

@Composable
private fun LineNumber(number: Int?, width: Dp, style: TextStyle) {
    Text(
        number?.toString().orEmpty(),
        Modifier.width(width).padding(end = Spacing.s),
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        softWrap = false,
    )
}

@Composable
private fun spokenLine(row: DiffRow): String {
    val text = row.text.ifBlank { stringResource(Res.string.code_diff_blank_line) }
    return when (row.kind) {
        DiffRow.Kind.HUNK -> stringResource(Res.string.code_diff_hunk, row.number)
        DiffRow.Kind.ADDED -> stringResource(Res.string.code_diff_line_added, row.number, text)
        DiffRow.Kind.REMOVED -> stringResource(Res.string.code_diff_line_removed, row.number, text)
        DiffRow.Kind.CONTEXT -> stringResource(Res.string.code_diff_line_unchanged, row.number, text)
    }
}

/** The first changed lines in a card. The whole diff is one tap away. */
@Composable
fun StackDiffPreview(rows: DiffRows, modifier: Modifier = Modifier, maxLines: Int = 6) {
    val style = MaterialTheme.typography.bodySmall.monospace()
    val diff = DiffColors.current
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)) {
        rows.all.filter(DiffRow::isChange).take(maxLines).forEach { row ->
            val isAdded = row.kind == DiffRow.Kind.ADDED
            val colors = if (isAdded) diff.added else diff.removed
            val label = spokenLine(row)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .padding(horizontal = Spacing.s, vertical = Spacing.xxs)
                    .clearAndSetSemantics { contentDescription = label },
            ) {
                Text(if (isAdded) "+ " else "− ", style = style, color = colors.text)
                Text(
                    row.text.trim(),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@StackPreview
@Composable
private fun CodePreview() = PreviewTheme {
    val rows = DiffRows.of(
        listOf(
            DiffHunk(
                "@@ -10,3 +10,4 @@ func start()",
                10,
                listOf(
                    DiffLine(DiffLine.Kind.CONTEXT, 10, 10, "let store = Store()"),
                    DiffLine(DiffLine.Kind.REMOVED, 11, null, "store.load()"),
                    DiffLine(DiffLine.Kind.ADDED, null, 11, "await store.load()"),
                    DiffLine(DiffLine.Kind.ADDED, null, 12, "\tstore.refresh(force: true)"),
                ),
            ),
        ),
    )
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackCodeBlock("{\n  \"status\": 200\n}", onCopy = {})
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FileChange.entries.forEach { StackFileChangeBadge(it) }
            StackLineCounts(38, 11)
        }
        StackDiffLines(rows, Modifier.height(140.dp))
        StackDiffPreview(rows)
        StackCodeLines(DiffRows.ofText("// A route.\nval route = Route(3, \"North\")").highlighted("Route.kt"), Modifier.height(60.dp))
    }
}
