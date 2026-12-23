package one.zerosixteen.stackconnect.core.designsystem.markdown

/** Collects the text, styles, links and images of one paragraph, from Markdown and from the HTML inside it. */
internal class InlineWriter(private val resolver: MarkdownResolver) {
    private val segments = mutableListOf<MarkdownSegment>()
    private val text = StringBuilder()
    private val spans = mutableListOf<MarkdownSpan>()
    private val images = mutableListOf<MarkdownImage>()

    /** What is open now: styles and links nest. The first item is the oldest. */
    private val open = mutableListOf<Open>()

    private class Open(val tag: String?, val style: MarkdownSpan.Style?, val link: String?)

    fun styled(style: MarkdownSpan.Style, content: () -> Unit) = within(Open(null, style, null), content)

    fun linked(address: String?, content: () -> Unit) = within(Open(null, null, address), content)

    private fun within(item: Open, content: () -> Unit) {
        open += item
        content()
        open -= item
    }

    /** Text with HTML entities, whose spaces and lines run together. */
    fun text(value: String) = append(decodeEntities(value.replace(blanks, " ")))

    /** Text as it is, such as code. */
    fun raw(value: String) = append(value)

    fun space() = append(" ")

    fun lineBreak() {
        flushImages()
        while (text.endsWith(" ")) text.deleteAt(text.length - 1)
        if (text.isNotEmpty()) text.append('\n')
    }

    private fun append(value: String) {
        val isAtStart = text.isEmpty() || text.endsWith("\n") || text.endsWith(" ")
        val added = if (isAtStart && value.startsWith(" ")) value.trimStart(' ') else value
        // Spaces between two badges keep them in one row.
        if (added.isEmpty() || (images.isNotEmpty() && added.isBlank())) return
        flushImages()
        val start = text.length
        text.append(added)
        val styles = open.mapNotNullTo(mutableSetOf()) { it.style }
        val link = open.lastOrNull { it.link != null }?.link
        if (styles.isNotEmpty() || link != null) spans += MarkdownSpan(start, text.length, styles, link)
    }

    fun image(source: String, alt: String, width: Int? = null, height: Int? = null) {
        val resolved = resolver.image(source) ?: return text(alt)
        flushText()
        images += MarkdownImage(resolved, decodeEntities(alt), open.lastOrNull { it.link != null }?.link, width, height)
    }

    /** `<b>`, `</b>`, `<br>`, `<img …>`, `<a href…>`. Every other tag, and a comment, is nothing. */
    fun tag(tag: String) {
        val name = tagName(tag)
        if (tag.startsWith("</")) {
            open.lastOrNull { it.tag == name }?.let(open::remove)
            return
        }
        when (name) {
            "br" -> lineBreak()
            "img" -> image(attribute(tag, "src").orEmpty(), attribute(tag, "alt").orEmpty(), pixels(tag, "width"), pixels(tag, "height"))
            "a" -> open += Open(name, null, attribute(tag, "href")?.let(resolver::link))
            else -> htmlStyles[name]?.let { open += Open(name, it, null) }
        }
    }

    private fun flushText() {
        val length = text.trimEnd().length
        if (length > 0) {
            val kept = spans.filter { it.start < length }.map { it.copy(end = minOf(it.end, length)) }
            segments += MarkdownSegment.Styled(MarkdownText(text.substring(0, length), kept))
        }
        text.clear()
        spans.clear()
    }

    private fun flushImages() {
        if (images.isEmpty()) return
        segments += MarkdownSegment.Images(images.toList())
        images.clear()
    }

    fun finish(): List<MarkdownSegment> {
        flushImages()
        flushText()
        return segments.toList().also { segments.clear() }
    }
}

/** A part of the document written in HTML. */
internal class HtmlBlock(private val resolver: MarkdownResolver) {
    fun read(html: String): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        val writer = InlineWriter(resolver)
        var level: Int? = null

        fun close() {
            val segments = writer.finish()
            if (segments.isNotEmpty()) blocks += level?.let { MarkdownBlock.Heading(it, segments) } ?: MarkdownBlock.Paragraph(segments)
            level = null
        }
        val clean = html.replace(comments, "").replace(invisible, "")
        var position = 0
        tags.findAll(clean).forEach { match ->
            writer.text(clean.substring(position, match.range.first))
            position = match.range.last + 1
            val name = tagName(match.value)
            when {
                name == "hr" -> {
                    close()
                    blocks += MarkdownBlock.Rule
                }

                name in blockTags -> {
                    close()
                    if (!match.value.startsWith("</")) level = name.removePrefix("h").toIntOrNull()
                }

                else -> {
                    writer.tag(match.value)
                }
            }
        }
        writer.text(clean.substring(position))
        close()
        return blocks
    }

    companion object {
        /** Whether [tag] is one that stands on its own, not in a line of text. */
        fun startsWith(tag: String): Boolean = tagName(tag) in blockTags

        private val comments = Regex("<!--.*?(?:-->|$)", RegexOption.DOT_MATCHES_ALL)
        private val invisible = Regex("<(script|style)\\b.*?</\\1\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val tags = Regex("</?[a-zA-Z][^>]*>")
        private val blockTags = setOf(
            "p",
            "div",
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            "ul",
            "ol",
            "li",
            "table",
            "thead",
            "tbody",
            "tr",
            "td",
            "th",
            "details",
            "summary",
            "picture",
            "center",
            "blockquote",
            "pre",
            "section",
            "header",
            "footer",
        )
    }
}

private val blanks = Regex("\\s+")
private val htmlStyles = mapOf(
    "b" to MarkdownSpan.Style.BOLD,
    "strong" to MarkdownSpan.Style.BOLD,
    "i" to MarkdownSpan.Style.ITALIC,
    "em" to MarkdownSpan.Style.ITALIC,
    "code" to MarkdownSpan.Style.CODE,
    "tt" to MarkdownSpan.Style.CODE,
    "kbd" to MarkdownSpan.Style.CODE,
    "samp" to MarkdownSpan.Style.CODE,
    "del" to MarkdownSpan.Style.STRIKE,
    "s" to MarkdownSpan.Style.STRIKE,
    "strike" to MarkdownSpan.Style.STRIKE,
)

private fun tagName(tag: String): String = tag.trimStart('<', '/').takeWhile { it.isLetterOrDigit() }.lowercase()

private fun attribute(tag: String, name: String): String? =
    Regex("""\s$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
        .find(tag)
        ?.groupValues
        ?.drop(1)
        ?.firstOrNull(String::isNotEmpty)
        ?.let(::decodeEntities)

/** `120` and `120px`, but not `50%`. */
private fun pixels(tag: String, name: String): Int? =
    attribute(tag, name)
        ?.trim()
        ?.removeSuffix("px")
        ?.toIntOrNull()
        ?.takeIf { it in 1..MAX_IMAGE_SIDE }

private const val MAX_IMAGE_SIDE = 4_000
private val entity = Regex("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]+);")
private val named = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to "\u00A0",
    "copy" to "©",
    "reg" to "®",
    "trade" to "™",
    "hellip" to "…",
    "mdash" to "—",
    "ndash" to "–",
    "bull" to "•",
    "middot" to "·",
    "laquo" to "«",
    "raquo" to "»",
    "rarr" to "→",
    "larr" to "←",
    "times" to "×",
    "check" to "✓",
)

/** An unknown entity stays as it is written. */
internal fun decodeEntities(text: String): String = if ('&' !in text) {
    text
} else {
    entity.replace(text) { match ->
        val name = match.groupValues[1]
        val code = when {
            name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> null
        }
        (if (code != null) character(code) else named[name]) ?: match.value
    }
}

private fun character(code: Int): String? = when (code) {
    in 1..0xD7FF, in 0xE000..0xFFFF -> code.toChar().toString()
    in 0x10000..0x10FFFF -> (code - 0x10000).let { "${(0xD800 + (it shr 10)).toChar()}${(0xDC00 + (it and 0x3FF)).toChar()}" }
    else -> null
}
