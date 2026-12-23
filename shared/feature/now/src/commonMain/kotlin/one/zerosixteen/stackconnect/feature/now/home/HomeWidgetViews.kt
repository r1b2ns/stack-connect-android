package one.zerosixteen.stackconnect.feature.now.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.appstoreui.compact
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.chart.StackSparkline
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.defaultIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.now.HomeWidgets
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.ReleaseEntry
import one.zerosixteen.stackconnect.core.now.ReleaseProgress
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.connect_a_firebase_account_to_fill_it
import one.zerosixteen.stackconnect.core.resources.connect_a_github_gitlab_or_azure_devops
import one.zerosixteen.stackconnect.core.resources.daily
import one.zerosixteen.stackconnect.core.resources.daily_active_users_last_30_days
import one.zerosixteen.stackconnect.core.resources.google_play_only_shares_reviews_with_a
import one.zerosixteen.stackconnect.core.resources.last_checked_at
import one.zerosixteen.stackconnect.core.resources.monthly
import one.zerosixteen.stackconnect.core.resources.more
import one.zerosixteen.stackconnect.core.resources.no_apps_in_review
import one.zerosixteen.stackconnect.core.resources.no_data_yet
import one.zerosixteen.stackconnect.core.resources.nothing_awaiting_release
import one.zerosixteen.stackconnect.core.resources.nothing_running_right_now
import one.zerosixteen.stackconnect.core.resources.open_dashboard_to_grant_access
import one.zerosixteen.stackconnect.core.resources.reviews_will_appear_after_the_next_sync
import one.zerosixteen.stackconnect.core.resources.see_more
import one.zerosixteen.stackconnect.core.resources.shows_your_first_firebase_project_once
import one.zerosixteen.stackconnect.core.resources.the_android_rollout_percentage_is_the
import one.zerosixteen.stackconnect.core.resources.this_firebase_project_is_no_longer
import one.zerosixteen.stackconnect.core.resources.weekly
import one.zerosixteen.stackconnect.feature.now.common.EmptyWidget
import one.zerosixteen.stackconnect.feature.now.common.ItemActions
import one.zerosixteen.stackconnect.feature.now.common.ItemRow
import one.zerosixteen.stackconnect.feature.now.common.ProgressLine
import one.zerosixteen.stackconnect.feature.now.common.RealtimeBody
import one.zerosixteen.stackconnect.feature.now.common.ReviewCard
import one.zerosixteen.stackconnect.feature.now.common.StabilityBody
import one.zerosixteen.stackconnect.feature.now.common.TitleLine
import one.zerosixteen.stackconnect.feature.now.common.UpdatedLine
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import one.zerosixteen.stackconnect.feature.now.common.glyph
import one.zerosixteen.stackconnect.feature.now.common.label
import one.zerosixteen.stackconnect.feature.now.common.look
import one.zerosixteen.stackconnect.feature.now.common.title
import org.jetbrains.compose.resources.stringResource

/** The rows of the widgets of "All apps and accounts". */
@Immutable
internal class HomeItemActions(
    val onOpen: (AnalyticsButton, NowDestination) -> Unit = { _, _ -> },
    val onSeeMore: () -> Unit = {},
)

@Composable
internal fun HomeWidgetView(
    widget: HomeWidget,
    issues: Map<String, AccountIssue>,
    actions: HomeItemActions,
    modifier: Modifier = Modifier,
) = Column(modifier.fillMaxWidth()) {
    val kind = widget.configuration.kind
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.s).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        StackIcon(kind.icon, contentDescription = null, size = Sizes.iconSmall.scaledWithText(), tint = MaterialTheme.colorScheme.primary)
        Column {
            val project = (widget.body as? HomeWidgetBody.Firebase)?.project?.name
            Text(listOfNotNull(kind.title.asString(), project).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
            Text(
                kind.summary.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    when (val body = widget.body) {
        is HomeWidgetBody.Releases -> ReleaseRows(kind, body.entries, issues, actions)
        is HomeWidgetBody.Reviews -> ReviewRows(body, actions)
        is HomeWidgetBody.Firebase -> FirebaseBody(kind, body, actions)
        is HomeWidgetBody.Pipelines -> PipelineRows(body, actions)
    }
}

@Composable
private fun ReleaseRows(
    kind: HomeWidgetKind,
    entries: List<ReleaseEntry>,
    issues: Map<String, AccountIssue>,
    actions: HomeItemActions,
) {
    if (entries.isEmpty()) {
        EmptyWidget(
            stringResource(
                if (kind == HomeWidgetKind.IN_REVIEW) Res.string.no_apps_in_review else Res.string.nothing_awaiting_release,
            ),
        )
        return
    }
    val platforms = entries.groupBy { it.platform }.toSortedMap(nullsLast(compareBy { it.ordinal }))
    platforms.forEach { (platform, rows) ->
        if (platforms.size > 1 && platform != null) StackPlatformLabel(platform.glyph, Modifier.padding(vertical = Spacing.s))
        rows.forEachIndexed { index, entry ->
            // Under the name of its platform it does not need the picture again.
            val glyph = platform?.glyph?.takeIf { platforms.size == 1 }
            ReleaseRowView(entry, glyph, issues[entry.accountId], RowPosition(index, rows.size), actions)
        }
    }
    if (kind == HomeWidgetKind.AWAITING_RELEASE && entries.any { it.progress is ReleaseProgress.Rollout }) {
        StackSectionFooter(stringResource(Res.string.the_android_rollout_percentage_is_the))
    }
}

@Composable
private fun ReleaseRowView(
    entry: ReleaseEntry,
    glyph: PlatformGlyph?,
    issue: AccountIssue?,
    position: RowPosition,
    actions: HomeItemActions,
) = StackRow(
    action = RowAction.Click {
        actions.onOpen(AnalyticsButton.WIDGET_APP, NowDestination.App(entry.provider, entry.accountId, entry.appId))
    },
    position = position,
    leading = { StackAppIcon(entry.iconUrl) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StackStatusLine(entry.label.text.asString(), entry.label.tone)
            entry.progress?.let { ProgressLine(it.look()) }
            if (issue != null) StackStatusLine(issue.label.text.asString(), issue.label.tone, icon = issue.label.tone.defaultIcon)
        }
    },
) { TitleLine(entry.title.asString(), glyph) }

@Composable
private fun ReviewRows(body: HomeWidgetBody.Reviews, actions: HomeItemActions) {
    if (body.entries.isEmpty()) {
        EmptyWidget(stringResource(Res.string.reviews_will_appear_after_the_next_sync))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        body.entries.forEach { entry ->
            ReviewCard(entry, onClick = {
                actions.onOpen(AnalyticsButton.WIDGET_REVIEW, NowDestination.Review(entry.accountId, entry.appId, entry.review.id))
            })
        }
        StackButton(stringResource(Res.string.see_more), actions.onSeeMore, emphasis = ButtonEmphasis.TEXT)
    }
    if (body.hasPlayReviews) StackSectionFooter(stringResource(Res.string.google_play_only_shares_reviews_with_a))
}

@Composable
private fun FirebaseBody(kind: HomeWidgetKind, body: HomeWidgetBody.Firebase, actions: HomeItemActions) {
    val project = body.project
    if (project == null) {
        EmptyWidget(
            stringResource(
                when {
                    body.chosen -> Res.string.this_firebase_project_is_no_longer
                    body.hasAccount -> Res.string.shows_your_first_firebase_project_once
                    else -> Res.string.connect_a_firebase_account_to_fill_it
                },
            ),
        )
        return
    }
    val open = { actions.onOpen(AnalyticsButton.WIDGET_ANALYTICS, NowDestination.Analytics(project.accountId, project.projectId)) }
    val metrics = project.metrics
    when {
        metrics == null -> StackCard(onClick = open) {
            val text = if (project.needsAccess) Res.string.open_dashboard_to_grant_access else Res.string.no_data_yet
            Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        kind == HomeWidgetKind.FIREBASE_REALTIME -> RealtimeBody(NowWidgetBody.Realtime(project), open)

        kind == HomeWidgetKind.FIREBASE_STABILITY -> StabilityBody(NowWidgetBody.Stability(project), WidgetContext(limit = 0), open)

        else -> ActiveUsers(metrics, open)
    }
}

@Composable
private fun ActiveUsers(metrics: FirebaseMetrics, onClick: () -> Unit) = StackCard(onClick = onClick) {
    fun Long?.text() = this?.compact() ?: MISSING
    StackKpiRow(
        listOf(
            Kpi(stringResource(Res.string.daily), metrics.daily.text()),
            Kpi(stringResource(Res.string.weekly), metrics.weekly.text()),
            Kpi(stringResource(Res.string.monthly), metrics.monthly.text()),
        ),
    )
    if (metrics.dailySeries.size > 1) {
        val label = stringResource(Res.string.daily_active_users_last_30_days)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StackSparkline(metrics.dailySeries.map { it.toDouble() }, Modifier.fillMaxWidth().height(48.dp))
    }
    UpdatedLine(metrics)
}

@Composable
private fun PipelineRows(body: HomeWidgetBody.Pipelines, actions: HomeItemActions) {
    if (body.runs.isEmpty()) {
        val nothing = stringResource(Res.string.nothing_running_right_now)
        val checked = body.checkedAt?.let { stringResource(Res.string.last_checked_at, it.asTime()) }
        EmptyWidget(
            if (body.hasAccount) {
                listOfNotNull(nothing, checked).joinToString(". ")
            } else {
                stringResource(Res.string.connect_a_github_gitlab_or_azure_devops)
            },
        )
        return
    }
    val shown = body.runs.take(HomeWidgets.RUNS)
    val item = ItemActions(onOpen = { destination, _ -> actions.onOpen(AnalyticsButton.WIDGET_PIPELINE_RUN, destination) })
    shown.forEachIndexed { index, run -> ItemRow(run, RowPosition(index, shown.size), item) }
    if (body.runs.size > shown.size) StackSectionFooter(stringResource(Res.string.more, body.runs.size - shown.size))
}
