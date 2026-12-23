package one.zerosixteen.stackconnect.core.designsystem.draft

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class DraftsTest {
    private class Form(val language: String) {
        val text = TextFieldState("stored")
    }

    private class Model(form: Form? = null) {
        var form: Form? by mutableStateOf(form)
        var isReady by mutableStateOf(false)
    }

    private val texts = FormTexts<Form>(
        id = { it.language },
        read = { listOf(it.text.text.toString()) },
        write = { form, (text) -> form.text.setTextAndPlaceCursorAtEnd(text) },
    )

    /** What is left of [content] once the process is gone, after [use]. */
    private fun savedAfter(
        before: Map<String, List<Any?>>? = null,
        content: @Composable () -> Unit,
        use: () -> Unit = {},
    ): Map<String, List<Any?>> {
        val registry = SaveableStateRegistry(before) { true }
        var saved = emptyMap<String, List<Any?>>()
        runComposeUiTest {
            setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { content() } }
            waitForIdle()
            runOnIdle(use)
            waitForIdle()
            saved = runOnIdle { registry.performSave() }
        }
        return saved
    }

    @Test
    fun aTextIsThereForTheNextFieldInItsPlace() {
        var field = TextFieldState()
        // The same lambda: its place in the code is part of the key of what it keeps.
        val content = @Composable { KeepsText(field, TextFieldState()) }
        val saved = savedAfter(content = content) { field.setTextAndPlaceCursorAtEnd("Steps") }
        field = TextFieldState("suggested")
        savedAfter(saved, content)
        assertEquals("Steps", field.text.toString())
    }

    @Test
    fun aFormThatWasOpenOpensAgainAndAClosedOneDoesNot() {
        var model = Model()
        val content = @Composable { KeepsOpen(model, model.form?.language) { model.form = Form(it) } }
        val open = savedAfter(content = content) { model.form = Form("fr") }
        model = Model()
        val closed = savedAfter(open, content) {
            assertEquals("fr", model.form?.language)
            model.form = null
        }
        model = Model()
        savedAfter(closed, content)
        assertNull(model.form)
    }

    @Test
    fun aFieldThatWasClearedMeanwhileStaysEmpty() {
        val field = TextFieldState("sent")
        val content = @Composable { KeepsText(field) }
        val saved = savedAfter(content = content)
        field.clearText()
        savedAfter(saved, content)
        assertEquals("", field.text.toString())
    }

    @Test
    fun emptyAndHugeTextsAreNotKept() {
        val huge = TextFieldState("a".repeat(60_000))
        assertEquals(emptyMap(), savedAfter(content = { KeepsText(TextFieldState(), huge) }))
    }

    @Test
    fun aFormGetsItsTextsOnceItIsThere() {
        var model = Model(Form("pt-BR"))
        val content = @Composable { KeepsForm(model, model.form, texts) }
        val saved = savedAfter(content = content) { model.form?.text?.setTextAndPlaceCursorAtEnd("Novo") }
        model = Model()
        savedAfter(saved, content) { model.form = Form("pt-BR") }
        assertEquals(
            "Novo",
            model.form
                ?.text
                ?.text
                ?.toString(),
        )
        model = Model()
        savedAfter(saved, content) { model.form = Form("de") }
        assertEquals(
            "stored",
            model.form
                ?.text
                ?.text
                ?.toString(),
        )
    }

    @Test
    fun aFormThatWasOpenOpensAgain() {
        var model = Model(Form("de"))
        val content = @Composable { KeepsForm(model, model.form, texts, model.isReady) { model.form = Form(it) } }
        val saved = savedAfter(content = content) { model.form?.text?.setTextAndPlaceCursorAtEnd("Neu") }
        model = Model()
        // The process may end again before anything was read.
        val again = savedAfter(saved, content)
        assertNull(model.form)
        savedAfter(again, content) { model.isReady = true }
        assertEquals(
            "Neu",
            model.form
                ?.text
                ?.text
                ?.toString(),
        )
    }

    @Test
    fun aFormThatWasClosedMeanwhileStaysClosed() {
        val model = Model(Form("de")).apply { isReady = true }
        val content = @Composable { KeepsForm(model, model.form, texts, model.isReady) { model.form = Form(it) } }
        val saved = savedAfter(content = content)
        model.form = null
        savedAfter(saved, content)
        assertNull(model.form)
    }
}
