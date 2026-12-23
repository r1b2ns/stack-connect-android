package one.zerosixteen.stackconnect.feature.appstore.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_current_state
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.history
import one.zerosixteen.stackconnect.core.resources.no_history
import one.zerosixteen.stackconnect.core.resources.no_version_history_found_for_this_app
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_history
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.v
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.asDateTime
import one.zerosixteen.stackconnect.feature.appstore.common.glyph
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

@Composable
internal fun AppHistory(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<AppHistoryViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) { AppHistoryScreen(state, snackbar, navigator::back, viewModel::refresh) }
}

@Composable
internal fun AppHistoryScreen(
    state: AppHistoryState,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.history),
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isRefreshing && !state.isLoading },
) { padding ->
    StackPullToRefresh(state.isRefreshing, onRefresh) {
        when {
            state.isLoading -> {
                StackSkeletonRows(Modifier.padding(padding))
            }

            state.error != null -> {
                StackErrorState(state.error.asString(), Modifier.padding(padding), onRefresh)
            }

            state.sections.isEmpty() -> {
                StackEmptyState(
                    stringResource(Res.string.no_history),
                    Modifier.padding(padding),
                    stringResource(Res.string.no_version_history_found_for_this_app),
                    StackIcons.History,
                )
            }

            else -> {
                // A sticky header stops at the content padding: the bar has its own room, or rows would show above it.
                val top = padding.calculateTopPadding()
                LazyColumn(
                    Modifier.fillMaxSize().padding(top = top),
                    contentPadding = padding.withExtra(top = -top, bottom = Spacing.xl),
                ) {
                    item(key = "search") { HistorySearch(state.sections) }
                    timeline(state.sections)
                }
            }
        }
    }
}

private fun LazyListScope.timeline(sections: List<VersionHistory>, isOnSearch: Boolean = false) = sections.forEach { section ->
    stickyHeader(key = section.versionId) { VersionHeader(section, isOnSearch) }
    itemsIndexed(section.entries, key = { _, entry -> entry.id }) { index, entry ->
        TimelineRow(entry, isFirst = index == 0, isLast = index == section.entries.lastIndex)
    }
}

@Composable
private fun VersionHeader(section: VersionHistory, isOnSearch: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isOnSearch) scheme.surfaceContainerHigh else scheme.surface)
            .padding(horizontal = screenMargin(), vertical = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.v, section.version),
            Modifier.semantics { heading() },
            color = scheme.primary,
            style = MaterialTheme.typography.titleSmall,
        )
        StackPlatformLabel(section.platform.glyph)
    }
}

/** A dot in the color of the status on the line of its version. The status is also in words. */
@Composable
private fun TimelineRow(entry: HistoryEntry, isFirst: Boolean, isLast: Boolean) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val dot = entry.status.tone.colors.color
    val status = entry.status.text.asString()
    val activity = entry.activity.asString()
    val margin = screenMargin()
    val facts = listOfNotNull(
        entry.date?.asDateTime() ?: stringResource(Res.string.android_current_state),
        entry.person,
        status.takeIf { it != activity },
    )
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val inset = (TIMELINE_START + margin).toPx()
                val x = if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset
                val y = DOT_TOP.toPx()
                drawLine(
                    line,
                    Offset(x, if (isFirst) y else 0f),
                    Offset(x, if (isLast) y else size.height),
                    2.dp.toPx(),
                )
                drawCircle(dot, DOT_RADIUS.toPx(), Offset(x, y))
            }.padding(start = margin + TEXT_START, end = margin, top = Spacing.s, bottom = Spacing.m)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(activity, style = MaterialTheme.typography.bodyLarge)
        Text(
            facts.joinToString(" · "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun HistorySearch(sections: List<VersionHistory>) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_history), Modifier.padding(bottom = Spacing.s)) {
        val text = query.text.trim().toString()
        val words = sections.map { section ->
            val platform = Platforms.name(section.platform.raw).asString()
            Triple(section, platform, section.entries.map { HistoryWords(it, it.activity.asString(), it.status.text.asString()) })
        }
        val found = searchHistory(words, text)
        TrackSearch(text, found.size)
        if (found.isEmpty()) StackNoResults(text) else LazyColumn { timeline(found, isOnSearch = true) }
    }
}

private val TIMELINE_START = 8.dp
private val TEXT_START = 32.dp
private val DOT_TOP = 20.dp
private val DOT_RADIUS = 5.dp

private val previewHistory = buildHistory(
    listOf(
        AppStoreVersionModel(
            "1",
            AppPlatform.IOS,
            AppStoreState.REJECTED,
            versionString = "4.3.0",
            createdDate = Instant.parse("2026-01-06T10:00:00Z"),
            appId = "1",
        ),
        AppStoreVersionModel(
            "2",
            AppPlatform.IOS,
            AppStoreState.READY_FOR_SALE,
            versionString = "4.2.0",
            createdDate = Instant.parse("2025-12-02T10:00:00Z"),
            appId = "1",
        ),
    ),
    listOf(
        ReviewSubmissionModel("a", "1", "IOS", Instant.parse("2026-01-09T10:00:00Z"), "UNRESOLVED_ISSUES", "4.3.0", "1", "Ana Souza"),
        ReviewSubmissionModel("b", "1", "IOS", Instant.parse("2025-12-04T10:00:00Z"), "COMPLETE", "4.2.0", "2", "Leo Park"),
    ),
)

@Composable
private fun PreviewHistory(state: AppHistoryState) = PreviewTheme { AppHistoryScreen(state, rememberStackSnackbarState(), {}, {}) }

@StackScreenPreview
@Composable
private fun AppHistoryPreview() = PreviewHistory(AppHistoryState(isLoading = false, sections = previewHistory))

@StackScreenPreview
@Composable
private fun NoAppHistoryPreview() = PreviewHistory(AppHistoryState(isLoading = false))
