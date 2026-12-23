package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.CodeReleaseLink
import one.zerosixteen.stackconnect.core.model.CodeReleaseLinkKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_add_button
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_invalid
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_name
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_type
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_type_image
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_type_other
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_type_package
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_type_runbook
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_url
import one.zerosixteen.stackconnect.core.resources.code_new_release_links_add
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val httpsAddress = Regex("""https://[^\s/?#]+(?:[/?#]\S*)?""", RegexOption.IGNORE_CASE)

/** The link as it will be kept; `null` when the address is not one GitLab takes. */
internal fun releaseLink(name: String, url: String, kind: CodeReleaseLinkKind): CodeReleaseLink? {
    val address = url.trim()
    if (!httpsAddress.matches(address)) return null
    return CodeReleaseLink(name.trim().ifEmpty { address.trimEnd('/').substringAfterLast('/') }, address, kind)
}

internal val CodeReleaseLinkKind.title: StringResource
    get() = when (this) {
        CodeReleaseLinkKind.OTHER -> Res.string.code_new_release_link_type_other
        CodeReleaseLinkKind.PACKAGE -> Res.string.code_new_release_link_type_package
        CodeReleaseLinkKind.IMAGE -> Res.string.code_new_release_link_type_image
        CodeReleaseLinkKind.RUNBOOK -> Res.string.code_new_release_link_type_runbook
    }

@Composable
internal fun ReleaseLinkSheet(onAdd: (CodeReleaseLink) -> Unit, onDismiss: () -> Unit) {
    val name = rememberTextFieldState()
    val url = rememberTextFieldState("https://")
    var kind by rememberSaveable { mutableStateOf(CodeReleaseLinkKind.PACKAGE) }
    var showsProblem by rememberSaveable { mutableStateOf(false) }
    val titles = CodeReleaseLinkKind.entries.associateWith { stringResource(it.title) }

    fun add() {
        val link = releaseLink(name.text.toString(), url.text.toString(), kind)
        if (link == null) showsProblem = true else onAdd(link)
    }
    StackBottomSheet(onDismiss, title = stringResource(Res.string.code_new_release_links_add), opensFully = true) {
        Column(
            Modifier.padding(horizontal = Spacing.xl).padding(bottom = Spacing.xl).imePadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields),
        ) {
            StackTextField(
                name,
                stringResource(Res.string.code_new_release_link_name),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
            val isWrong = showsProblem && releaseLink("", url.text.toString(), kind) == null
            StackTextField(
                url,
                stringResource(Res.string.code_new_release_link_url),
                errorText = stringResource(Res.string.code_new_release_link_invalid).takeIf { isWrong },
                keyboardOptions = KeyboardOptions(
                    KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                onImeAction = ::add,
            )
            StackDropdownField(
                stringResource(Res.string.code_new_release_link_type),
                CodeReleaseLinkKind.entries,
                kind,
                { titles.getValue(it) },
                { kind = it },
            )
            StackButton(stringResource(Res.string.code_new_release_link_add_button), ::add, Modifier.fillMaxWidth())
        }
    }
}
