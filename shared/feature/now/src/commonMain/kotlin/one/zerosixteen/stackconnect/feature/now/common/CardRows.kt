package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.job
import one.zerosixteen.stackconnect.core.appstoreui.ago
import one.zerosixteen.stackconnect.core.catalog.asElapsed
import one.zerosixteen.stackconnect.core.catalog.isAboutTheRun
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.progressText
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.stageLine
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackLiveRun
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNewBadge
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackRepositoryName
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunStrip
import one.zerosixteen.stackconnect.core.designsystem.component.StackStageStrip
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.Stage
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.TileShape
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowRow
import one.zerosixteen.stackconnect.core.now.RatingsSummary
import one.zerosixteen.stackconnect.core.now.section
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.android_now_run_strip
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.now_card_dismiss
import one.zerosixteen.stackconnect.core.resources.now_edit_enter
import one.zerosixteen.stackconnect.core.resources.today_review_stars
import one.zerosixteen.stackconnect.core.resources.today_run_job_progress
import one.zerosixteen.stackconnect.core.resources.today_run_line_elapsed
import one.zerosixteen.stackconnect.core.resources.today_run_state_awaiting_approval
import one.zerosixteen.stackconnect.core.resources.today_run_trigger_on_branch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** What the user can do with the items of a widget. Without [onOpen] they only show. */
@Immutable
internal class ItemActions(
    val onOpen: ((NowDestination, NowCard?) -> Unit)? = null,
    val onDismiss: ((NowCard) -> Unit)? = null,
    val onEdit: (() -> Unit)? = null,
)

/** A card of the feed as a row of its widget or of its list. */
@Composable
internal fun CardRow(
    card: NowCard,
    position: RowPosition,
    actions: ItemActions,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    namesAppleId: Boolean = false,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menu = cardMenu(card, actions)
    val frame = RowFrame(
        action = actions.onOpen?.let { open -> RowAction.Click { open(card.destination, card) } } ?: RowAction.None,
        position = position,
        onLongClick = if (menu.isEmpty()) null else ({ isMenuOpen = true }),
    )
    Box(modifier) {
        val content = card.content
        when {
            content is NowCardContent.PipelineRun && content.run.isLive -> RunRow(content, frame)
            content is NowCardContent.DeliveryProgress -> DeliveryRow(content.delivery, frame, isNew)
            else -> card.look(namesAppleId)?.let { EventRow(it, card, frame, isNew) }
        }
        // Under the text of the row, not at the edge of the window.
        Box(Modifier.align(Alignment.BottomStart).padding(start = Spacing.xxl)) {
            StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, menu)
        }
    }
}

@Composable
private fun cardMenu(card: NowCard, actions: ItemActions): List<List<StackAction>> {
    if (!card.section.isDismissible) return emptyList()
    val edit = actions.onEdit?.let { StackAction(stringResource(Res.string.now_edit_enter), StackIcons.Edit, onClick = it) }
    val dismiss = actions.onDismiss?.takeIf { card.isDismissible }?.let { dismiss ->
        StackAction(stringResource(Res.string.now_card_dismiss), StackIcons.Close, isDestructive = true) { dismiss(card) }
    }
    return listOf(listOfNotNull(edit), listOfNotNull(dismiss)).filter { it.isNotEmpty() }
}

/** What every kind of row does the same way. */
@Immutable
private class RowFrame(val action: RowAction, val position: RowPosition, val onLongClick: (() -> Unit)?)

@Composable
private fun FramedRow(frame: RowFrame, lead: Lead, supporting: (@Composable () -> Unit)? = null, title: @Composable () -> Unit) = StackRow(
    action = frame.action,
    position = frame.position,
    leading = { LeadView(lead) },
    supporting = supporting,
    onLongClick = frame.onLongClick,
    onLongClickLabel = stringResource(Res.string.android_more_options).takeIf { frame.onLongClick != null },
    title = title,
)

@Composable
private fun EventRow(look: EventLook, card: NowCard, frame: RowFrame, isNew: Boolean) = FramedRow(
    frame,
    look.lead,
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StackStatusLine(look.status.asString(), look.tone)
            look.stars?.let { Stars(it) }
            look.detail?.let { Text(it.asString(), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            look.progress?.let { ProgressLine(it) }
            look.hint?.let { StackStatusLine(it.asString(), StatusTone.WARNING, icon = StackIcons.Lightbulb) }
            Origin(card, look.note)
        }
    },
) { TitleLine(look.title.asString(), look.platform, isNew) }

/** `App Store Connect · 5 minutes ago · 2 pushes` */
@Composable
private fun Origin(card: NowCard, note: UiText?) {
    // Nobody knows since when an account is signed out, and Google Play tells no dates.
    val time = card.date.takeIf { it != Instant.DISTANT_PAST }?.ago(LocalNow.current)
    Text(
        listOfNotNull(card.source.provider.style.name, time, note?.asString()).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
internal fun TitleLine(title: String, platform: PlatformGlyph?, isNew: Boolean = false, isPrivate: Boolean = false) =
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        if (isPrivate) {
            StackRepositoryName(title, isPrivate = true, Modifier.weight(1f, fill = false))
        } else {
            // Two lines of large text are not enough for a title that says where something is ready.
            val lines = if (isLargeText) 4 else 2
            Text(title, Modifier.weight(1f, fill = false), maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
        if (platform != null) StackPlatformIcon(platform)
        if (isNew) StackNewBadge()
    }

@Composable
internal fun ProgressLine(progress: ProgressLook) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    StackProgressBar(progress.share, Modifier.fillMaxWidth(), progress.tone)
    Text(progress.text.asString(), style = MaterialTheme.typography.bodySmall)
}

/** A run that goes on: its stages and the seconds it has been running. */
@Composable
private fun RunRow(content: NowCardContent.PipelineRun, frame: RowFrame) {
    val run = content.run
    val state = if (content.isWaitingForApproval) RunState.WAITING else run.pipelineStatus.runState
    val segments = content.progress?.segments.orEmpty()
    val current = segments.firstOrNull { it.state == CodePipelineJobDisplayState.RUNNING }
    val elapsed = run.startedAt?.let { (LocalSeconds.current.value - it).asElapsed() }
    val trigger = listOfNotNull(run.author, run.branch)
    FramedRow(frame, Lead.Service(content.repository.host.providerType)) {
        StackLiveRun(
            title = run.title(content.repository),
            state = state,
            stateText = (
                if (state ==
                    RunState.WAITING
                ) {
                    UiText.of(Res.string.today_run_state_awaiting_approval)
                } else {
                    run.pipelineStatus.text
                }
            ).asString(),
            stages = segments.map { Stage(it.name.orEmpty(), it.state.runState) },
            progressLabel = stringResource(
                Res.string.today_run_job_progress,
                current?.name.orEmpty(),
                segments.indexOf(current).coerceAtLeast(0) + 1,
                segments.size,
            ),
            current = current?.let { listOfNotNull(it.name, it.job).joinToString(" · ") },
            elapsed = elapsed?.let { if (current == null) stringResource(Res.string.today_run_line_elapsed, it) else it },
            origin = listOfNotNull(
                if (trigger.size == 2) {
                    stringResource(Res.string.today_run_trigger_on_branch, trigger[0], trigger[1])
                } else {
                    trigger.singleOrNull()
                },
                content.repository.name,
            ).joinToString(" · "),
        )
    }
}

private val NowCardContent.PipelineRun.isWaitingForApproval: Boolean
    get() = progress?.segments.orEmpty().let { segments ->
        segments.none { it.state == CodePipelineJobDisplayState.RUNNING } &&
            segments.any { it.state == CodePipelineJobDisplayState.WAITING || it.state == CodePipelineJobDisplayState.MANUAL }
    }

internal val CodePipelineJobDisplayState.runState: RunState
    get() = when (this) {
        CodePipelineJobDisplayState.SUCCEEDED -> RunState.PASSED
        CodePipelineJobDisplayState.FAILED -> RunState.FAILED
        CodePipelineJobDisplayState.RUNNING -> RunState.RUNNING
        CodePipelineJobDisplayState.QUEUED -> RunState.QUEUED
        CodePipelineJobDisplayState.WAITING -> RunState.WAITING
        CodePipelineJobDisplayState.MANUAL -> RunState.MANUAL
        CodePipelineJobDisplayState.NOT_RUN -> RunState.NOT_RUN
        CodePipelineJobDisplayState.CANCELLED -> RunState.CANCELED
        CodePipelineJobDisplayState.SKIPPED, CodePipelineJobDisplayState.NEUTRAL -> RunState.SKIPPED
    }

/** From the push to the store. */
@Composable
private fun DeliveryRow(delivery: Delivery, frame: RowFrame, isNew: Boolean) {
    val app = delivery.targets.firstOrNull()?.app ?: delivery.apps.firstOrNull()
    val lead = if (delivery.isAboutTheRun || app == null) Lead.Service(delivery.repository.host.providerType) else Lead.App(app.iconUrl)
    val isOver = delivery.endedAt != null
    FramedRow(
        frame,
        lead,
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                StackStatusLine(
                    delivery.state.label.text
                        .asString(),
                    delivery.state.label.tone,
                )
                StackStageStrip(
                    delivery.stages.map { Stage(it.kind.title.asString(), it.status.runState) },
                    delivery.progressText.asString(),
                )
                Text(
                    delivery.stageLine(if (isOver) LocalNow.current else LocalSeconds.current.value).asString(),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                )
            }
        },
    ) { TitleLine(delivery.title.asString(), platform = null, isNew) }
}

@Composable
internal fun LeadView(lead: Lead) = when (lead) {
    is Lead.App -> StackAppIcon(lead.url)
    is Lead.Service -> StackProviderTile(lead.provider, size = 40.dp)
    is Lead.Symbol -> SymbolTile(lead.icon, lead.tone)
}

@Composable
private fun SymbolTile(icon: DrawableResource, tone: StatusTone) = Surface(
    Modifier.size(40.dp),
    shape = TileShape,
    color = tone.colors.container,
    contentColor = tone.colors.onContainer,
) { Box(contentAlignment = Alignment.Center) { StackIcon(icon, contentDescription = null) } }

/** One item of a list that is not made of cards. */
@Composable
internal fun ItemRow(row: NowRow, position: RowPosition, actions: ItemActions, modifier: Modifier = Modifier) {
    val look = row.look()
    StackRow(
        modifier,
        action = actions.onOpen?.let { open -> RowAction.Click { open(row.destination, null) } } ?: RowAction.None,
        position = position,
        leading = look.lead?.let { { LeadView(it) } },
        trailing = trailing(look),
        supporting = { RowDetails(look) },
    ) { TitleLine(look.title.asString(), look.platform, isPrivate = look.isPrivate) }
}

/** `null` when the row has nothing to say at its end, or when the text is so large that it goes below. */
@Composable
private fun trailing(look: RowLook): (@Composable () -> Unit)? {
    if (isLargeText || look.value == null) return null
    return { RowValue(look) }
}

@Composable
private fun RowValue(look: RowLook) {
    val value = look.value?.asString() ?: return
    if (look.valueTone == null) {
        Text(value, style = MaterialTheme.typography.labelMedium)
    } else {
        StackStatusLabel(value, look.valueTone)
    }
}

@Composable
private fun RowDetails(look: RowLook) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    look.status?.let { status ->
        if (look.tone == null) Text(status.asString()) else StackStatusLine(status.asString(), look.tone)
    }
    if (look.strip.isNotEmpty()) {
        val passed = look.strip.count { it == CodePipelineStatus.SUCCEEDED }
        val failed = look.strip.count { it == CodePipelineStatus.FAILED }
        StackRunStrip(look.strip.map { it.runState }, stringResource(Res.string.android_now_run_strip, passed, failed))
    }
    look.progress?.let { ProgressLine(it) }
    val time = look.date?.ago(LocalNow.current)
    val detail = listOfNotNull(look.detail?.asString(), time).joinToString(" · ")
    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
    if (isLargeText) RowValue(look)
}

/** The stars of a review. TalkBack reads the number. */
@Composable
internal fun Stars(rating: Int, modifier: Modifier = Modifier) {
    val label = pluralStringResource(Res.plurals.today_review_stars, rating, rating)
    Row(modifier.clearAndSetSemantics { contentDescription = label }) {
        repeat(RatingsSummary.STARS) { index ->
            StackIcon(
                if (index < rating) StackIcons.StarFilled else StackIcons.Star,
                contentDescription = null,
                size = Sizes.iconInText.scaledWithText(),
                tint = if (index < rating) StatusTone.WARNING.colors.color else MaterialTheme.colorScheme.outline,
            )
        }
    }
}
