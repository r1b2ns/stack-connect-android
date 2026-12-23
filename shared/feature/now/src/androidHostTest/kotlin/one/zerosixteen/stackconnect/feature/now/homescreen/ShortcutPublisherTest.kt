package one.zerosixteen.stackconnect.feature.now.homescreen

import android.app.Application
import android.content.Context
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE
import one.zerosixteen.stackconnect.core.now.NowData
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ShortcutPublisherTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = Instant.parse("2026-01-15T12:00:00Z")
    private val account = AccountModel("a", "Northwind Labs", ProviderType.APPLE, createdAt = now)
    private val data = NowData(
        now,
        accounts = mapOf("a" to account),
        apps = listOf(
            "Trailhead",
            "Pulse Timer",
        ).map { AppModel(id = it.take(1), name = it, bundleId = "com.example.$it", accountId = "a") },
    )
    private val offered: List<ShortcutInfoCompat>
        get() = ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }

    private fun publisher(options: HomeScreenOptions = HomeScreenOptions()) = ShortcutPublisher(context, WidgetIcons(context), options)

    @Test
    fun theLauncherGetsTheAppsAndTheirLinks() = runBlocking {
        publisher().publish(data)
        assertEquals(listOf("Pulse Timer", "Trailhead"), offered.map { it.shortLabel.toString() })
        val open = offered.first().intent
        assertEquals("stackconnect://app/a/P", open.dataString)
        assertEquals("spotlight", open.getStringExtra(EXTRA_LINK_SOURCE))
        assertEquals(context.packageName, open.`package`)
    }

    @Test
    fun anAppThatIsGoneAndAResetTakeThemAway() = runBlocking {
        val publisher = publisher()
        publisher.publish(data)
        publisher.publish(data.copy(apps = data.apps.take(1)))
        assertEquals(listOf("Trailhead"), offered.map { it.shortLabel.toString() })
        publisher.clear()
        assertTrue(offered.isEmpty())
    }

    @Test
    fun theDemoLeavesNothingInTheLauncher() = runBlocking {
        publisher().publish(data)
        publisher(HomeScreenOptions(offersApps = false)).publish(data)
        // What a normal launch published goes too: the demo hides the apps of the user.
        assertTrue(offered.isEmpty())
    }
}
