package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCollapsibleHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.analytics
import one.zerosixteen.stackconnect.core.resources.analytics_reports
import one.zerosixteen.stackconnect.core.resources.analytics_reports_pinned_empty_title
import one.zerosixteen.stackconnect.core.resources.android_reports_pin_hint
import one.zerosixteen.stackconnect.core.resources.app_store_connect_reports
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.available_offline
import one.zerosixteen.stackconnect.core.resources.browse_analytics_reports_grouped_by
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.download_keep
import one.zerosixteen.stackconnect.core.resources.download_report_files_and_keep_them
import one.zerosixteen.stackconnect.core.resources.hidden
import one.zerosixteen.stackconnect.core.resources.hide
import one.zerosixteen.stackconnect.core.resources.open_your_saved_reports_anytime_even
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.pin_item_section_pinned
import one.zerosixteen.stackconnect.core.resources.search_reports
import one.zerosixteen.stackconnect.core.resources.unhide
import one.zerosixteen.stackconnect.feature.appstoreteam.ReportRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ReportsPanes(accountId: String, appId: String, navigator: Navigator) = Panes(
    navigator,
    route = { ReportRoute(accountId, appId, it) },
    list = { selectedName, onOpen -> Reports(accountId, appId, navigator, onOpen, selectedName) },
    detail = { name, onBack -> ReportDetail(accountId, appId, name, navigator, onBack) },
)

@Composable
private fun Reports(accountId: String, appId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedName: String?) {
    val viewModel = koinViewModel<ReportsViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        ReportsScreen(
            state,
            snackbar,
            ReportsActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.REPORT)
                    onOpen(it.name)
                },
                onPin = viewModel::setPinned,
                onHide = viewModel::setHidden,
                onToggleHidden = { viewModel.tap(AnalyticsButton.HIDDEN_SECTION) },
            ),
            selectedName = selectedName,
        )
        if (state.showsIntro) ReportsIntro(viewModel::closeIntro)
    }
}

internal class ReportsActions(
    val onBack: () -> Unit = {},
    val onOpen: (CatalogReport) -> Unit = {},
    val onPin: (CatalogReport, Boolean) -> Unit = { _, _ -> },
    val onHide: (CatalogReport, Boolean) -> Unit = { _, _ -> },
    val onToggleHidden: () -> Unit = {},
)

@Composable
internal fun ReportsScreen(
    state: ReportsState,
    snackbar: StackSnackbarState,
    actions: ReportsActions,
    modifier: Modifier = Modifier,
    selectedName: String? = null,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.analytics), onBack = actions.onBack, scrollBehavior = it) },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    var showsHidden by rememberSaveable { mutableStateOf(false) }
    when {
        state.isLoading -> StackLoading(Modifier.padding(padding))

        state.denial != null -> StackEmptyState(
            stringResource(Res.string.analytics),
            Modifier.padding(padding),
            state.denial.asString(),
            StackIcons.BarChartFilled,
        )

        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            item(key = "search") { ReportSearch(state, actions.onOpen) }
            item(key = "pinned") {
                StackSectionHeader(stringResource(Res.string.pin_item_section_pinned))
                if (state.pinned.isEmpty()) {
                    StackListRow(
                        stringResource(Res.string.analytics_reports_pinned_empty_title),
                        subtitle = stringResource(Res.string.android_reports_pin_hint),
                        leading = { StackIcon(StackIcons.Keep, contentDescription = null) },
                        position = RowPosition(0, 1),
                    )
                }
            }
            reports(state.pinned, ReportPlace.PINNED, actions, selectedName)
            state.sections.forEach { (category, reports) ->
                item(key = category) { StackSectionHeader(stringResource(category.title)) }
                reports(reports, ReportPlace.CATEGORY, actions, selectedName)
            }
            if (state.hidden.isNotEmpty()) {
                item(key = "hidden") {
                    StackCollapsibleHeader(
                        stringResource(Res.string.hidden),
                        state.hidden.size,
                        showsHidden,
                        {
                            actions.onToggleHidden()
                            showsHidden = !showsHidden
                        },
                    )
                }
                if (showsHidden) reports(state.hidden, ReportPlace.HIDDEN, actions, selectedName)
            }
        }
    }
}

private enum class ReportPlace { PINNED, CATEGORY, HIDDEN }

private fun LazyListScope.reports(reports: List<CatalogReport>, place: ReportPlace, actions: ReportsActions, selectedName: String?) =
    stackGroup(reports, key = { it.name }) { report, position ->
        val isPinned = place == ReportPlace.PINNED
        val pin = StackAction(
            stringResource(if (isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
            if (isPinned) StackIcons.KeepOff else StackIcons.Keep,
        ) { actions.onPin(report, !isPinned) }
        val isHidden = place == ReportPlace.HIDDEN
        val hide = StackAction(
            stringResource(if (isHidden) Res.string.unhide else Res.string.hide),
            if (isHidden) StackIcons.Visibility else StackIcons.VisibilityOff,
        ) { actions.onHide(report, !isHidden) }
        ActionRow(
            if (isHidden) listOf(hide) else listOf(pin, hide),
            RowAction.Click(selectedName?.let { it == report.name }) { actions.onOpen(report) },
            position,
            name = stringResource(report.title),
            swipe = hide,
            startSwipe = pin,
            supporting = { Text(stringResource(report.subtitle), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        ) { Text(stringResource(report.title)) }
    }

/** Also finds the hidden ones. */
@Composable
private fun ReportSearch(state: ReportsState, onOpen: (CatalogReport) -> Unit) {
    val query = rememberTextFieldState()
    val texts = ReportCatalog.all.associateWith { listOf(it.title, it.subtitle, it.category.title).map { text -> stringResource(text) } }
    StackSearchBar(query, stringResource(Res.string.search_reports), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(state.pinned + state.sections.flatMap { it.second } + state.hidden, text) { texts.getValue(it) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.name }) { report ->
                    StackListRow(
                        stringResource(report.title),
                        subtitle = stringResource(report.subtitle),
                        onClick = {
                            close()
                            onOpen(report)
                        },
                    )
                }
            }
        }
    }
}

/** What this is, once. Leaving it in any way is the same as "Continue". */
@Composable
private fun ReportsIntro(onContinue: () -> Unit) = TrackedScreen(AnalyticsScreen.ONBOARDING) {
    StackBottomSheet(onContinue, title = stringResource(Res.string.analytics_reports), opensFully = true) {
        IntroFeature(StackIcons.BarChartFilled, Res.string.app_store_connect_reports, Res.string.browse_analytics_reports_grouped_by)
        IntroFeature(StackIcons.Download, Res.string.download_keep, Res.string.download_report_files_and_keep_them)
        IntroFeature(StackIcons.WifiOff, Res.string.available_offline, Res.string.open_your_saved_reports_anytime_even)
        StackButton(
            stringResource(Res.string.continue_text),
            onContinue,
            Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l),
            size = ButtonSize.MEDIUM,
        )
    }
}

@Composable
private fun IntroFeature(icon: DrawableResource, title: StringResource, text: StringResource) = Row(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    StackIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Column {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@StackScreenPreview
@Composable
private fun ReportsPreview() = PreviewTheme {
    ReportsScreen(
        ReportsState(
            isLoading = false,
            pinned = ReportCatalog.all.take(1),
            sections = ReportCatalog.all
                .drop(2)
                .groupBy { it.category }
                .toList(),
            hidden = ReportCatalog.all.subList(1, 2),
        ),
        rememberStackSnackbarState(),
        ReportsActions(),
    )
}
