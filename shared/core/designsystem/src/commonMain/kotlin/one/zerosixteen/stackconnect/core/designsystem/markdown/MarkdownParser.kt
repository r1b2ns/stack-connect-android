package one.zerosixteen.stackconnect.core.designsystem.markdown

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.LinkMap
import org.intellij.markdown.parser.MarkdownParser as TreeParser

/**
 * Reads GitHub flavoured Markdown. HTML in it is never shown raw: images, links, breaks, headings and simple styles
 * are kept, every other tag is dropped and its text stays.
 *
 * It takes time for a long document: call it off the main thread.
 */
object MarkdownParser {
    fun parse(markdown: String, resolver: MarkdownResolver = WebMarkdownResolver): List<MarkdownBlock> {
        val text = markdown.replace("\r\n", "\n")
        val tree = TreeParser(GFMFlavourDescriptor(), cancellationToken = CancellationToken.NonCancellable)
            .buildMarkdownTreeFromString(text as CharSequence)
        return Reader(text, resolver, LinkMap.buildLinkMap(tree, text)).blocks(tree)
    }
}

private val headings = mapOf(
    MarkdownElementTypes.ATX_1 to 1,
    MarkdownElementTypes.ATX_2 to 2,
    MarkdownElementTypes.ATX_3 to 3,
    MarkdownElementTypes.ATX_4 to 4,
    MarkdownElementTypes.ATX_5 to 5,
    MarkdownElementTypes.ATX_6 to 6,
    MarkdownElementTypes.SETEXT_1 to 1,
    MarkdownElementTypes.SETEXT_2 to 2,
)

/** The [count] tokens around text of one [style]. */
private class Mark(val style: MarkdownSpan.Style, val token: IElementType, val count: Int)

private val marks = mapOf(
    MarkdownElementTypes.EMPH to Mark(MarkdownSpan.Style.ITALIC, MarkdownTokenTypes.EMPH, 1),
    MarkdownElementTypes.STRONG to Mark(MarkdownSpan.Style.BOLD, MarkdownTokenTypes.EMPH, 2),
    GFMElementTypes.STRIKETHROUGH to Mark(MarkdownSpan.Style.STRIKE, GFMTokenTypes.TILDE, 2),
)

private class Reader(private val source: String, private val resolver: MarkdownResolver, private val links: LinkMap) {
    fun blocks(parent: ASTNode): List<MarkdownBlock> = parent.children.flatMap(::block)

    private fun ASTNode.text() = getTextInNode(source).toString()

    private fun ASTNode.child(type: IElementType) = children.firstOrNull { it.type == type }

    private fun block(node: ASTNode): List<MarkdownBlock> {
        val level = headings[node.type]
        return when {
            level != null -> {
                val content = node.children.filter {
                    it.type == MarkdownTokenTypes.ATX_CONTENT ||
                        it.type == MarkdownTokenTypes.SETEXT_CONTENT
                }
                listOf(MarkdownBlock.Heading(level, inline(content)))
            }

            node.type == MarkdownElementTypes.PARAGRAPH -> {
                paragraph(node)
            }

            node.type == MarkdownElementTypes.UNORDERED_LIST || node.type == MarkdownElementTypes.ORDERED_LIST -> {
                listOf(list(node))
            }

            node.type == MarkdownElementTypes.BLOCK_QUOTE -> {
                listOf(MarkdownBlock.Quote(blocks(node)))
            }

            node.type == MarkdownElementTypes.CODE_FENCE -> {
                listOf(fence(node))
            }

            node.type == MarkdownElementTypes.CODE_BLOCK -> {
                listOf(MarkdownBlock.Code(null, node.text().trimIndent().trim('\n')))
            }

            node.type == MarkdownElementTypes.HTML_BLOCK -> {
                HtmlBlock(resolver).read(node.text())
            }

            node.type == MarkdownTokenTypes.HORIZONTAL_RULE -> {
                listOf(MarkdownBlock.Rule)
            }

            node.type == GFMElementTypes.TABLE -> {
                listOf(table(node))
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun paragraph(node: ASTNode): List<MarkdownBlock> {
        // After a comment the library does not see that a block of HTML starts.
        val first = node.children
            .firstOrNull()
            ?.takeIf { it.type == MarkdownTokenTypes.HTML_TAG }
            ?.text()
        return if (first != null && HtmlBlock.startsWith(first)) {
            HtmlBlock(resolver).read(node.text())
        } else {
            inline(node.children).ifNotEmpty(MarkdownBlock::Paragraph)
        }
    }

    private fun list(node: ASTNode): MarkdownBlock {
        val items = node.children.filter { it.type == MarkdownElementTypes.LIST_ITEM }
        val first = items
            .firstOrNull()
            ?.child(MarkdownTokenTypes.LIST_NUMBER)
            ?.text()
            .orEmpty()
        return MarkdownBlock.Bullets(
            isOrdered = node.type == MarkdownElementTypes.ORDERED_LIST,
            start = first.trim().takeWhile(Char::isDigit).toIntOrNull() ?: 1,
            items = items.map { item ->
                val box = item.child(GFMTokenTypes.CHECK_BOX)?.text()
                MarkdownBlock.Bullets.Item(box?.contains('x', ignoreCase = true), blocks(item))
            },
        )
    }

    private fun fence(node: ASTNode): MarkdownBlock {
        val lines = StringBuilder()
        var isInside = false
        node.children.forEach { child ->
            when (child.type) {
                MarkdownTokenTypes.EOL -> if (isInside) lines.append('\n') else isInside = true
                MarkdownTokenTypes.CODE_FENCE_CONTENT -> lines.append(child.text())
            }
        }
        val language = node
            .child(MarkdownTokenTypes.FENCE_LANG)
            ?.text()
            ?.trim()
            ?.substringBefore(' ')
        return MarkdownBlock.Code(language?.ifEmpty { null }, lines.toString().removeSuffix("\n"))
    }

    private fun table(node: ASTNode): MarkdownBlock {
        fun cells(row: ASTNode) = row.children.filter { it.type == GFMTokenTypes.CELL }.map { cell ->
            inline(cell.children).filterIsInstance<MarkdownSegment.Styled>().firstOrNull()?.text ?: MarkdownText("")
        }
        val separator = node.child(GFMTokenTypes.TABLE_SEPARATOR)?.text().orEmpty()
        return MarkdownBlock.Table(
            header = node.child(GFMElementTypes.HEADER)?.let(::cells).orEmpty(),
            rows = node.children.filter { it.type == GFMElementTypes.ROW }.map(::cells),
            alignments = separator.trim().trim('|').split('|').map(String::trim).map {
                when {
                    it.startsWith(':') && it.endsWith(':') -> MarkdownBlock.Table.Alignment.CENTER
                    it.endsWith(':') -> MarkdownBlock.Table.Alignment.END
                    else -> MarkdownBlock.Table.Alignment.START
                }
            },
        )
    }

    private fun inline(nodes: List<ASTNode>): List<MarkdownSegment> {
        val writer = InlineWriter(resolver)
        nodes.forEach { write(it, writer) }
        return writer.finish()
    }

    private fun write(node: ASTNode, out: InlineWriter) {
        val mark = marks[node.type]
        when {
            mark != null -> styled(node, mark, out)
            node.type == MarkdownElementTypes.CODE_SPAN -> code(node, out)
            node.type in linkTypes -> link(node, out)
            node.type == MarkdownElementTypes.IMAGE -> image(node, out)
            node.type == MarkdownElementTypes.AUTOLINK || node.type == GFMTokenTypes.GFM_AUTOLINK -> address(node, out)
            node.children.isEmpty() -> token(node, out)
            else -> node.children.forEach { write(it, out) }
        }
    }

    private fun token(node: ASTNode, out: InlineWriter) = when (node.type) {
        MarkdownTokenTypes.HTML_TAG -> out.tag(node.text())

        MarkdownTokenTypes.HARD_LINE_BREAK -> out.lineBreak()

        MarkdownTokenTypes.EOL -> out.space()

        // The marks of a quote the paragraph is in.
        MarkdownTokenTypes.BLOCK_QUOTE -> Unit

        else -> out.text(unescaped(node.text()))
    }

    private fun styled(node: ASTNode, mark: Mark, out: InlineWriter) {
        val children = node.children
        val inner = children
            .drop(children.take(mark.count).count { it.type == mark.token })
            .let { rest -> rest.dropLast(rest.takeLast(mark.count).count { it.type == mark.token }) }
        out.styled(mark.style) { inner.forEach { write(it, out) } }
    }

    private fun code(node: ASTNode, out: InlineWriter) {
        val code = node.text().trim('`').replace('\n', ' ')
        val isPadded = code.length > 2 && code.startsWith(' ') && code.endsWith(' ')
        out.styled(MarkdownSpan.Style.CODE) { out.raw(if (isPadded) code.substring(1, code.length - 1) else code) }
    }

    private fun address(node: ASTNode, out: InlineWriter) {
        val address = node.text().removePrefix("<").removeSuffix(">")
        out.linked(resolver.link(if (address.startsWith("www.")) "https://$address" else address)) { out.raw(address) }
    }

    private fun destination(node: ASTNode): String? {
        node.child(MarkdownElementTypes.LINK_DESTINATION)?.let { return unescaped(it.text().removeSurrounding("<", ">")) }
        val label = node.child(MarkdownElementTypes.LINK_LABEL) ?: node.child(MarkdownElementTypes.LINK_TEXT) ?: return null
        return links.getLinkInfo(label.text())?.destination?.toString()
    }

    private fun link(node: ASTNode, out: InlineWriter) {
        val address = destination(node)
        val label = node.child(MarkdownElementTypes.LINK_TEXT) ?: node.child(MarkdownElementTypes.LINK_LABEL)
        // Brackets that are not a link after all, such as "[WIP]".
        if (address == null || label == null) return out.text(node.text())
        out.linked(resolver.link(address)) { inBrackets(label).forEach { write(it, out) } }
    }

    private fun inBrackets(label: ASTNode): List<ASTNode> = label.children.let { children ->
        if (children.firstOrNull()?.type == MarkdownTokenTypes.LBRACKET) children.drop(1).dropLast(1) else children
    }

    private fun image(node: ASTNode, out: InlineWriter) {
        val inner = node.children.firstOrNull { it.type in linkTypes } ?: return
        val label = inner.child(MarkdownElementTypes.LINK_TEXT) ?: inner.child(MarkdownElementTypes.LINK_LABEL)
        out.image(destination(inner).orEmpty(), label?.text()?.removeSurrounding("[", "]").orEmpty())
    }

    private companion object {
        val linkTypes = setOf(
            MarkdownElementTypes.INLINE_LINK,
            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK,
        )
    }
}

private fun <T> List<T>.ifNotEmpty(make: (List<T>) -> MarkdownBlock): List<MarkdownBlock> = if (isEmpty()) {
    emptyList()
} else {
    listOf(
        make(this),
    )
}

private val escape = Regex("""\\([!-/:-@\[-`{-~])""")

private fun unescaped(text: String): String = if ('\\' in text) escape.replace(text) { it.groupValues[1] } else text
