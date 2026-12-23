package one.zerosixteen.stackconnect.feature.push.removal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.component.BlockingStep
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackBlockingTask
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.files.KeepScreenOn
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_webhook_on_couldnt_be_removed_it_no
import one.zerosixteen.stackconnect.core.resources.a_webhook_on_couldnt_be_removed_to
import one.zerosixteen.stackconnect.core.resources.account_of
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.couldnt_remove_the_webhooks
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.in_progress
import one.zerosixteen.stackconnect.core.resources.needs_attention
import one.zerosixteen.stackconnect.core.resources.of_e824
import one.zerosixteen.stackconnect.core.resources.open_on
import one.zerosixteen.stackconnect.core.resources.push_notifications_for_couldnt_be_turned
import one.zerosixteen.stackconnect.core.resources.push_webhooks_removed
import one.zerosixteen.stackconnect.core.resources.reading_your_accounts
import one.zerosixteen.stackconnect.core.resources.removing_webhooks
import one.zerosixteen.stackconnect.core.resources.some_webhooks_are_still_there
import one.zerosixteen.stackconnect.core.resources.some_webhooks_couldnt_be_removed_on
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_locked_until_this
import one.zerosixteen.stackconnect.core.resources.the_ones_below_couldnt_be_removed_try
import one.zerosixteen.stackconnect.core.resources.the_webhooks_stackconnect_added_to_your
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.core.resources.waiting
import one.zerosixteen.stackconnect.core.resources.webhooks_removed
import one.zerosixteen.stackconnect.core.resources.your_accounts_couldnt_be_read_so_nothing
import one.zerosixteen.stackconnect.core.resources.your_repositories_and_apps_no_longer
import one.zerosixteen.stackconnect.core.sync.deletion.leftovers
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RemovalScreen(progress: RemovalProgress?, onRetry: () -> Unit, onClose: () -> Unit, onOpenLink: (String) -> Unit) = when {
    progress == null -> {
        StackLoading()
    }

    progress.isRunning -> {
        KeepScreenOn()
        RunningRemoval(progress)
    }

    else -> {
        StackBackHandler(onBack = onClose)
        RemovalResult(progress, onRetry, onClose, onOpenLink)
    }
}

@Composable
private fun RunningRemoval(progress: RemovalProgress) {
    val total = progress.accounts.size
    StackBlockingTask(
        title = stringResource(Res.string.removing_webhooks),
        subtitle = stringResource(Res.string.the_webhooks_stackconnect_added_to_your),
        progress = if (total == 0) 0f else progress.doneCount / total.toFloat(),
        counterText = if (progress.phase == RemovalProgress.Phase.READING) {
            stringResource(Res.string.reading_your_accounts)
        } else {
            stringResource(Res.string.account_of, (progress.doneCount + 1).coerceAtMost(total), total)
        },
        steps = progress.accounts.map { it.toStep() },
        footer = stringResource(Res.string.stackconnect_is_locked_until_this),
        leading = {
            StackIcon(StackIcons.NotificationsOff, contentDescription = null, tint = StatusTone.WARNING.colors.color, size = Sizes.iconHero)
        },
    )
}

@Composable
private fun RemovalAccount.toStep(): BlockingStep {
    val place = provider.webhookPlace
    val (step, label) = when (state) {
        RemovalAccount.State.WAITING -> StepState.PENDING to Res.string.waiting
        RemovalAccount.State.ACTIVE -> StepState.ACTIVE to Res.string.in_progress
        RemovalAccount.State.DONE -> StepState.DONE to Res.string.done
        RemovalAccount.State.ATTENTION -> StepState.WARNING to Res.string.needs_attention
    }
    val detail = if (state ==
        RemovalAccount.State.ATTENTION
    ) {
        stringResource(Res.string.some_webhooks_couldnt_be_removed_on, place)
    } else {
        place
    }
    return BlockingStep(id, name, step, stringResource(label), detail)
}

/** Where the webhooks of a provider are. A name, the same in every language. */
private val ProviderType.webhookPlace: String get() = if (this == ProviderType.GOOGLE_PLAY) "Google Cloud" else style.name

private class ResultText(val title: StringResource, val message: StringResource, val tone: StatusTone, val icon: DrawableResource)

private val RemovalProgress.result: ResultText
    get() = when {
        phase == RemovalProgress.Phase.FAILED -> ResultText(
            Res.string.couldnt_remove_the_webhooks,
            Res.string.your_accounts_couldnt_be_read_so_nothing,
            StatusTone.ERROR,
            StackIcons.CancelFilled,
        )

        leftovers.isEmpty() -> ResultText(
            Res.string.webhooks_removed,
            Res.string.your_repositories_and_apps_no_longer,
            StatusTone.SUCCESS,
            StackIcons.CheckCircleFilled,
        )

        else -> ResultText(
            Res.string.some_webhooks_are_still_there,
            Res.string.the_ones_below_couldnt_be_removed_try,
            StatusTone.WARNING,
            StackIcons.WarningFilled,
        )
    }

@Composable
private fun RemovalResult(progress: RemovalProgress, onRetry: () -> Unit, onClose: () -> Unit, onOpenLink: (String) -> Unit) {
    val text = progress.result
    val isDone = text.tone == StatusTone.SUCCESS
    StackScaffold(
        topBar = { Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars)) },
        bottomBar = {
            StackFlowActions(
                stringResource(if (isDone) Res.string.done else Res.string.try_again),
                if (isDone) onClose else onRetry,
                secondaryText = stringResource(Res.string.close).takeIf { !isDone },
                onSecondary = onClose.takeIf { !isDone },
            )
        },
    ) { padding ->
        StackFormColumn(padding) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        top = Spacing.xxl,
                    ).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                StackIcon(text.icon, contentDescription = null, size = Sizes.iconHero, tint = text.tone.colors.color)
                Text(stringResource(text.title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    stringResource(text.message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            if (progress.phase != RemovalProgress.Phase.FAILED) {
                val total = progress.removed + progress.leftovers.size
                StackListRow(
                    stringResource(Res.string.push_webhooks_removed),
                    value = if (isDone) progress.removed.formatted() else stringResource(Res.string.of_e824, progress.removed, total),
                    position = RowPosition(0, 1),
                )
            }
            progress.leftovers.forEach { LeftoverCard(it, onOpenLink) }
        }
    }
}

@Composable
private fun LeftoverCard(leftover: RemovalLeftover, onOpenLink: (String) -> Unit) {
    val place = leftover.provider.webhookPlace
    val isRepository = leftover.provider.codeHost != null
    val link = leftover.settingsUrl
    StackMessageCard(
        when {
            !isRepository -> stringResource(Res.string.push_notifications_for_couldnt_be_turned, leftover.name, place)
            leftover.isDisconnected -> stringResource(Res.string.a_webhook_on_couldnt_be_removed_it_no, place, leftover.name)
            else -> stringResource(Res.string.a_webhook_on_couldnt_be_removed_to, place, leftover.name)
        },
        tone = StatusTone.WARNING,
        actions = link?.let { { StackExternalLink(stringResource(Res.string.open_on, leftover.name, place), { onOpenLink(it) }) } },
    )
}

private val previewAccounts = listOf(
    RemovalAccount("a", "Northwind Labs", "apple", RemovalAccount.State.DONE),
    RemovalAccount("b", "Northwind GitHub", "github", RemovalAccount.State.ATTENTION),
    RemovalAccount("c", "Northwind Play", "googlePlay", RemovalAccount.State.ACTIVE),
    RemovalAccount("d", "Blue Harbor", "gitlab"),
)

@StackScreenPreview
@Composable
private fun RunningRemovalPreview() =
    PreviewTheme { RemovalScreen(RemovalProgress(RemovalProgress.Phase.RUNNING, previewAccounts), {}, {}, {}) }

@StackScreenPreview
@Composable
private fun RemovedPreview() = PreviewTheme { RemovalScreen(RemovalProgress(RemovalProgress.Phase.FINISHED, removed = 6), {}, {}, {}) }

@StackScreenPreview
@Composable
private fun LeftoversPreview() = PreviewTheme {
    val left = listOf(
        RemovalLeftover("github", "northwind/trailhead", "https://github.com/northwind/trailhead/settings/hooks", isDisconnected = true),
        RemovalLeftover("apple", "Trailhead"),
    )
    RemovalScreen(RemovalProgress(RemovalProgress.Phase.FINISHED, removed = 4, leftovers = left), {}, {}, {})
}

@StackScreenPreview
@Composable
private fun RemovalFailedPreview() = PreviewTheme { RemovalScreen(RemovalProgress(RemovalProgress.Phase.FAILED), {}, {}, {}) }
