package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.resources.UiText

/** A state in words and in what it means. The words always show: the tone alone says nothing to many people. */
data class StatusLabel(val text: UiText, val tone: StatusTone)

internal infix fun UiText.with(tone: StatusTone) = StatusLabel(this, tone)

/** A state this version does not know is shown as the service wrote it. */
internal fun unknownStatus(raw: String?) = StatusLabel(UiText.Plain(raw?.ifBlank { null } ?: MISSING), StatusTone.NEUTRAL)

internal const val MISSING = "–"

/** `SOME_NEW_TYPE` → "Some new type". */
internal fun readableRaw(raw: String): String =
    raw
        .split('_')
        .filter(String::isNotEmpty)
        .joinToString(" ")
        .lowercase()
        .replaceFirstChar(Char::uppercase)
