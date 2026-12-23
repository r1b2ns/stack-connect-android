package one.zerosixteen.stackconnect.core.designsystem.search

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExpandedDockedSearchBar
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.LocalRowContainer
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.clear_search
import org.jetbrains.compose.resources.stringResource

/**
 * The search of a list. A tap opens it: over the whole window when it is narrow, below the field when it is wide.
 * Back closes it first. Ctrl+F gives it the focus.
 *
 * @param hint what can be searched, for example "Search apps".
 * @param trailing one or two actions of the list, such as a filter.
 * @param results the rows found. Show [one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults] when
 * there are none. Closing after a row opens something is up to the caller, with the function it gets.
 */
@Composable
fun StackSearchBar(
    query: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    results: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberSearchBarState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val isOpen = state.currentValue == SearchBarValue.Expanded
    val close: () -> Unit = { scope.launch { state.animateToCollapsed() } }
    val field = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = query,
            searchBarState = state,
            onSearch = { keyboard?.hide() },
            placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                if (isOpen) {
                    StackIconButton(StackIcons.ArrowBack, stringResource(Res.string.back), close)
                } else {
                    StackIcon(StackIcons.Search, contentDescription = null)
                }
            },
            trailingIcon = {
                if (query.text.isNotEmpty()) {
                    StackIconButton(StackIcons.Close, stringResource(Res.string.clear_search), onClick = { query.clearText() })
                } else {
                    trailing?.invoke()
                }
            },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
        )
    }
    StackFindShortcut { scope.launch { state.animateToExpanded() } }
    SearchBar(state, field, modifier.padding(horizontal = screenMargin()).widthIn(max = MAX_WIDTH).fillMaxWidth())
    val found = @Composable { column: ColumnScope ->
        // The results lie on the open bar, not on the screen below it.
        CompositionLocalProvider(LocalRowContainer provides Color.Transparent) { column.results(close) }
    }
    if (currentWidthClass() == WidthClass.COMPACT) {
        ExpandedFullScreenSearchBar(state, field) { found(this) }
    } else {
        ExpandedDockedSearchBar(state, field) { found(this) }
    }
}

private val MAX_WIDTH = 720.dp

/** What Ctrl+F does on the screen in front. The shell calls the last one registered. */
@Stable
class FindShortcuts {
    private val actions = mutableStateListOf<() -> Unit>()

    /** `false` when the screen has no search. */
    fun find(): Boolean = actions.lastOrNull()?.let {
        it()
        true
    } ?: false

    internal fun add(action: () -> Unit) = actions.add(action)

    internal fun remove(action: () -> Unit) = actions.remove(action)
}

val LocalFindShortcuts = staticCompositionLocalOf<FindShortcuts?> { null }

@Composable
fun StackFindShortcut(onFind: () -> Unit) {
    val shortcuts = LocalFindShortcuts.current ?: return
    val current by rememberUpdatedState(onFind)
    DisposableEffect(shortcuts) {
        val action = { current() }
        shortcuts.add(action)
        onDispose { shortcuts.remove(action) }
    }
}
