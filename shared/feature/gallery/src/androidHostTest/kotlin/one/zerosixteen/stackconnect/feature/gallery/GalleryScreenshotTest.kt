package one.zerosixteen.stackconnect.feature.gallery

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws every sample of the gallery in light, in dark, with the largest text and on a wide window. A plain test run
 * only proves that nothing breaks while drawing. The images are compared by `verifyRoborazziAndroidHostTest`, once
 * somebody has looked at the components on a device and recorded them.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class GalleryScreenshotTest(private val name: String, private val look: Look) {
    enum class Look(val qualifiers: String, val fontScale: Float = 1f) {
        LIGHT("w411dp-h914dp-notnight-xhdpi"),
        DARK("w411dp-h914dp-night-xhdpi"),
        LARGE_TEXT("w411dp-h914dp-notnight-xhdpi", fontScale = 2f),
        WIDE("w1280dp-h800dp-notnight-mdpi"),
    }

    @Before
    fun setUp() {
        RuntimeEnvironment.setQualifiers(look.qualifiers)
        RuntimeEnvironment.setFontScale(look.fontScale)
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    @Test
    fun draws() = runComposeUiTest {
        // Progress indicators never rest: the time stops at the same frame in every run.
        mainClock.autoAdvance = false
        setContent { StackTheme { ComponentGallery(name) } }
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onRoot().captureRoboImage("$IMAGES/${name.replace(' ', '-').lowercase()}-${look.name.lowercase()}.png")
    }

    companion object {
        private const val SETTLED_MILLIS = 2_000L
        private const val IMAGES = "src/androidHostTest/screenshots"

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun samples(): List<Array<Any>> = gallerySamples.flatMap { sample -> Look.entries.map { arrayOf(sample.name, it) } }
    }
}
