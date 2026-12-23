package one.zerosixteen.stackconnect.android

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Xml
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The launcher starts these with nothing in between: a wrong name in the file is a shortcut that does nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ShortcutsTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun eachOneOpensThisApp() {
        val intents = intents()
        assertEquals(listOf<DeepLink?>(DeepLink.Reviews, DeepLink.NewProject), intents.map { DeepLink.parse(it.dataString.orEmpty()) })
        intents.forEach {
            assertEquals(context.packageName, it.component?.packageName)
            assertNotNull(context.packageManager.resolveActivity(it, 0))
            assertEquals("shortcut", it.getStringExtra(EXTRA_LINK_SOURCE))
        }
    }

    @Test
    fun theReleaseHasTheSame() {
        fun shortcuts(build: String) = File("src/$build/res/xml/shortcuts.xml").readText().substringAfter("<shortcuts")
        assertEquals(shortcuts("main"), shortcuts("debug").replace("stackconnect.debug", "stackconnect"))
    }

    private fun intents(): List<Intent> = buildList {
        val parser = context.resources.getXml(R.xml.shortcuts)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "intent") {
                add(Intent.parseIntent(context.resources, parser, Xml.asAttributeSet(parser)))
            }
        }
    }
}
