package one.zerosixteen.stackconnect.core.designsystem.markdown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_nothing_to_preview
import one.zerosixteen.stackconnect.core.resources.code_issues_preview
import one.zerosixteen.stackconnect.core.resources.code_issues_write
import org.jetbrains.compose.resources.stringResource

/**
 * A long text in Markdown, with a look at how it will read.
 *
 * @param tools buttons that write marks for the user, above the field while it shows.
 */
@Composable
fun StackMarkdownEditor(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    resolver: MarkdownResolver = WebMarkdownResolver,
    enabled: Boolean = true,
    tools: (@Composable () -> Unit)? = null,
) {
    var isPreview by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        val write = stringResource(Res.string.code_issues_write)
        val preview = stringResource(Res.string.code_issues_preview)
        StackSegmentedChoice(listOf(false, true), isPreview, { if (it) preview else write }, { isPreview = it })
        if (!isPreview) {
            tools?.invoke()
            StackTextField(state, label, enabled = enabled, minLines = 6, maxLines = 16)
        } else if (state.text.isBlank()) {
            Text(
                stringResource(Res.string.code_issues_nothing_to_preview),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            StackMarkdown(state.text.toString(), resolver = resolver)
        }
    }
}
