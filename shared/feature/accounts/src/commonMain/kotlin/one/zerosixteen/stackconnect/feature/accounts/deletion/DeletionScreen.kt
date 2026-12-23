package one.zerosixteen.stackconnect.feature.accounts.deletion

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.deleted
import one.zerosixteen.stackconnect.core.resources.deleting
import one.zerosixteen.stackconnect.core.resources.deleting_all_accounts_of
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.resetting_stackconnect
import one.zerosixteen.stackconnect.core.resources.settings_home_and_onboarding
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_locked_until_this
import one.zerosixteen.stackconnect.core.resources.start_over
import one.zerosixteen.stackconnect.core.resources.step_of_b877
import one.zerosixteen.stackconnect.core.resources.text_ce12
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.core.resources.waiting
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionPlan
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionResult
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionStep
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionStepState
import one.zerosixteen.stackconnect.core.sync.deletion.AccountProgress
import one.zerosixteen.stackconnect.core.sync.deletion.Deletion
import one.zerosixteen.stackconnect.core.sync.deletion.WebhookLeftover
import one.zerosixteen.stackconnect.core.sync.deletion.leftovers
import one.zerosixteen.stackconnect.feature.accounts.ui.summary
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat
import kotlin.time.Instant

internal class DeletionActions(
    /** Leaves the result. */
    val onClose: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/** Covers the app while something is deleted, and says what came out of it. */
@Composable
internal fun DeletionScreen(deletion: Deletion, actions: DeletionActions) {
    val outcome = deletion.outcome
    StackCover(onBack = { if (outcome != null) actions.onClose() }) {
        AnimatedContent(outcome) { shown -> if (shown == null) Running(deletion) else Result(deletion, shown, actions) }
    }
}

@Composable
private fun Running(deletion: Deletion) {
    val current = when (deletion) {
        is Deletion.One -> deletion.account
        is Deletion.All -> deletion.current?.let(deletion.accounts::getOrNull)
    }
    val steps = when (deletion) {
        is Deletion.One -> DeletionTexts.steps(deletion.account, showsWaitingDetails = true)
        is Deletion.All -> current?.let { DeletionTexts.steps(it, showsWaitingDetails = false) } ?: DeletionTexts.resetSteps(deletion)
    }
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(screenMargin()),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        LazyColumn(
            Modifier.weight(1f).widthIn(max = Sizes.maxContentWidth).align(Alignment.CenterHorizontally),
            state = followRunning(deletion),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item(key = "header") { RunningHeader(deletion, current) }
            item(key = "progress") { Progress(deletion.progress, steps) }
            if (deletion is Deletion.All && deletion.accounts.isNotEmpty()) {
                item(key = "accounts") { Accounts(deletion) }
            }
            item(key = "steps") {
                StackCard {
                    steps.forEach { step ->
                        StackProgressStepRow(
                            step.title.asString(),
                            step.state,
                            DeletionTexts.label(step.state).asString(),
                            detail = step.detail?.asString(),
                        )
                    }
                }
            }
        }
        Text(
            stringResource(Res.string.stackconnect_is_locked_until_this),
            Modifier.widthIn(max = Sizes.maxContentWidth).align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** With many accounts the steps of the current one would stay out of sight. */
@Composable
private fun followRunning(deletion: Deletion): LazyListState {
    val list = rememberLazyListState()
    val isWiping = deletion is Deletion.All && deletion.current == null && deletion.wipe != null
    LaunchedEffect(isWiping) { if (isWiping) list.animateScrollToItem(0) }
    return list
}

@Composable
private fun RunningHeader(deletion: Deletion, current: AccountProgress?) {
    val eyebrow = (deletion as? Deletion.All)?.let { all ->
        val index = all.current ?: return@let null
        stringResource(Res.string.deleting_all_accounts_of, index + 1, all.accounts.size)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (current == null) {
            StackIconTile(StackIcons.History, TileColors.gray, size = Sizes.iconHero)
            StackStepHeader(
                stringResource(Res.string.resetting_stackconnect),
                message = stringResource(Res.string.settings_home_and_onboarding),
            )
        } else {
            val provider = current.account.providerType
            StackProviderTile(provider, size = Sizes.iconHero)
            StackStepHeader(stringResource(Res.string.deleting, current.account.name), eyebrow = eyebrow, message = provider.style.name)
        }
    }
}

@Composable
private fun Progress(progress: Float, steps: List<DeletionStepRow>) {
    val step = steps.count { it.state != StepState.PENDING }.coerceAtLeast(1)
    val percent = rememberPercentFormat()(progress)
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        StackProgressBar(progress)
        Text(
            stringResource(Res.string.text_ce12, stringResource(Res.string.step_of_b877, step, steps.size), percent),
            Modifier.padding(top = Spacing.s),
            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
        )
    }
}

@Composable
private fun rememberPercentFormat(): (Float) -> String = remember { { NumberFormat.getPercentInstance().format(it) } }

@Composable
private fun Accounts(deletion: Deletion.All) {
    StackCard {
        deletion.accounts.forEachIndexed { index, progress ->
            val state = when {
                progress.isFinished -> StepState.DONE
                index == deletion.current -> StepState.ACTIVE
                else -> StepState.PENDING
            }
            val text = when (state) {
                StepState.DONE -> stringResource(Res.string.deleted)
                StepState.ACTIVE -> stringResource(Res.string.step_of_b877, progress.currentStep.coerceAtLeast(1), progress.plan.steps.size)
                else -> stringResource(Res.string.waiting)
            }
            StackProgressStepRow(progress.account.name, state, text, detail = text)
        }
    }
}

@Composable
private fun Result(deletion: Deletion, outcome: Deletion.Outcome, actions: DeletionActions) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = Sizes.maxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(screenMargin()),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            ResultHeader(deletion, outcome)
            CompositionLocalProvider(LocalGroupMargin provides 0.dp) { Summary(DeletionTexts.summary(deletion, outcome)) }
            DeletionTexts.leftovers(deletion).forEach { card ->
                StackMessageCard(
                    card.text.asString(),
                    tone = StatusTone.WARNING,
                    actions = card.url?.let { url -> { StackExternalLink(card.linkText?.asString().orEmpty(), { actions.onOpen(url) }) } },
                )
            }
        }
        val isAll = deletion is Deletion.All
        StackFlowActions(
            stringResource(
                when {
                    outcome.isFailure -> Res.string.try_again
                    isAll -> Res.string.start_over
                    else -> Res.string.done
                },
            ),
            onPrimary = if (outcome.isFailure) actions.onRetry else actions.onClose,
            secondaryText = stringResource(Res.string.close).takeIf { outcome.isFailure },
            onSecondary = actions.onClose.takeIf { outcome.isFailure },
        )
    }
}

@Composable
private fun ResultHeader(deletion: Deletion, outcome: Deletion.Outcome) {
    val (icon, tone) = when {
        outcome.isFailure -> StackIcons.ErrorFilled to StatusTone.ERROR
        outcome == Deletion.Outcome.DELETED_WITH_LEFTOVERS -> StackIcons.WarningFilled to StatusTone.WARNING
        else -> StackIcons.CheckCircleFilled to StatusTone.SUCCESS
    }
    Column(
        Modifier.padding(top = Spacing.xl).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        StackIcon(icon, contentDescription = null, size = Sizes.iconHero, tint = tone.colors.color)
        StackStepHeader(
            DeletionTexts.resultTitle(deletion, outcome).asString(),
            message = DeletionTexts.resultMessage(deletion, outcome).asString(),
        )
    }
}

@Composable
private fun Summary(rows: List<SummaryRow>) {
    if (rows.isEmpty()) return
    Column {
        rows.forEachIndexed { index, row ->
            StackListRow(
                row.title.asString(),
                value = row.value.asString().takeIf { row.tone == StatusTone.NEUTRAL },
                trailing = if (row.tone == StatusTone.NEUTRAL) null else ({ StackStatusLabel(row.value.asString(), row.tone) }),
                position = RowPosition(index, rows.size),
            )
        }
    }
}

private val previewAccount = AccountModel("a", "Northwind Studio", ProviderType.APPLE, Instant.fromEpochSeconds(0))
private val previewRepositories = AccountModel("b", "Driftwood", ProviderType.GITHUB, Instant.fromEpochSeconds(0))

private val previewProgress = AccountProgress(
    previewAccount,
    AccountDeletionPlan(AccountDeletionPlan.steps(ProviderType.APPLE, hasPush = false, signOut = null), itemCount = 4, versionCount = 18),
    mapOf(
        AccountDeletionStep.PREPARING to AccountDeletionStepState.DONE,
        AccountDeletionStep.REMOVING_ITEMS to AccountDeletionStepState.ACTIVE,
    ),
)

@StackScreenPreview
@Composable
private fun RunningPreview() = PreviewTheme { Running(Deletion.One(previewProgress)) }

@StackScreenPreview
@Composable
private fun RunningAllPreview() = PreviewTheme {
    Running(Deletion.All(listOf(previewProgress, AccountProgress(previewRepositories)), current = 0))
}

@StackScreenPreview
@Composable
private fun LeftoverPreview() = PreviewTheme {
    val leftover = WebhookLeftover("driftwood/tide", "https://repovale.example/hooks", isDisconnected = true)
    val result = AccountDeletionResult(itemCount = 12, projectLinksRemoved = 2, webhookCount = 3, leftovers = listOf(leftover))
    val deletion = Deletion.One(AccountProgress(previewRepositories, result = result), Deletion.Outcome.DELETED_WITH_LEFTOVERS)
    Result(deletion, Deletion.Outcome.DELETED_WITH_LEFTOVERS, DeletionActions())
}
