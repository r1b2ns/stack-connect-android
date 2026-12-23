package one.zerosixteen.stackconnect.feature.gallery

import android.app.Application
import android.content.ComponentName
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.test.core.app.ApplicationProvider
import one.zerosixteen.stackconnect.core.designsystem.component.StackKeyFileField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the keyboard is told about each kind of field. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PrivateFieldsTest {
    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    private fun editorOf(field: @Composable () -> Unit): EditorInfo {
        val info = EditorInfo()
        runComposeUiTest {
            var view: View? = null
            setContent {
                view = LocalView.current
                StackTheme { field() }
            }
            onNode(hasSetTextAction()).performClick()
            waitForIdle()
            runOnUiThread { assertNotNull(assertNotNull(view).withEditor()).onCreateInputConnection(info) }
        }
        return info
    }

    private fun View.withEditor(): View? = takeIf { it.onCheckIsTextEditor() }
        ?: (this as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { group.getChildAt(it).withEditor() } }

    private fun assertPrivate(info: EditorInfo) {
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, info.inputType and InputType.TYPE_MASK_VARIATION)
        assertEquals(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        assertEquals(0, info.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
    }

    @Test
    fun theKeyboardLearnsNothingFromASecret() = assertPrivate(editorOf { StackSecretField(rememberTextFieldState(), "Token") })

    @Test
    fun theKeyboardLearnsNothingFromAKeyFile() =
        assertPrivate(editorOf { StackKeyFileField(rememberTextFieldState(), "Key", "Import", {}, {}) })

    @Test
    fun anOrdinaryFieldStaysAsItIs() {
        val info = editorOf { StackTextField(rememberTextFieldState(), "Name") }
        assertEquals(0, info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
    }

    @Test
    fun aKeyFileIsNotOfferedToPasswordManagers() = runComposeUiTest {
        setContent { StackTheme { StackKeyFileField(rememberTextFieldState(), "Key", "Import", {}, {}) } }
        onNode(hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDataType, ContentDataType.None))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.IsSensitiveData, true))
    }
}
