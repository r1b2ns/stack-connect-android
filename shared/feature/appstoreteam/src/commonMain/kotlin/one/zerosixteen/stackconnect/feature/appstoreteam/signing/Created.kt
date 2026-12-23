package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_discard_wizard_text
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.discard_changes_cd26
import one.zerosixteen.stackconnect.core.resources.keep_editing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The last step of a flow: what was made, and its file. */
@Composable
internal fun CreatedStep(
    title: StringResource,
    name: String,
    facts: List<SigningFact>,
    isDownloading: Boolean,
    onFile: (saves: Boolean) -> Unit,
    onCopy: (String) -> Unit,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
    item(key = "created") {
        StackMessageCard(
            name,
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l).semantics { liveRegion = LiveRegionMode.Polite },
            stringResource(title),
            StatusTone.SUCCESS,
        )
        FileActions(isDownloading, enabled = true, onFile, isFinal = false)
    }
    signingFacts(facts, onCopy)
}

/** Asks before a flow closes with something in it. */
@Composable
internal fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) = StackConfirmDialog(
    stringResource(Res.string.discard_changes_cd26),
    stringResource(Res.string.android_discard_wizard_text),
    stringResource(Res.string.discard),
    onDiscard,
    onKeep,
    isDestructive = true,
    dismissText = stringResource(Res.string.keep_editing),
)
