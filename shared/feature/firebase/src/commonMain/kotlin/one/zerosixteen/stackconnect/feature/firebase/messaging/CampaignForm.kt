package one.zerosixteen.stackconnect.feature.firebase.messaging

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_fcm_body_missing
import one.zerosixteen.stackconnect.core.resources.android_fcm_condition_missing
import one.zerosixteen.stackconnect.core.resources.android_fcm_title_missing
import one.zerosixteen.stackconnect.core.resources.android_fcm_topic_missing
import one.zerosixteen.stackconnect.core.resources.select_at_least_one_app

/** One pair of the data that goes with a push. */
@Stable
class DataField {
    val key = TextFieldState()
    val value = TextFieldState()
}

@Immutable
data class CampaignErrors(
    val title: UiText? = null,
    val body: UiText? = null,
    val target: UiText? = null,
) {
    val isEmpty: Boolean get() = title == null && body == null && target == null
}

/** A push while it is written. */
@Stable
class CampaignForm {
    val title = TextFieldState()
    val body = TextFieldState()
    val imageUrl = TextFieldState()
    val topic = TextFieldState()
    val condition = TextFieldState()
    val label = TextFieldState()
    val data = mutableStateListOf<DataField>()
    val appIds = mutableStateSetOf<String>()
    var target: CampaignTarget by mutableStateOf(CampaignTarget.TOPIC)
    var errors: CampaignErrors by mutableStateOf(CampaignErrors())

    val hasChanges: Boolean
        get() = listOf(title, body, imageUrl, topic, condition, label).any { it.text.isNotEmpty() } || data.isNotEmpty() ||
            appIds.isNotEmpty()

    /** Google only shows images of an `https` address. It does not stop anybody. */
    val isImageWarned: Boolean get() = imageUrl.text.isNotBlank() && !imageUrl.trimmed.startsWith("https://")

    val push: PushText
        get() = PushText(
            title.trimmed,
            body.trimmed,
            imageUrl.trimmed.ifEmpty { null },
            label.trimmed.ifEmpty { null },
            // The last value of a repeated key stays.
            data.associate { it.key.trimmed to it.value.text.toString() }.filterKeys { it.isNotEmpty() },
        )

    fun audience(apps: List<FirebaseAppModel>): Audience = when (target) {
        CampaignTarget.CONDITION -> Audience.Condition(condition.trimmed)
        CampaignTarget.USER_SEGMENT -> Audience.Apps(apps.filter { it.appId in appIds })
        CampaignTarget.TOPIC, CampaignTarget.UNKNOWN -> Audience.Topic(topic.trimmed.removePrefix("/topics/"))
    }

    /** Fills [errors] with what is missing. */
    fun isComplete(audience: Audience): Boolean {
        errors = CampaignErrors(
            UiText.of(Res.string.android_fcm_title_missing).takeIf { title.text.isBlank() },
            UiText.of(Res.string.android_fcm_body_missing).takeIf { body.text.isBlank() },
            when (audience) {
                is Audience.Topic -> UiText.of(Res.string.android_fcm_topic_missing).takeIf { audience.topic.isEmpty() }
                is Audience.Condition -> UiText.of(Res.string.android_fcm_condition_missing).takeIf { audience.condition.isEmpty() }
                is Audience.Apps -> UiText.of(Res.string.select_at_least_one_app).takeIf { audience.apps.isEmpty() }
            },
        )
        return errors.isEmpty
    }

    private val TextFieldState.trimmed: String get() = text.trim().toString()

    private val fields get() = listOf(title, body, imageUrl, topic, condition, label)

    companion object {
        /** For when Android ends the app while the user types. */
        val texts = FormTexts<CampaignForm>(
            id = { "" },
            read = { form ->
                (listOf(form.target.raw) + (form.fields + form.data.flatMap { listOf(it.key, it.value) }).map { it.text.toString() })
                    .takeIf { form.hasChanges }
            },
            write = { form, texts ->
                form.target = CampaignTarget.fromRaw(texts.first())
                val typed = texts.drop(1)
                form.fields.zip(typed).forEach { (field, text) -> field.setTextAndPlaceCursorAtEnd(text) }
                typed.drop(form.fields.size).chunked(2).forEach { (key, value) ->
                    form.data += DataField().also {
                        it.key.setTextAndPlaceCursorAtEnd(key)
                        it.value.setTextAndPlaceCursorAtEnd(value)
                    }
                }
            },
        )
    }
}
