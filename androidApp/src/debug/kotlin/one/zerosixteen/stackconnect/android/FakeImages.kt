package one.zerosixteen.stackconnect.android

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import okio.Buffer
import one.zerosixteen.stackconnect.core.fakedata.FakeMedia

/** Draws the pictures of the demo instead of looking for them on the network. Call it before the first screen. */
fun showFakeImages() = SingletonImageLoader.setSafe { context ->
    ImageLoader.Builder(context).components { add(FakeFetcher) }.build()
}

private val FakeFetcher = Fetcher.Factory<Uri> { uri, options, _ ->
    FakeMedia.png(uri.toString())?.let { png ->
        Fetcher { SourceFetchResult(ImageSource(Buffer().write(png), options.fileSystem), "image/png", DataSource.MEMORY) }
    }
}
