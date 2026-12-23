package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.clear_search
import org.jetbrains.compose.resources.stringResource

/** Filters the rows below it, inside a dialog or a sheet, where a search bar has no window to open over. */
@Composable
internal fun FilterField(query: TextFieldState, hint: String, modifier: Modifier = Modifier) = StackTextField(
    query,
    hint,
    modifier,
    leading = { StackIcon(StackIcons.Search, contentDescription = null) },
    trailing = if (query.text.isEmpty()) {
        null
    } else {
        { StackIconButton(StackIcons.Close, stringResource(Res.string.clear_search), { query.clearText() }) }
    },
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
)
