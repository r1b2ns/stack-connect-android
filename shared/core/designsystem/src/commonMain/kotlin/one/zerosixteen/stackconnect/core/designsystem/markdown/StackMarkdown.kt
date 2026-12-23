package one.zerosixteen.stackconnect.core.designsystem.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.with
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.pending
import org.jetbrains.compose.resources.stringResource

/**
 * A document in Markdown. It is as tall as its text: put it in a scrolling screen.
 *
 * @param maxBlocks shows only the start, for a card. Say how to read the rest with a button.
 */
@Composable
fun StackMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    resolver: MarkdownResolver = WebMarkdownResolver,
    maxBlocks: Int? = null,
    onCopyCode: ((String) -> Unit)? = null,
) {
    // Previews and screenshots draw one frame, so there it is read at once.
    val isInspecting = LocalInspectionMode.current
    val blocks by produceState(if (isInspecting) MarkdownParser.parse(markdown, resolver) else null, markdown, resolver) {
        value = withContext(Dispatchers.Default) { MarkdownParser.parse(markdown, resolver) }
    }
    StackMarkdownBlocks(blocks.orEmpty().let { if (maxBlocks == null) it else it.take(maxBlocks) }, modifier, onCopyCode)
}

/** Blocks that were read before, for example by a ViewModel. */
@Composable
fun StackMarkdownBlocks(blocks: List<MarkdownBlock>, modifier: Modifier = Modifier, onCopyCode: ((String) -> Unit)? = null) {
    SelectionContainer(modifier) { Blocks(blocks, onCopyCode) }
}

@Composable
private fun Blocks(blocks: List<MarkdownBlock>, onCopyCode: ((String) -> Unit)?, isTight: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (isTight) Spacing.xs else Spacing.m)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Segments(block.segments, headingStyle(block.level), Modifier.semantics { heading() })

                is MarkdownBlock.Paragraph -> Segments(block.segments, MaterialTheme.typography.bodyMedium)

                is MarkdownBlock.Bullets -> Bullets(block, onCopyCode)

                is MarkdownBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                        Box(Modifier.padding(start = Spacing.m)) { Blocks(block.blocks, onCopyCode) }
                    }
                }

                is MarkdownBlock.Code -> StackCodeBlock(block.text, onCopy = onCopyCode?.let { copy -> { copy(block.text) } })

                is MarkdownBlock.Table -> MarkdownTable(block)

                MarkdownBlock.Rule -> HorizontalDivider()
            }
        }
    }
}

@Composable
private fun headingStyle(level: Int): TextStyle = with(MaterialTheme.typography) {
    when (level) {
        1 -> headlineSmall
        2 -> titleLarge
        3 -> titleMedium
        else -> titleSmall
    }
}

@Composable
private fun Segments(segments: List<MarkdownSegment>, style: TextStyle, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.Styled -> Text(segment.text.annotated(), style = style)

                is MarkdownSegment.Images -> FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) { segment.images.forEach { ImageOrText(it) } }
            }
        }
    }
}

@Composable
private fun MarkdownText.annotated(): AnnotatedString {
    val scheme = MaterialTheme.colorScheme
    return remember(this, scheme) {
        buildAnnotatedString {
            append(text)
            spans.forEach { span ->
                val style = SpanStyle(
                    fontWeight = if (MarkdownSpan.Style.BOLD in span.styles) FontWeight.Bold else null,
                    fontStyle = if (MarkdownSpan.Style.ITALIC in span.styles) FontStyle.Italic else null,
                    fontFamily = if (MarkdownSpan.Style.CODE in span.styles) FontFamily.Monospace else null,
                    background = if (MarkdownSpan.Style.CODE in span.styles) scheme.surfaceContainerHighest else Color.Unspecified,
                    textDecoration = if (MarkdownSpan.Style.STRIKE in span.styles) TextDecoration.LineThrough else null,
                )
                addStyle(style, span.start, span.end)
                span.link?.let { url ->
                    val link = SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline)
                    addLink(LinkAnnotation.Url(url, TextLinkStyles(link)), span.start, span.end)
                }
            }
        }
    }
}

@Composable
private fun Bullets(list: MarkdownBlock.Bullets, onCopyCode: ((String) -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        list.items.forEachIndexed { index, item ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                when (item.isChecked) {
                    null -> Text(
                        if (list.isOrdered) "${list.start + index}." else "•",
                        Modifier.widthIn(min = 20.dp.scaledWithText()),
                        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )

                    else -> StackIcon(
                        if (item.isChecked) StackIcons.CheckBox else StackIcons.CheckBoxOutlineBlank,
                        // Read as part of the task, in the words of the platform.
                        contentDescription = stringResource(if (item.isChecked) Res.string.done else Res.string.pending),
                        size = 20.dp.scaledWithText(),
                        tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(Modifier.weight(1f)) { Blocks(item.blocks, onCopyCode, isTight = true) }
            }
        }
    }
}

@Composable
private fun MarkdownTable(table: MarkdownBlock.Table) {
    val columns = maxOf(table.header.size, table.rows.maxOfOrNull { it.size } ?: 0)
    val cellWidth = 144.dp.scaledWithText()
    OutlinedCard(Modifier.horizontalScroll(rememberScrollState())) {
        (listOf(table.header) + table.rows).forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(Modifier.width(cellWidth * columns))
            Row(Modifier.semantics(mergeDescendants = true) { }) {
                repeat(columns) { column ->
                    Text(
                        row.getOrNull(column)?.annotated() ?: AnnotatedString(""),
                        Modifier.width(cellWidth).padding(horizontal = Spacing.m, vertical = Spacing.s),
                        style = if (index == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        textAlign = when (table.alignments.getOrNull(column)) {
                            MarkdownBlock.Table.Alignment.CENTER -> TextAlign.Center
                            MarkdownBlock.Table.Alignment.END -> TextAlign.End
                            else -> TextAlign.Start
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageOrText(image: MarkdownImage) {
    val links = LocalUriHandler.current
    val open =
        image.link?.let { url -> Modifier.clickable(role = Role.Button) { links.openUri(url) }.minimumInteractiveComponentSize() }
            ?: Modifier
    if (image.isVector) return ImageLabel(image, open)
    val model = when (val source = image.source) {
        is MarkdownImageSource.Remote -> source.url

        // The code feature adds the loader that reads it with the account.
        is MarkdownImageSource.Repository -> source
    }
    SubcomposeAsyncImage(
        model = model,
        contentDescription = image.alt.ifEmpty { null },
        modifier = open
            .then(if (image.width == null) Modifier else Modifier.widthIn(max = image.width.dp))
            .then(if (image.height == null) Modifier else Modifier.heightIn(max = image.height.dp))
            .clip(MaterialTheme.shapes.extraSmall),
        contentScale = ContentScale.Fit,
        error = { ImageLabel(image) },
    )
}

/** What the image says, when it cannot be shown. */
@Composable
private fun ImageLabel(image: MarkdownImage, modifier: Modifier = Modifier) {
    if (image.alt.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        StackIcon(StackIcons.Image, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(image.alt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@StackPreview
@Composable
private fun MarkdownPreview() = PreviewTheme {
    StackMarkdown(
        """
        # Release 3.0
        New **board**, *faster* sync and `StackKit` 2. See the [notes](https://example.com).

        1. Install
        2. Run

        - [x] Tests
        - [ ] Docs

        > Works offline.

        ```kotlin
        val stack = StackConnect()
        ```

        | Store | Status |
        |:--|--:|
        | App Store | Live |
        """.trimIndent(),
        Modifier.padding(Spacing.l),
    )
}
