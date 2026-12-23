package one.zerosixteen.stackconnect.core.designsystem.draft

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.UUID

/*
 * What the user typed outlives the process: Android may end it behind another app. The view models die with it, the
 * saved state of the screen does not. Never for a password, a key or a token: that state is on disk, unencrypted.
 */

/** Android gives the saved state of the whole app about a megabyte. */
private const val MAX_LENGTH = 50_000
private val process = UUID.randomUUID().toString()

/** Tells an object from the one that takes its place in another process or after the screen was made anew. */
private fun identityOf(owner: Any): String = "$process.${System.identityHashCode(owner)}"

private fun saved(parts: List<String>): ArrayList<String>? = ArrayList(parts).takeIf { all -> all.sumOf { it.length } <= MAX_LENGTH }

/** Keeps the text of [fields], which belong to a view model. Call it before the content, so nothing suggests a text first. */
@Composable
fun KeepsText(vararg fields: TextFieldState) = fields.forEachIndexed { index, field ->
    key(index) { KeepsText(field) { field.text.isNotEmpty() } }
}

/** @param isKept asked when the state is saved */
@Composable
fun KeepsText(field: TextFieldState, isKept: () -> Boolean) {
    val saver = remember(field) {
        Saver<TextFieldState, ArrayList<String>>(
            save = { if (isKept()) saved(listOf(identityOf(field), field.text.toString())) else null },
            restore = { (owner, text) ->
                // The same field has its text already, or a newer one: it was sent and cleared, for example.
                if (owner != identityOf(field)) field.setTextAndPlaceCursorAtEnd(text)
                field
            },
        )
    }
    val _ = rememberSaveable(field, saver = saver) { field }
}

/**
 * How a form of several texts is kept.
 *
 * @param id what it was about, for example which language
 * @param read `null` while there is nothing to keep
 */
class FormTexts<F : Any>(val id: (F) -> String, val read: (F) -> List<String>?, val write: (F, List<String>) -> Unit)

/**
 * Keeps a form that a view model makes, once it has read what the form is about or once the user opened it.
 *
 * @param owner the view model
 * @param form `null` while there is none
 * @param isReady whether [reopen] can work already
 * @param reopen opens the form again, which was open when the process ended
 */
@Composable
fun <F : Any> KeepsForm(owner: Any, form: F?, texts: FormTexts<F>, isReady: Boolean = false, reopen: (id: String) -> Unit = {}) {
    val kept = rememberSaveable(owner, saver = keptSaver<F>()) { Kept() }
    SideEffect { kept.now = { form?.let { form -> texts.read(form)?.let { listOf(identityOf(owner), texts.id(form)) + it } } } }
    LaunchedEffect(form, isReady) {
        val before = kept.before ?: return@LaunchedEffect
        val id = before[1]
        when {
            before[0] == identityOf(owner) -> {
                kept.before = null
            }

            form != null && texts.id(form) == id -> {
                kept.before = null
                texts.write(form, before.drop(2))
            }

            form == null && isReady -> {
                reopen(id)
            }
        }
    }
}

/**
 * Opens a form again after Android ended the app, when it was a view model that said it is open.
 *
 * @param about `null` while it is closed, else what it is about, for [reopen]
 */
@Composable
fun KeepsOpen(owner: Any, about: String?, reopen: (about: String) -> Unit) = KeepsForm(owner, about, justOpen, isReady = true, reopen)

private val justOpen = FormTexts<String>(id = { it }, read = { emptyList() }, write = { _, _ -> })

private class Kept<F>(var before: List<String>? = null) {
    var now: () -> List<String>? = { null }
}

private fun <F> keptSaver() = Saver<Kept<F>, ArrayList<String>>(
    save = { kept -> (kept.now() ?: kept.before)?.let(::saved) },
    restore = { Kept(it) },
)
