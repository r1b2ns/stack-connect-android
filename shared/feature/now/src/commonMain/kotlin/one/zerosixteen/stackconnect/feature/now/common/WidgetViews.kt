package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.ago
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.appstoreui.withOneDecimal
import one.zerosixteen.stackconnect.core.designsystem.chart.RankedItem
import one.zerosixteen.stackconnect.core.designsystem.chart.StackMiniBars
import one.zerosixteen.stackconnect.core.designsystem.chart.StackRankedBars
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CrashFreeLevel
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.LIST_LIMIT
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowGroup
import one.zerosixteen.stackconnect.core.now.NowRow
import one.zerosixteen.stackconnect.core.now.NowSection
import one.zerosixteen.stackconnect.core.now.NowWidget
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.RatingsSummary
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import one.zerosixteen.stackconnect.core.now.groupedByAccount
import one.zerosixteen.stackconnect.core.now.isList
import one.zerosixteen.stackconnect.core.now.section
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_now_minutes_chart
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.now_edit_enter
import one.zerosixteen.stackconnect.core.resources.now_ratings_caption
import one.zerosixteen.stackconnect.core.resources.now_realtime_caption
import one.zerosixteen.stackconnect.core.resources.now_remote_config_active
import one.zerosixteen.stackconnect.core.resources.now_remote_config_contents
import one.zerosixteen.stackconnect.core.resources.now_remote_config_published
import one.zerosixteen.stackconnect.core.resources.now_remote_config_published_by
import one.zerosixteen.stackconnect.core.resources.now_remote_config_template
import one.zerosixteen.stackconnect.core.resources.now_remote_config_version
import one.zerosixteen.stackconnect.core.resources.now_stability_caption
import one.zerosixteen.stackconnect.core.resources.now_stability_versions
import one.zerosixteen.stackconnect.core.resources.now_summary_updated
import one.zerosixteen.stackconnect.core.resources.now_widget_see_all
import one.zerosixteen.stackconnect.core.resources.now_widgets_empty_preview
import one.zerosixteen.stackconnect.core.resources.replied
import one.zerosixteen.stackconnect.core.resources.see_more
import org.jetbrains.compose.resources.stringResource

/** What the widgets of a screen draw with. */
@Immutable
internal data class WidgetContext(
    val accounts: Map<String, AccountModel> = emptyMap(),
    val newCardIds: Set<String> = emptySet(),
    val namesAppleId: Boolean = false,
    /** How many items a list shows. */
    val limit: Int = LIST_LIMIT,
    /** Small and of the gallery: never grouped by account. */
    val isPreview: Boolean = false,
    /** From the end of the widget to the edge of the window; 0 when something else is beside it. */
    val margin: Dp = 0.dp,
)

/** What the widgets of the board do. Without them they only show. */
@Immutable
internal class WidgetActions(
    val onHeader: (NowWidget) -> Unit,
    val onOpen: (NowWidget, NowDestination, NowCard?) -> Unit,
    val onDismiss: (NowCard) -> Unit,
    val onEdit: () -> Unit,
)

/** A widget of the board: its title with the way to all of it, and its items. */
@Composable
internal fun WidgetView(widget: NowWidget, context: WidgetContext, actions: WidgetActions, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxWidth()) {
        WidgetHeader(
            widget.kind,
            widget.body.targetName,
            actionText = widget.headerText(),
            onAction = { actions.onHeader(widget) },
            onLongClick = actions.onEdit,
        )
        WidgetBody(
            widget.kind,
            widget.body,
            context,
            ItemActions(
                onOpen = { destination, card -> actions.onOpen(widget, destination, card) },
                onDismiss = actions.onDismiss,
                onEdit = actions.onEdit,
            ),
        )
    }

/** `null` for a widget that is one card: the card opens the same. */
@Composable
private fun NowWidget.headerText(): String? = when {
    kind == NowWidgetKind.NUMBERS -> stringResource(Res.string.see_more)
    kind.isList -> stringResource(Res.string.now_widget_see_all, body.total)
    else -> null
}

@Composable
internal fun WidgetHeader(
    kind: NowWidgetKind,
    targetName: String?,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) = Row(
    modifier
        .fillMaxWidth()
        .then(
            if (onLongClick == null || actionText == null) {
                Modifier
            } else {
                Modifier.combinedClickable(
                    onClickLabel = actionText,
                    role = Role.Button,
                    onLongClickLabel = stringResource(Res.string.now_edit_enter),
                    onLongClick = onLongClick,
                    onClick = onAction,
                )
            },
        ).heightIn(min = Sizes.minTarget)
        .padding(vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    val scheme = MaterialTheme.colorScheme
    StackIcon(kind.icon, contentDescription = null, size = Sizes.iconSmall.scaledWithText(), tint = scheme.primary)
    Text(
        widgetTitle(kind, targetName),
        Modifier.weight(1f).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    if (actionText != null) Text(actionText, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
}

/** The items of a widget, or what it says without any. */
@Composable
internal fun WidgetBody(kind: NowWidgetKind, body: NowWidgetBody, context: WidgetContext, actions: ItemActions) {
    if (body.isEmpty) {
        EmptyWidget(if (context.isPreview) stringResource(Res.string.now_widgets_empty_preview) else kind.emptyText.asString())
        return
    }
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        when (body) {
            is NowWidgetBody.Cards -> when (body.section) {
                NowSection.NUMBERS -> NumbersBody(body.cards, context, actions)
                NowSection.REVIEWS -> ReviewsBody(body.cards, context, actions)
                else -> CardsBody(body.cards, context, actions)
            }

            is NowWidgetBody.Rows -> RowsBody(body.rows, context, actions)

            is NowWidgetBody.Ratings -> RatingsBody(body.summary, context, actions.opening(NowDestination.AllReviews))

            is NowWidgetBody.Realtime -> RealtimeBody(body, actions.opening(body.project.analytics))

            is NowWidgetBody.Stability -> StabilityBody(body, context, actions.opening(body.project.analytics))

            is NowWidgetBody.RemoteConfig -> RemoteConfigBody(
                body,
                actions.opening(NowDestination.RemoteConfig(body.project.accountId, body.project.projectId)),
            )

            is NowWidgetBody.Project -> RowsBody(body.spotlight.facts.take(context.projectFacts), context.copy(isPreview = true), actions)
        }
    }
}

private val WidgetContext.projectFacts: Int get() = if (isPreview) limit else Int.MAX_VALUE

private val FirebaseProjectNumbers.analytics get() = NowDestination.Analytics(accountId, projectId)

private fun ItemActions.opening(destination: NowDestination): (() -> Unit)? = onOpen?.let { { it(destination, null) } }

@Composable
internal fun EmptyWidget(text: String) = Surface(
    Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    Text(
        text,
        Modifier.padding(Spacing.l),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CardsBody(cards: List<NowCard>, context: WidgetContext, actions: ItemActions) =
    Grouped(cards, context, { it.source.accountId }) { card, position ->
        CardRow(card, position, actions, isNew = card.id in context.newCardIds, namesAppleId = context.namesAppleId)
    }

@Composable
private fun RowsBody(rows: List<NowRow>, context: WidgetContext, actions: ItemActions) =
    Grouped(rows, context, { it.accountId }) { row, position -> ItemRow(row, position, actions) }

/** The first items, under a header for each account when they are of more than one. */
@Composable
private fun <T> Grouped(
    items: List<T>,
    context: WidgetContext,
    accountId: (T) -> String?,
    row: @Composable (T, RowPosition) -> Unit,
) = Column {
    val shown = items.take(context.limit)
    val groups = if (context.isPreview) listOf(NowGroup(null, shown)) else shown.groupedByAccount(context.accounts, accountId)
    groups.forEach { group ->
        group.account?.let { AccountHeader(it) }
        group.items.forEachIndexed { index, item -> row(item, RowPosition(index, group.items.size)) }
        if (groups.size > 1) Spacer(Modifier.height(Spacing.s))
    }
}

/** Above the items of one account. */
@Composable
internal fun AccountHeader(account: AccountModel, modifier: Modifier = Modifier) = Row(
    // One heading: the service and the account, not a stop for each.
    modifier
        .fillMaxWidth()
        .padding(horizontal = LocalGroupMargin.current ?: screenMargin(), vertical = Spacing.s)
        .semantics(mergeDescendants = true) { heading() },
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    StackProviderTile(account.providerType, size = Sizes.iconSmall, isDecorative = false)
    Text(
        account.name,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NumbersBody(cards: List<NowCard>, context: WidgetContext, actions: ItemActions) {
    val limit = if (context.isPreview) context.limit else NowSection.NUMBERS.limit
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        cards.take(limit).chunked(2).forEach { row ->
            StackKpiRow(
                row.mapNotNull { card ->
                    val metric = (card.content as? NowCardContent.Metric)?.metric
                    metric?.toKpi(actions.onOpen?.let { open -> { open(card.destination, card) } })
                },
            )
        }
    }
}

@Composable
private fun ReviewsBody(cards: List<NowCard>, context: WidgetContext, actions: ItemActions) = Row(
    Modifier
        .fillMaxWidth()
        .bleeding(context.margin)
        .horizontalScroll(rememberScrollState())
        .height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    cards.take(context.limit).forEach { card ->
        val entry = (card.content as? NowCardContent.Review)?.entry ?: return@forEach
        ReviewCard(
            entry,
            Modifier.width(REVIEW_WIDTH.scaledWithText()).fillMaxHeight(),
            isNew = card.id in context.newCardIds,
            onClick = actions.onOpen?.let { open -> { open(card.destination, card) } },
        )
    }
}

private val REVIEW_WIDTH = 264.dp

/** Goes over the margin at its end, up to the edge of the window: a row that scrolls is not cut before it. */
private fun Modifier.bleeding(margin: Dp): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width + margin.roundToPx()))
    layout(width, placeable.height) { placeable.placeRelative(0, 0) }
}

@Composable
internal fun ReviewCard(entry: ReviewEntry, modifier: Modifier = Modifier, isNew: Boolean = false, onClick: (() -> Unit)? = null) =
    StackCard(modifier, onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            StackAppIcon(entry.iconUrl)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TitleLine(entry.appName, entry.platform?.glyph, isNew)
                Stars(entry.review.rating)
            }
        }
        val title = entry.review.title?.ifBlank { null }
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        entry.review.body?.ifBlank { null }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        val variant = MaterialTheme.colorScheme.onSurfaceVariant
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            entry.review.createdDate?.let {
                Text(it.ago(LocalNow.current), style = MaterialTheme.typography.bodySmall, color = variant)
            }
            if (entry.hasReply) StackStatusLabel(stringResource(Res.string.replied), StatusTone.SUCCESS)
        }
    }

/** The number of a card and what it is about. */
@Composable
private fun BigNumber(value: String, caption: String, tone: StatusTone? = null) = Column {
    Text(
        value,
        style = MaterialTheme.typography.displaySmall.tabularNumbers(),
        color = tone?.colors?.color ?: MaterialTheme.colorScheme.onSurface,
    )
    Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RatingsBody(summary: RatingsSummary, context: WidgetContext, onClick: (() -> Unit)?) = StackCard(onClick = onClick) {
    BigNumber(
        summary.average?.withOneDecimal() ?: MISSING,
        stringResource(Res.string.now_ratings_caption, summary.count.formatted()),
    )
    val shares = (RatingsSummary.STARS downTo 1).associateWith(summary::share)
    val largest = shares.values.max()
    val bars = shares.entries.take(if (context.isPreview) PREVIEW_BARS else RatingsSummary.STARS)
    StackRankedBars(bars.map { (stars, share) -> RankedItem("$stars ★", percent(share), (share / largest).toFloat()) })
}

private const val PREVIEW_BARS = 3

@Composable
internal fun RealtimeBody(body: NowWidgetBody.Realtime, onClick: (() -> Unit)?) = StackCard(onClick = onClick) {
    val metrics = body.project.metrics ?: return@StackCard
    val total = metrics.realtimeTotal ?: 0
    BigNumber(total.toInt().formatted(), stringResource(Res.string.now_realtime_caption))
    if (metrics.realtimePerMinute.isNotEmpty()) {
        StackMiniBars(
            metrics.realtimePerMinute.map { it.toDouble() },
            stringResource(
                Res.string.android_now_minutes_chart,
                metrics.realtimePerMinute
                    .last()
                    .toInt()
                    .formatted(),
            ),
        )
    }
    UpdatedLine(metrics)
}

@Composable
internal fun UpdatedLine(metrics: FirebaseMetrics) = Text(
    stringResource(Res.string.now_summary_updated, metrics.updatedAt.ago(LocalNow.current)),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
internal fun StabilityBody(body: NowWidgetBody.Stability, context: WidgetContext, onClick: (() -> Unit)?) = StackCard(onClick = onClick) {
    body.project.metrics?.crashFreeRate?.let { rate ->
        val level = CrashFreeLevel.of(rate)
        BigNumber(percent(rate), stringResource(Res.string.now_stability_caption), level.tone)
        StackStatusLabel(level.text.asString(), level.tone)
    }
    val versions = body.worstVersions.take(context.limit)
    if (versions.isNotEmpty()) {
        Text(stringResource(Res.string.now_stability_versions), style = MaterialTheme.typography.titleSmall)
        val crashes = versions.map { 1 - (it.crashFreeRate ?: 1.0) }
        val most = crashes.max().takeIf { it > 0 } ?: 1.0
        StackRankedBars(
            versions.zip(crashes) { version, share ->
                RankedItem("${version.appVersion} · ${version.platform}", percent(1 - share), (share / most).toFloat())
            },
        )
    }
    body.project.metrics?.let { UpdatedLine(it) }
}

@Composable
private fun RemoteConfigBody(body: NowWidgetBody.RemoteConfig, onClick: (() -> Unit)?) = StackCard(onClick = onClick) {
    val template = body.project.remoteConfig ?: return@StackCard
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Text(
            template.versionNumber?.let { stringResource(Res.string.now_remote_config_version, it) }
                ?: stringResource(Res.string.now_remote_config_template),
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
        )
        StackStatusLabel(stringResource(Res.string.now_remote_config_active), StatusTone.SUCCESS)
    }
    val lines = listOfNotNull(
        template.updateTime?.let { time ->
            val date = time.ago(LocalNow.current)
            template.updatedBy?.let { stringResource(Res.string.now_remote_config_published_by, date, it) }
                ?: stringResource(Res.string.now_remote_config_published, date)
        },
        stringResource(Res.string.now_remote_config_contents, template.parameterCount, template.conditionCount),
    )
    Column {
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
