package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.ImageLoader
import coil3.compose.LocalPlatformContext
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import okio.Buffer
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.markdown.LocalRepositoryImages
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import org.koin.compose.koinInject
import java.io.IOException

/** An image of a repository at a branch or tag. */
data class RepositoryImage(val target: RepositoryRef, val reference: CodeRef, val path: String)

/**
 * Loads the images of a repository through its host, with the account: the images of a private repository show too, and the
 * token goes nowhere else.
 */
class RepositoryImageFetchers(private val hosts: CodeHosts) : Fetcher.Factory<RepositoryImage> {
    override fun create(data: RepositoryImage, options: Options, imageLoader: ImageLoader) = Fetcher {
        val read = hosts.ask(data.target) { contents.fileBytes(it, data.path, data.reference) }
        val bytes = read.getOrNull() ?: throw IOException("The image could not be read")
        if (bytes.size > MAX_BYTES) throw IOException("The image is too large")
        SourceFetchResult(ImageSource(Buffer().write(bytes), options.fileSystem), mimeType = null, DataSource.NETWORK)
    }

    private companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
    }
}

/** Gives the Markdown inside the images of the repository. */
@Composable
internal fun ProvideRepositoryImages(target: RepositoryRef, reference: CodeRef, content: @Composable () -> Unit) {
    if (LocalInspectionMode.current) return content()
    val request = rememberRepositoryImages(target, reference)
    CompositionLocalProvider(LocalRepositoryImages provides request, content = content)
}

@Composable
internal fun rememberRepositoryImages(target: RepositoryRef, reference: CodeRef): (String) -> ImageRequest {
    val fetchers = koinInject<RepositoryImageFetchers>()
    val context = LocalPlatformContext.current
    return remember(target, reference, fetchers, context) {
        { path ->
            ImageRequest
                .Builder(context)
                .data(RepositoryImage(target, reference, path))
                .fetcherFactory<RepositoryImage>(fetchers)
                .memoryCacheKey("${target.accountId} ${target.id} ${reference.kind} ${reference.name} $path")
                .build()
        }
    }
}
