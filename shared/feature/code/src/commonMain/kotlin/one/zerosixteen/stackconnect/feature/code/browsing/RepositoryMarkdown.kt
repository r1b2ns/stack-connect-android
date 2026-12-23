package one.zerosixteen.stackconnect.feature.code.browsing

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownAddress
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownBlock
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownImageSource
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownParser
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownResolver
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import java.net.URLEncoder

/** A Markdown file of a repository, read. */
@Immutable
data class RepositoryDocument(val path: String, val blocks: List<MarkdownBlock>, val webUrl: String? = null)

/**
 * The links and images of a file at [path]. A relative link opens the page of the host; a relative image is read with the
 * account, so it also shows for a private repository.
 */
internal class RepositoryMarkdownResolver(
    private val repository: CodeRepository,
    path: String,
    private val reference: String,
) : MarkdownResolver {
    private val directory = path.substringBeforeLast('/', "")

    override fun link(destination: String): String? {
        MarkdownAddress.web(destination)?.let { return it }
        // Another scheme never opens, and an anchor has nowhere to go.
        if (destination.startsWith('#') || schemes.containsMatchIn(destination)) return null
        val path = MarkdownAddress.repositoryPath(destination, directory) ?: return null
        return fileUrl(repository, path, reference)
    }

    override fun image(source: String): MarkdownImageSource? {
        val web = MarkdownAddress.web(source)
        if (web !=
            null
        ) {
            return own(web)?.let { MarkdownImageSource.Repository(it) } ?: MarkdownImageSource.Remote(MarkdownAddress.rasterized(web))
        }
        if (schemes.containsMatchIn(source)) return null
        return MarkdownAddress.repositoryPath(source, directory)?.let { MarkdownImageSource.Repository(it) }
    }

    /** The path of an image that names this repository by its page: `…/blob/main/logo.png` answers a page, not the image. */
    private fun own(url: String): String? {
        val page = repository.webUrl?.trimEnd('/') ?: return null
        val rest = url.takeIf { it.startsWith("$page/") }?.removePrefix("$page/")?.removePrefix("-/") ?: return null
        val file =
            listOf("blob/", "raw/").firstNotNullOfOrNull { kind -> rest.takeIf { it.startsWith(kind) }?.removePrefix(kind) } ?: return null
        return file.takeIf { it.startsWith("$reference/") }?.removePrefix("$reference/")?.let { MarkdownAddress.repositoryPath(it, "") }
    }

    private companion object {
        val schemes = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
    }
}

/** The page of a file on its host. */
internal fun fileUrl(repository: CodeRepository, path: String, reference: String): String? {
    val page = repository.webUrl?.trimEnd('/') ?: return null
    val file = path.split('/').joinToString("/", transform = ::encoded)
    return when (repository.host) {
        CodeHostKind.GITHUB -> "$page/blob/${reference.split('/').joinToString("/", transform = ::encoded)}/$file"
        CodeHostKind.GITLAB -> "$page/-/blob/${reference.split('/').joinToString("/", transform = ::encoded)}/$file"
        CodeHostKind.AZURE_DEV_OPS -> "$page?path=/$file&version=GB${encoded(reference)}"
        CodeHostKind.UNKNOWN -> null
    }
}

private fun encoded(part: String): String = URLEncoder.encode(part, "UTF-8").replace("+", "%20")

/** Reads the text of a file off the main thread. */
internal suspend fun documentOf(
    repository: CodeRepository,
    path: String,
    text: String,
    reference: String,
    webUrl: String?,
): RepositoryDocument =
    withContext(Dispatchers.Default) {
        RepositoryDocument(path, MarkdownParser.parse(text, RepositoryMarkdownResolver(repository, path, reference)), webUrl)
    }
