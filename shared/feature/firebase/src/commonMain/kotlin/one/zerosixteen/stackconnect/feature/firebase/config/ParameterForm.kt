package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.github.r1b2ns.stackcore.formatJson
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_warning_json
import one.zerosixteen.stackconnect.core.resources.android_rc_warning_number
import java.math.BigDecimal

/**
 * One value while it is edited. Untouched it stays exactly as it was read, with what the app does not know about it.
 *
 * @param condition `null` for the default value.
 */
@Stable
class ValueField(val condition: String?, private val original: RemoteConfigValueInfo?) {
    private val originalText = (original?.content as? RemoteConfigValueContent.Text)?.value.orEmpty()
    private val wasAppDefault = original?.content is RemoteConfigValueContent.InAppDefault

    /** Set when only the Firebase console edits the value. */
    val managedTitle: UiText? = original?.content?.managedTitle
    val text = TextFieldState(originalText)
    var usesAppDefault: Boolean by mutableStateOf(wasAppDefault)

    private val isChanged: Boolean
        get() = usesAppDefault != wasAppDefault || (!usesAppDefault && text.text.toString() != originalText)

    /** `null` when there was no value and nobody gave one. */
    val value: RemoteConfigValueInfo?
        get() = when {
            managedTitle != null || !isChanged -> original
            usesAppDefault -> RemoteConfigValueInfo(RemoteConfigValueContent.InAppDefault, original?.extraJson)
            else -> RemoteConfigValueInfo(RemoteConfigValueContent.Text(text.text.toString()), original?.extraJson)
        }

    /** What Google would probably refuse. It does not stop anybody: Google decides. */
    fun warning(type: RemoteConfigValueType?): UiText? {
        val typed = text.text.toString()
        return when {
            usesAppDefault || typed.isBlank() -> null
            type == RemoteConfigValueType.Number && !isNumber(typed) -> UiText.of(Res.string.android_rc_warning_number)
            type == RemoteConfigValueType.Json && !isJson(typed) -> UiText.of(Res.string.android_rc_warning_json)
            else -> null
        }
    }

    private fun isNumber(text: String): Boolean = try {
        val _ = BigDecimal(text.trim())
        true
    } catch (_: NumberFormatException) {
        false
    }

    // The core reads it as Firebase does: kotlinx takes a word without quotes for JSON.
    private fun isJson(text: String): Boolean = formatJson(text) != null
}

/** A parameter while it is edited, `null` for a new one. */
@Stable
class ParameterForm(private val original: RemoteConfigParameterInfo?) {
    val name = TextFieldState(original?.name.orEmpty())
    val description = TextFieldState(original?.description.orEmpty())
    var type: RemoteConfigValueType? by mutableStateOf(original?.valueType)
    val default = ValueField(null, original?.defaultValue)
    val values = mutableStateListOf<ValueField>().apply {
        original?.conditionalValues?.forEach { (condition, value) -> add(ValueField(condition, value)) }
    }
    var nameError: UiText? by mutableStateOf(null)

    val isNew: Boolean get() = original == null
    val trimmedName: String get() = name.text.trim().toString()

    /** The types to pick from, with the current one when the app does not know it. */
    val types: List<RemoteConfigValueType> =
        listOf(RemoteConfigValueType.Text, RemoteConfigValueType.Number, RemoteConfigValueType.Boolean, RemoteConfigValueType.Json) +
            listOfNotNull(original?.valueType as? RemoteConfigValueType.Unknown)

    fun build(): RemoteConfigParameterInfo {
        val typed = description.text.toString()
        val values = values.associate { field -> field.condition.orEmpty() to (field.value ?: emptyText) }
        return RemoteConfigParameterInfo(
            name = trimmedName,
            group = original?.group,
            defaultValue = default.value ?: emptyText.takeIf { isNew },
            conditionalValues = values,
            description = if (typed == original?.description.orEmpty()) original?.description else typed.ifBlank { null },
            valueType = type ?: RemoteConfigValueType.Text.takeIf { isNew },
            extraJson = original?.extraJson,
        )
    }

    val hasChanges: Boolean get() = build() != (original ?: NEW)

    private fun read(): List<String> = listOf(name.text.toString(), description.text.toString(), types.indexOf(type).toString()) +
        (listOf(default) + values).flatMap { listOf(it.condition.orEmpty(), it.usesAppDefault.toString(), it.text.text.toString()) }

    private fun write(texts: List<String>) {
        name.setTextAndPlaceCursorAtEnd(texts[0])
        description.setTextAndPlaceCursorAtEnd(texts[1])
        type = types.getOrNull(texts[2].toInt())
        val kept = texts.drop(3).chunked(3)
        values.removeAll { field -> kept.drop(1).none { it.first() == field.condition } }
        kept.forEachIndexed { index, (condition, usesAppDefault, text) ->
            val field = when {
                index == 0 -> default
                else -> values.find { it.condition == condition } ?: ValueField(condition, null).also(values::add)
            }
            field.usesAppDefault = usesAppDefault.toBoolean()
            field.text.setTextAndPlaceCursorAtEnd(text)
        }
    }

    companion object {
        /** For when Android ends the app while the user types. */
        val texts = FormTexts<ParameterForm>(
            id = { it.original?.name.orEmpty() },
            read = { form -> form.read().takeIf { form.hasChanges } },
            write = ParameterForm::write,
        )

        private val emptyText = RemoteConfigValueInfo(RemoteConfigValueContent.Text(""))
        private val NEW = ParameterForm(null).build()
    }
}
