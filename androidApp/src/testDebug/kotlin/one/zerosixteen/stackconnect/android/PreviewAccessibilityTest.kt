package one.zerosixteen.stackconnect.android

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.platform.LocalInspectionMode
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityHierarchyCheckResult
import com.google.android.apps.common.testing.accessibility.framework.Parameters
import com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import com.google.android.apps.common.testing.accessibility.framework.utils.contrast.BitmapImage
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.lang.reflect.Method
import java.time.Duration
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.test.assertEquals

/**
 * Runs the checks of the Accessibility Scanner over every preview of the app: names, sizes of targets, overlaps. The
 * previews show each screen in each of its states, so a new screen is checked as soon as it has one.
 *
 * To look at the screens as well, set `A11Y_OUT` to a folder: every image goes there, with a `report.txt` that has the
 * warnings too. `A11Y_ONLY` is a pattern for the names, `A11Y_LOOKS` a list of `qualifiers,font scale,name;`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class PreviewAccessibilityTest(private val name: String, private val look: Look) {
    data class Look(val qualifiers: String, val fontScale: Float, val name: String) {
        override fun toString() = name
    }

    @Before
    fun setUp() {
        RuntimeEnvironment.setQualifiers(look.qualifiers)
        RuntimeEnvironment.setFontScale(look.fontScale)
        Locale.setDefault(Locale.US)
        // Compose only gives its semantics to a test on what it takes for an emulator.
        ShadowBuild.setFingerprint("emulator")
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(50))
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    @Test
    fun hasNoErrors() {
        // Windows of earlier tests that never went away.
        val others = WindowInspector.getGlobalWindowViews().toSet()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent { CompositionLocalProvider(LocalInspectionMode provides true) { Preview(previews.getValue(name)) } }
        settle()
        val windows = (WindowInspector.getGlobalWindowViews() - others).filter { it.isAttachedToWindow }
        val found = windows.flatMapIndexed { index, view ->
            val image = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            check(view, image).also { save(index, image, it) }
        }
        controller.get().setContent { }
        settle()
        controller.pause().stop().destroy()
        val errors = found.filter { it.type == AccessibilityCheckResultType.ERROR && it.element?.isCutByScrolling() != true }
        assertEquals("", errors.joinToString("\n") { it.text() })
    }

    /** Not until nothing is left to do: a progress indicator asks for the next frame for ever. */
    private fun settle() = shadowOf(Looper.getMainLooper()).let { looper -> repeat(MAX_TASKS) { if (!looper.isIdle) looper.runOneTask() } }

    private fun check(view: View, image: Bitmap): List<AccessibilityHierarchyCheckResult> {
        val hierarchy = AccessibilityHierarchyAndroid.newBuilder(view).build()
        val parameters = Parameters().apply { putScreenCapture(BitmapImage(image)) }
        return AccessibilityCheckPreset
            .getAccessibilityHierarchyChecksForPreset(AccessibilityCheckPreset.LATEST)
            .flatMap { it.runCheckOnHierarchy(hierarchy, null, parameters) }
            .filter { it.type == AccessibilityCheckResultType.ERROR || it.type == AccessibilityCheckResultType.WARNING }
    }

    /** What is partly outside of the window or of a list is small, and its text may not be there yet. */
    private fun ViewHierarchyElement.isCutByScrolling(): Boolean {
        var around: ViewHierarchyElement? = parentView
        while (around != null) {
            val isAtItsEdge = around.boundsInScreen.bottom == boundsInScreen.bottom || around.boundsInScreen.top == boundsInScreen.top
            if (isAtItsEdge && (around.isScrollable == true || around.parentView == null)) return true
            around = around.parentView
        }
        return false
    }

    private fun save(index: Int, image: Bitmap, found: List<AccessibilityHierarchyCheckResult>) {
        val folder = System.getenv("A11Y_OUT")?.let(::File) ?: return
        val file = File(folder, "${look.name}/${name.replace('/', '.')}${if (index == 0) "" else "+$index"}.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        File(folder, "report.txt").appendText(found.joinToString("") { "${look.name}\t$name\t${it.text()}\n" })
    }

    private fun AccessibilityHierarchyCheckResult.text(): String {
        val words = "[${element?.text ?: ""}|${element?.contentDescription ?: ""}]"
        return "$type\t${sourceCheckClass.simpleName}\t${element?.className}\t${element?.boundsInScreen}\t$words\t${getMessage(Locale.US)}"
            .replace('\n', ' ')
    }

    companion object {
        private const val MAX_TASKS = 400
        private const val PNG_QUALITY = 90
        private const val PACKAGE = "one/zerosixteen/stackconnect/"

        /** At the largest text most is below the edge of the window, so one more look is worth its time. */
        private const val LOOKS = "w411dp-h914dp-notnight-xhdpi,1,light;w411dp-h914dp-night-xhdpi,2,dark large text"

        /** It asks the Rust core about JSON, which these tests do not load. */
        private val withoutCore = listOf("ParameterScreenKt/JsonParameterPreview")

        private val previews: Map<String, Method> by lazy {
            previewClasses()
                .flatMap { type ->
                    type.declaredMethods
                        .filter {
                            it.isAnnotationPresent(
                                StackPreview::class.java,
                            ) || it.isAnnotationPresent(StackScreenPreview::class.java)
                        }.map { "${type.name.substringAfter("stackconnect.")}/${it.name}" to it.apply { isAccessible = true } }
                }.filter { (name) -> withoutCore.none(name::endsWith) }
                .toMap()
        }

        private fun previewClasses(): List<Class<*>> = System
            .getProperty("java.class.path")
            .orEmpty()
            .split(File.pathSeparator)
            .map(::File)
            .filter { it.exists() }
            .flatMap { if (it.isDirectory) filesOf(it) else entriesOf(it) }
            .filter { it.startsWith(PACKAGE) && it.endsWith("Kt.class") }
            .distinct()
            .map { Class.forName(it.removeSuffix(".class").replace('/', '.'), false, PreviewAccessibilityTest::class.java.classLoader) }

        private fun filesOf(folder: File): List<String> = folder.walk().map { it.relativeTo(folder).path }.toList()

        private fun entriesOf(archive: File): List<String> =
            ZipFile(archive).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .map { it.name }
                    .toList()
            }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun samples(): List<Array<Any>> {
            val looks = (System.getenv("A11Y_LOOKS") ?: LOOKS).split(";").map { it.split(",") }.map { Look(it[0], it[1].toFloat(), it[2]) }
            val only = System.getenv("A11Y_ONLY").orEmpty().toRegex()
            return previews.keys
                .sorted()
                .filter(only::containsMatchIn)
                .flatMap { name -> looks.map { arrayOf(name, it) } }
        }
    }
}

@Composable
private fun Preview(method: Method) {
    method.invoke(null, currentComposer, 0)
}
