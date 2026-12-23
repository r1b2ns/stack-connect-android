package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.resources.asString
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A line of a form about a person. The keyboard and the autofill know what it is for. */
@Composable
internal fun PersonField(
    field: DraftField,
    label: StringResource,
    isSaving: Boolean,
    type: KeyboardType = KeyboardType.Text,
    content: ContentType? = null,
    imeAction: ImeAction = ImeAction.Next,
    supportingText: String? = null,
) = StackTextField(
    field.state,
    stringResource(label),
    Modifier.fillMaxWidth().semantics { if (content != null) contentType = content },
    supportingText = supportingText,
    errorText = field.error?.asString(),
    enabled = !isSaving,
    keyboardOptions = KeyboardOptions(
        capitalization = if (type == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = type,
        imeAction = imeAction,
    ),
)
