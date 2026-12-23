package one.zerosixteen.stackconnect.feature.appstoreteam.common

import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_email_invalid
import one.zerosixteen.stackconnect.core.resources.android_field_required

/** `true` when there is something in it. */
internal fun DraftField.checkFilled(): Boolean {
    error = UiText.of(Res.string.android_field_required).takeIf { text.isBlank() }
    return error == null
}

/** Only what cannot be an address: the service knows the rest. */
internal fun DraftField.checkEmail(): Boolean {
    if (checkFilled() && !isEmail(text.trim())) error = UiText.of(Res.string.android_email_invalid)
    return error == null
}

internal fun isEmail(text: String): Boolean = emailShape.matches(text)

private val emailShape = Regex("[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;.]+")

/** For a form that stays open: Apple's own words about what is wrong with it, or ours. */
internal val Problem.explanation: UiText get() = detail?.let(UiText::Plain) ?: text
