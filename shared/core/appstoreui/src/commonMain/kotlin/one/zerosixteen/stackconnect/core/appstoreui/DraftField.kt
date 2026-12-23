package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_clear_on_web
import one.zerosixteen.stackconnect.core.resources.android_too_long

/** A field and the value the service has for it. */
@Stable
class DraftField(saved: String? = null) {
    val state = TextFieldState(saved.orEmpty())
    var saved: String by mutableStateOf(saved.orEmpty())
        private set
    var error: UiText? by mutableStateOf(null)

    val text: String get() = state.text.toString()
    val isChanged: Boolean get() = text != saved

    /** What to send: nothing when it is the same. */
    val change: String? get() = text.takeIf { isChanged }

    /** A newer value from the service. What the user is typing stays. */
    fun load(value: String?) {
        val new = value.orEmpty()
        if (!isChanged && text != new) state.setTextAndPlaceCursorAtEnd(new)
        saved = new
    }

    fun discard() {
        state.setTextAndPlaceCursorAtEnd(saved)
        error = null
    }

    /** `true` when it is short enough for Apple. */
    fun checkLimit(limit: Int): Boolean {
        error = UiText.of(Res.string.android_too_long, limit).takeIf { text.length > limit }
        return error == null
    }

    /** For the copyright and the subtitle: the core cannot empty them, Apple's website can. */
    fun checkNotCleared(): Boolean {
        error = UiText.of(Res.string.android_clear_on_web).takeIf { text.isBlank() && saved.isNotBlank() }
        return error == null
    }
}

/** Keeps what the user changed and did not send, see [KeepsText]. Never for a password. */
@Composable
fun KeepsDrafts(vararg fields: DraftField) = fields.forEachIndexed { index, field ->
    key(index) { KeepsText(field.state) { field.isChanged } }
}
