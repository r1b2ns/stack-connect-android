package one.zerosixteen.stackconnect.core.designsystem.markdown

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import one.zerosixteen.stackconnect.core.model.full

/** A block of a document, read by [MarkdownParser] and ready to draw. */
@Immutable
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val segments: List<MarkdownSegment>) : MarkdownBlock

    data class Paragraph(val segments: List<MarkdownSegment>) : MarkdownBlock

    data class Bullets(val isOrdered: Boolean, val start: Int, val items: List<Item>) : MarkdownBlock {
        /** @param isChecked `null`: not a task. */
        data class Item(val isChecked: Boolean?, val blocks: List<MarkdownBlock>)
    }

    data class Quote(val blocks: List<MarkdownBlock>) : MarkdownBlock

    data class Code(val language: String?, val text: String) : MarkdownBlock

    data class Table(val header: List<MarkdownText>, val rows: List<List<MarkdownText>>, val alignments: List<Alignment>) : MarkdownBlock {
        enum class Alignment { START, CENTER, END }
    }

    data object Rule : MarkdownBlock
}

/** Styled text, or images next to each other such as badges. */
@Immutable
sealed interface MarkdownSegment {
    data class Styled(val text: MarkdownText) : MarkdownSegment

    data class Images(val images: List<MarkdownImage>) : MarkdownSegment
}

@Immutable
data class MarkdownText(val text: String, val spans: List<MarkdownSpan> = emptyList())

data class MarkdownSpan(val start: Int, val end: Int, val styles: Set<Style>, val link: String? = null) {
    enum class Style { BOLD, ITALIC, STRIKE, CODE }
}

/**
 * What Coil loads for the image at a path of the repository on screen. Without it such an image shows its text: only the
 * screens of a repository know the account that reads it.
 */
val LocalRepositoryImages = staticCompositionLocalOf<((path: String) -> Any)?> { null }

sealed interface MarkdownImageSource {
    data class Remote(val url: String) : MarkdownImageSource

    /** A file of the repository of the document, read with the account so that private repositories work. */
    data class Repository(val path: String) : MarkdownImageSource
}

/** @param alt read by TalkBack, and shown when the image cannot be. */
@Immutable
data class MarkdownImage(
    val source: MarkdownImageSource,
    val alt: String,
    val link: String? = null,
    val width: Int? = null,
    val height: Int? = null,
) {
    /** Drawn as its text: vector images from the web are not decoded. */
    val isVector: Boolean
        get() = when (source) {
            is MarkdownImageSource.Remote -> source.url.substringBefore('?').substringBefore('#')
            is MarkdownImageSource.Repository -> source.path
        }.endsWith(".svg", ignoreCase = true)
}

/** Says where the links and images of a document go. */
interface MarkdownResolver {
    /** `null` keeps the text without a link. */
    fun link(destination: String): String?

    /** `null` shows the text of the image. */
    fun image(source: String): MarkdownImageSource?
}

/** Only full web addresses, for text outside a repository. */
object WebMarkdownResolver : MarkdownResolver {
    override fun link(destination: String): String? = MarkdownAddress.web(destination)

    override fun image(source: String): MarkdownImageSource? =
        MarkdownAddress.web(source)?.let { MarkdownImageSource.Remote(MarkdownAddress.rasterized(it)) }
}

object MarkdownAddress {
    /** [address] when it is a full http(s) address without user data. `//host/x` counts as https. */
    fun web(address: String): String? {
        val trimmed = address.trim()
        val full = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        val scheme = full.substringBefore("://", missingDelimiterValue = "").lowercase()
        val authority = full
            .substringAfter(
                "://",
                missingDelimiterValue = "",
            ).substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val isClean = full.none { it.isWhitespace() || it < ' ' }
        return full.takeIf { (scheme == "http" || scheme == "https") && authority.isNotEmpty() && '@' !in authority && isClean }
    }

    /** Badges of shields.io are vectors; the same ones exist as PNG. */
    fun rasterized(url: String): String {
        val prefix = "https://img.shields.io/"
        if (!url.startsWith(prefix, ignoreCase = true)) return url
        val path = url.drop(prefix.length)
        val end = path.indexOfAny(charArrayOf('?', '#')).let { if (it < 0) path.length else it }
        val name = path.take(end)
        val png = if (name.endsWith(".svg", ignoreCase = true)) name.dropLast(4) + ".png" else name
        return "https://raster.shields.io/$png${path.drop(end)}"
    }

    /** [relative] seen from [directory], as a path from the root of the repository. It never leaves the repository. */
    fun repositoryPath(relative: String, directory: String): String? {
        val path = percentDecoded(relative.trim().substringBefore('?').substringBefore('#'))
        if (path.isEmpty()) return null
        val parts = if (path.startsWith("/")) mutableListOf() else directory.split('/').filterTo(mutableListOf()) { it.isNotEmpty() }
        path.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts += part
            }
        }
        return parts.joinToString("/").ifEmpty { null }
    }

    private fun percentDecoded(text: String): String {
        if ('%' !in text) return text
        val bytes = mutableListOf<Byte>()
        var index = 0
        while (index < text.length) {
            val code = if (text[index] ==
                '%'
            ) {
                text.substring(index + 1, minOf(index + 3, text.length)).takeIf { it.length == 2 }?.toIntOrNull(16)
            } else {
                null
            }
            if (code != null) {
                bytes += code.toByte()
                index += 3
            } else {
                text[index].toString().encodeToByteArray().forEach { bytes += it }
                index++
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
