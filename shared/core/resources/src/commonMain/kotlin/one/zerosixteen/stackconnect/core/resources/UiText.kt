package one.zerosixteen.stackconnect.core.resources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A text a ViewModel puts in its state: which one, not the finished words, so a change of language updates the
 * screen. Numbers, dates and prices are formatted for the locale before they become arguments.
 */
@Immutable
sealed interface UiText {
    /** Content that is not translated: a name, a version, what a service answered. */
    data class Plain(val value: String) : UiText

    data class Resource(val resource: StringResource, val arguments: List<Any> = emptyList()) : UiText

    data class Plural(val resource: PluralStringResource, val quantity: Int, val arguments: List<Any>) : UiText

    companion object {
        fun of(resource: StringResource, vararg arguments: Any): UiText = Resource(resource, arguments.toList())

        /** The quantity is also the first argument unless others are given. */
        fun of(resource: PluralStringResource, quantity: Int, vararg arguments: Any): UiText =
            Plural(resource, quantity, arguments.toList().ifEmpty { listOf(quantity) })
    }
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Plain -> value
    is UiText.Resource -> stringResource(resource, *arguments.map { it.asArgument() }.toTypedArray())
    is UiText.Plural -> pluralStringResource(resource, quantity, *arguments.map { it.asArgument() }.toTypedArray())
}

@Composable
private fun Any.asArgument(): Any = if (this is UiText) asString() else this

/** Outside a composable: notifications, sharing. */
suspend fun UiText.resolve(): String = when (this) {
    is UiText.Plain -> value
    is UiText.Resource -> getString(resource, *arguments.map { it.resolveArgument() }.toTypedArray())
    is UiText.Plural -> getPluralString(resource, quantity, *arguments.map { it.resolveArgument() }.toTypedArray())
}

private suspend fun Any.resolveArgument(): Any = if (this is UiText) resolve() else this
