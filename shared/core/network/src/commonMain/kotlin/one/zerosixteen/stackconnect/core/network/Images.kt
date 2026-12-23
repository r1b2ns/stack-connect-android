package one.zerosixteen.stackconnect.core.network

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_audit_images
import one.zerosixteen.stackconnect.core.resources.android_audit_images_purpose

/** The pictures of the screens, so that the network audit knows of them too. The rest is as the library has it. */
fun imageLoader(context: PlatformContext, clients: HttpClientFactory): ImageLoader {
    val client = lazy { clients.createForImages() }
    return ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory(client::value)) }.build()
}

/** Follows redirects, which stores and code hosts use for pictures: no request for one carries a token. */
internal fun HttpClientFactory.createForImages(): HttpClient = create {
    followRedirects = true
    defaultRequest {
        // Not kept, nor held in memory: the audit says how large it was.
        val tag = AuditTag(
            UiText.of(Res.string.android_audit_images),
            UiText.of(Res.string.android_audit_images_purpose),
            isStream = true,
        )
        attributes.put(AuditTagKey, tag)
    }
}
