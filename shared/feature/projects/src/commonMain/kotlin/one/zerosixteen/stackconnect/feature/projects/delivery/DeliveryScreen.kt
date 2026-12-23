package one.zerosixteen.stackconnect.feature.projects.delivery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.job
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.catalog.asElapsed
import one.zerosixteen.stackconnect.core.catalog.isAboutTheRun
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.progressText
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStage
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageStatus
import one.zerosixteen.stackconnect.core.deliveries.DeliveryTarget
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStageStrip
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.Stage
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_delivery_not_found
import one.zerosixteen.stackconnect.core.resources.android_open_run
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.beta_groups
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.testers
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_footnote_name
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_job
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_no_processing
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_open_firebase
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_open_play_console
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_open_test_flight
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_pipeline
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_processing_usually
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_stages
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_title
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_total
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_uploaded
import one.zerosixteen.stackconnect.core.resources.today_delivery_tracker_waiting_for_store
import one.zerosixteen.stackconnect.core.resources.today_run_detail_open_in
import one.zerosixteen.stackconnect.core.resources.today_run_detail_untitled
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class DeliveryActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRun: () -> Unit = {},
    val onLink: (DeliveryLink) -> Unit = {},
)

/** @param now ticks while the delivery is in progress. Only the lines that count read it. */
@Composable
internal fun DeliveryScreen(state: DeliveryUiState, now: () -> Instant, actions: DeliveryActions, modifier: Modifier = Modifier) {
    StackScaffold(
        // Its column is narrower than a list.
        fillsWidth = true,
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.today_delivery_tracker_title),
                onBack = actions.onBack,
                actions = listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh)),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
    ) { padding ->
        val delivery = state.delivery
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            delivery == null -> StackEmptyState(
                stringResource(Res.string.android_delivery_not_found),
                Modifier.padding(padding),
                icon = StackIcons.Inbox,
            )

            else -> StackPullToRefresh(state.isRefreshing, actions.onRefresh, Modifier.padding(top = padding.calculateTopPadding())) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "header") { Content { Header(delivery, now) } }
                    item(key = "title") { Content { StackSectionHeader(stringResource(Res.string.today_delivery_tracker_stages)) } }
                    items(
                        delivery.stages,
                        key = { it.kind.name },
                    ) { stage -> Content { StageRow(stage, state, delivery, now, actions.onRun) } }
                    item(key = "reason") { Content { Reason(delivery) } }
                    items(
                        state.links,
                        key = { it::class.simpleName.orEmpty() },
                    ) { link -> Content { LinkButton(link) { actions.onLink(link) } } }
                }
            }
        }
    }
}

/** Not wider than a text can be read. */
@Composable
private fun Content(content: @Composable () -> Unit) = CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
    Box(Modifier.widthIn(max = Sizes.maxContentWidth).padding(horizontal = screenMargin())) { content() }
}

@Composable
private fun Header(delivery: Delivery, now: () -> Instant) = StackCard(Modifier.fillMaxWidth()) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        val app = delivery.targets.firstOrNull()?.app
        if (app == null || delivery.isAboutTheRun) {
            StackProviderTile(delivery.repository.host.providerType, size = Sizes.iconHero)
        } else {
            StackAppIcon(app.iconUrl, size = Sizes.iconHero)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.s)) {
            Text(
                delivery.title.asString(),
                // The state is read out when it changes, never the seconds.
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                delivery.run.branch?.let { StackTag(it, icon = StackIcons.GitBranch, isMonospaced = true) }
                StatusLabelView(delivery.state.label)
            }
            Text(
                stringResource(Res.string.today_delivery_tracker_total, delivery.totalDuration(now()).asElapsed()),
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    StackStageStrip(
        delivery.stages.map { Stage(it.kind.title.asString(), it.status.runState) },
        delivery.progressText.asString(),
        Modifier.padding(top = Spacing.l),
    )
}

@Composable
private fun StageRow(stage: DeliveryStage, state: DeliveryUiState, delivery: Delivery, now: () -> Instant, onRun: () -> Unit) {
    val isRun = stage.kind == DeliveryStageKind.CI
    val isLast = stage.kind == DeliveryStageKind.entries.last()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (isRun) Modifier.clickable(role = Role.Button, onClick = onRun) else Modifier)
            .semantics(mergeDescendants = true) { }
            .height(IntrinsicSize.Min)
            .padding(horizontal = Spacing.s),
        Arrangement.spacedBy(Spacing.l),
    ) {
        Marker(stage, isLast)
        Column(Modifier.weight(1f).padding(top = Spacing.s, bottom = Spacing.l), Arrangement.spacedBy(Spacing.xxs)) {
            FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(stage.kind.title.asString(), style = MaterialTheme.typography.titleMedium)
                Times(stage, now)
            }
            Text(
                stage.status.text.asString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (stage.status ==
                    DeliveryStageStatus.FAILED
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            lines(stage, state, delivery).forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isRun) {
                Text(
                    stringResource(Res.string.android_open_run),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** The state, and the line that leads to the next stage. */
@Composable
private fun Marker(stage: DeliveryStage, isLast: Boolean) = Column(
    Modifier.width(Sizes.icon).fillMaxHeight().padding(top = Spacing.s),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    StackRunIcon(stage.status.runState, label = null)
    if (!isLast) {
        VerticalDivider(
            Modifier.weight(1f).padding(top = Spacing.xs),
            thickness = Spacing.xxs,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun Times(stage: DeliveryStage, now: () -> Instant) {
    val start = stage.startedAt ?: return
    val end = stage.endedAt ?: now().takeIf { stage.status == DeliveryStageStatus.CURRENT }
    val duration = end?.let { it - start }?.takeIf { it.inWholeSeconds > 0 }
    Text(
        listOfNotNull(start.asTime(), duration?.asElapsed()).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun lines(stage: DeliveryStage, state: DeliveryUiState, delivery: Delivery): List<String> = when (stage.kind) {
    DeliveryStageKind.PUSH -> {
        listOfNotNull(
            listOfNotNull(delivery.run.commitSha?.take(SHORT_SHA), delivery.run.author).joinToString(" · ").ifEmpty { null },
            delivery.run.title,
        )
    }

    DeliveryStageKind.CI -> {
        val name = delivery.run.name ?: stringResource(Res.string.today_run_detail_untitled)
        listOfNotNull(
            stringResource(Res.string.today_delivery_tracker_pipeline, name, delivery.run.runNumber ?: delivery.run.id),
            state.job?.let { stringResource(Res.string.today_delivery_tracker_job, it) },
        )
    }

    DeliveryStageKind.UPLOAD -> {
        when {
            delivery.targets.isNotEmpty() -> delivery.targets.map {
                stringResource(Res.string.today_delivery_tracker_uploaded, it.title, it.place())
            }

            stage.status == DeliveryStageStatus.CURRENT -> listOf(stringResource(Res.string.today_delivery_tracker_waiting_for_store))

            else -> emptyList()
        }
    }

    DeliveryStageKind.PROCESSING -> {
        when (stage.status) {
            DeliveryStageStatus.CURRENT -> listOf(stringResource(Res.string.today_delivery_tracker_processing_usually))
            DeliveryStageStatus.SKIPPED -> listOf(stringResource(Res.string.today_delivery_tracker_no_processing))
            else -> emptyList()
        }
    }

    DeliveryStageKind.READY -> {
        listOfNotNull(state.testers?.takeIf { stage.status == DeliveryStageStatus.DONE }?.text())
    }
}

@Composable
private fun DeliveryTarget.place(): String {
    val track = build.track?.let { GooglePlayTrackKind.of(it).title.asString() }
    return listOfNotNull(store.title, track).joinToString(" · ")
}

@Composable
private fun TestFlightSummary.text(): String = listOfNotNull(
    pluralStringResource(Res.plurals.beta_groups, groupCount, groupCount),
    testerCount?.let { pluralStringResource(Res.plurals.testers, it, it) },
).joinToString(" · ")

@Composable
private fun Reason(delivery: Delivery) {
    val commit = delivery.run.commitSha?.take(SHORT_SHA) ?: return
    if (delivery.targets.isEmpty()) return
    val run = delivery.run.runNumber ?: delivery.run.id
    StackSectionFooter(stringResource(Res.string.today_delivery_tracker_footnote_name, commit, run))
}

private const val SHORT_SHA = 7

@Composable
private fun LinkButton(link: DeliveryLink, onClick: () -> Unit) = StackButton(
    when (link) {
        is DeliveryLink.TestFlight -> stringResource(Res.string.today_delivery_tracker_open_test_flight)
        is DeliveryLink.PlayConsole -> stringResource(Res.string.today_delivery_tracker_open_play_console)
        is DeliveryLink.Firebase -> stringResource(Res.string.today_delivery_tracker_open_firebase)
        is DeliveryLink.CodeHost -> stringResource(Res.string.today_run_detail_open_in, link.provider.style.name)
    },
    onClick,
    Modifier.fillMaxWidth().padding(top = Spacing.s),
    ButtonEmphasis.TONAL,
    icon = if (link is DeliveryLink.TestFlight) null else StackIcons.OpenInNew,
)
