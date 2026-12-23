package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_search
import one.zerosixteen.stackconnect.core.resources.asString
import org.jetbrains.compose.resources.stringResource

/** One of many options: too many for a menu. A tap chooses and closes. */
@Composable
internal fun <T> OptionSheet(
    title: String,
    options: List<T>,
    selected: T?,
    text: @Composable (T) -> String,
    onPick: (T) -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = title) {
    val query = rememberTextFieldState()
    if (options.size > SEARCHABLE) {
        FilterField(query, stringResource(Res.string.android_search), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    }
    val typed = query.text.trim().toString()
    val found = StackSearch.filter(options.map { it to text(it) }, typed) { (_, name) -> listOf(name) }
    if (found.isEmpty()) StackNoResults(typed)
    Column(Modifier.selectableGroup()) {
        found.forEach { (option, name) -> StackRadioRow(name, option == selected, { onPick(option) }) }
    }
}

/** A choice of a form that opens an [OptionSheet]. */
@Composable
internal fun <T> OptionRow(
    title: String,
    options: List<T>,
    selected: T?,
    text: @Composable (T) -> String,
    onPick: (T) -> Unit,
    enabled: Boolean,
    position: RowPosition,
    placeholder: String = "",
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    StackListRow(
        title,
        subtitle = selected?.let { text(it) } ?: placeholder,
        trailing = { StackIcon(StackIcons.UnfoldMore, contentDescription = null) },
        onClick = { isOpen = true },
        enabled = enabled,
        position = position,
    )
    if (isOpen) {
        OptionSheet(title, options, selected, text, {
            isOpen = false
            onPick(it)
        }, { isOpen = false })
    }
}

/** What is wrong with a choice, where a field would say it. */
@Composable
internal fun ChoiceError(text: UiText) = Text(
    text.asString(),
    Modifier.padding(top = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.error,
    style = MaterialTheme.typography.bodySmall,
)

private const val SEARCHABLE = 8
