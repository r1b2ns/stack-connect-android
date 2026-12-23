package one.zerosixteen.stackconnect.feature.push.googleplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.finish_in_play_console
import one.zerosixteen.stackconnect.core.resources.in_play_console_open_monetization_setup
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.no_test_notification_yet_check_the_topic
import one.zerosixteen.stackconnect.core.resources.open_play_console
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.resources.share_steps
import one.zerosixteen.stackconnect.core.resources.test_notification_received
import one.zerosixteen.stackconnect.core.resources.topic
import one.zerosixteen.stackconnect.core.resources.waiting_for_the_test_notification
import one.zerosixteen.stackconnect.feature.push.common.AdminRequest
import one.zerosixteen.stackconnect.feature.push.common.ShareRequestButton
import org.jetbrains.compose.resources.stringResource

class PlaySetupActions(
    val onCopy: (String) -> Unit = {},
    val onOpenConsole: () -> Unit = {},
    val onShare: (AdminRequest) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** What only a person can do: Play Console has no API for it. */
@Composable
internal fun PlaySetupSheet(setup: PlaySetup, actions: PlaySetupActions) =
    StackBottomSheet(actions.onDismiss, title = stringResource(Res.string.finish_in_play_console)) { PlaySetupContent(setup, actions) }

@Composable
internal fun PlaySetupContent(setup: PlaySetup, actions: PlaySetupActions) = Column(
    verticalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    Text(
        setup.accountName,
        Modifier.padding(horizontal = Spacing.l),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        stringResource(Res.string.in_play_console_open_monetization_setup),
        Modifier.padding(horizontal = Spacing.l),
        style = MaterialTheme.typography.bodyLarge,
    )
    StackCopyableRow(stringResource(Res.string.topic), setup.topic, { actions.onCopy(setup.topic) }, isMonospaced = true)
    FlowRow(Modifier.padding(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackButton(stringResource(Res.string.open_play_console), actions.onOpenConsole, icon = StackIcons.OpenInNew)
        ShareRequestButton(setup.request, actions.onShare, stringResource(Res.string.share_steps))
    }
    TestState(setup.test, actions.onRetry)
}

@Composable
private fun TestState(test: PlaySetup.Test, onRetry: () -> Unit) = Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
    when (test) {
        PlaySetup.Test.Waiting -> {
            StackListRow(
                stringResource(Res.string.waiting_for_the_test_notification),
                trailing = { StackProgress(stringResource(Res.string.loading)) },
            )
        }

        PlaySetup.Test.Received -> {
            StackNoticeRow(
                stringResource(Res.string.test_notification_received),
                icon = StackIcons.CheckCircleFilled,
                tone = StatusTone.SUCCESS,
            )
        }

        is PlaySetup.Test.Missing -> {
            StackMessageCard(
                test.text.asString(),
                Modifier.padding(horizontal = Spacing.l),
                tone = StatusTone.WARNING,
                actions = { StackButton(stringResource(Res.string.retry_9420), onRetry, emphasis = ButtonEmphasis.TEXT) },
            )
        }
    }
}

private fun previewSetup(test: PlaySetup.Test) = PlaySetup(
    "a",
    "Northwind Play",
    "projects/northwind-play/topics/stackconnect-play-rtdn",
    AdminRequest(UiText.Plain(""), emptyMap()) { "" },
    test,
)

@StackScreenPreview
@Composable
private fun WaitingSetupPreview() = PreviewTheme { Surface { PlaySetupContent(previewSetup(PlaySetup.Test.Waiting), PlaySetupActions()) } }

@StackScreenPreview
@Composable
private fun MissingTestPreview() = PreviewTheme {
    Surface {
        val missing = PlaySetup.Test.Missing(UiText.of(Res.string.no_test_notification_yet_check_the_topic))
        PlaySetupContent(previewSetup(missing), PlaySetupActions())
    }
}
