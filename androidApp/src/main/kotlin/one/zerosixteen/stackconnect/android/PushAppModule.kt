package one.zerosixteen.stackconnect.android

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.push.notify.AppIcons
import one.zerosixteen.stackconnect.core.push.notify.ProcessStart
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** What the notifications need from the app. */
val pushAppModule: Module = module {
    single { ProcessStart { get<AppStartup>().start() } }
    single<AppIcons> { CachedAppIcons(androidContext(), get(), get()) }
}

/** The icons that a screen has loaded before. */
private class CachedAppIcons(
    private val context: Context,
    private val appStore: AppStoreAppRepository,
    private val play: PlayAppRepository,
) : AppIcons {
    override suspend fun bitmap(accountId: String, appId: String): Bitmap? {
        val url = appStore.observeApp(accountId, appId).first()?.iconUrl
            ?: play
                .observeApps(accountId)
                .first()
                .find { it.packageName == appId }
                ?.iconUrl
            ?: return null
        val request = ImageRequest
            .Builder(context)
            .data(url)
            .networkCachePolicy(CachePolicy.DISABLED)
            // The system draws it in another process.
            .allowHardware(false)
            .build()
        return SingletonImageLoader
            .get(context)
            .execute(request)
            .image
            ?.toBitmap()
    }
}
