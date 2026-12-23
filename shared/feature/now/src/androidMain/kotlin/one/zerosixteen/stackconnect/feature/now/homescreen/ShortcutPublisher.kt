package one.zerosixteen.stackconnect.feature.now.homescreen

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_shortcut_app_gone
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.feature.now.R

/**
 * @param offersApps `false` for the demo: its apps must not stay in the launcher of the device
 * @param icon whose icon has the shortcuts, needed only when the app has more than one in the launcher
 */
class HomeScreenOptions(val offersApps: Boolean = true, val icon: ComponentName? = null)

/** Offers the apps of the user in the launcher: on the icon of the app, and in the search of the launchers that have one. */
internal class ShortcutPublisher(private val context: Context, private val icons: WidgetIcons, private val options: HomeScreenOptions) {
    private var published: List<AppShortcut>? = null

    /** Android limits how often an app may do it in the background, so nothing happens without a change. */
    suspend fun publish(data: NowData) {
        val shortcuts = if (options.offersApps) appShortcuts(data) else emptyList()
        if (shortcuts != published) {
            val _ = ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts.mapIndexed { rank, item -> item.info(rank) })
            published = shortcuts
        }
        disableUnknown(if (options.offersApps) knownShortcuts(data) else emptySet())
    }

    fun clear() {
        published = null
        ShortcutManagerCompat.removeAllDynamicShortcuts(context)
    }

    /** One that the user pinned stays on the home screen. Of an app that is gone it says so, and no longer tells its name. */
    private suspend fun disableUnknown(known: Set<String>) {
        val gone = ShortcutManagerCompat
            .getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
            .filter { it.isEnabled && it.id.startsWith(APP_PREFIX) && it.id !in known }
        if (gone.isEmpty()) return
        val message = UiText.of(Res.string.android_shortcut_app_gone).resolve()
        ShortcutManagerCompat.disableShortcuts(context, gone.map { it.id }, message)
    }

    private suspend fun AppShortcut.info(rank: Int): ShortcutInfoCompat {
        val open = Intent(Intent.ACTION_VIEW, link.url.toUri())
            .setPackage(context.packageName)
            .putExtra(EXTRA_LINK_SOURCE, DeepLinkSource.SPOTLIGHT.value)
        return ShortcutInfoCompat
            .Builder(context, id)
            .setShortLabel(name)
            .setLongLabel(name)
            .setRank(rank)
            .setIcon(icons.launcherIcon(app) ?: IconCompat.createWithResource(context, R.drawable.shortcut_app))
            .setIntent(open)
            .apply { options.icon?.let(::setActivity) }
            .build()
    }

    private companion object {
        const val APP_PREFIX = "app/"
    }
}
