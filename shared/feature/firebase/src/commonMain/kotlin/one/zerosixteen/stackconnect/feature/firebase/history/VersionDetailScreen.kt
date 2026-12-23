package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.ktor.client.request.parameter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeKind
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeSide
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigChangeFilter
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.core.providers.firebase.isSearchable
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.conditions_97d4
import one.zerosixteen.stackconnect.core.resources.default_value
import one.zerosixteen.stackconnect.core.resources.parameters
import one.zerosixteen.stackconnect.core.resources.remote_config_change_added
import one.zerosixteen.stackconnect.core.resources.remote_config_change_changed
import one.zerosixteen.stackconnect.core.resources.remote_config_change_removed
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_with
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_with_another
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_with_current
import one.zerosixteen.stackconnect.core.resources.remote_config_field_after
import one.zerosixteen.stackconnect.core.resources.remote_config_field_before
import one.zerosixteen.stackconnect.core.resources.remote_config_groups
import one.zerosixteen.stackconnect.core.resources.remote_config_history_changes_since
import one.zerosixteen.stackconnect.core.resources.remote_config_history_expired_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_expired_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_first_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_forced_note
import one.zerosixteen.stackconnect.core.resources.remote_config_history_newer
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_changes_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_changes_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_earlier_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_earlier_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_note
import one.zerosixteen.stackconnect.core.resources.remote_config_history_older
import one.zerosixteen.stackconnect.core.resources.remote_config_history_open_console
import one.zerosixteen.stackconnect.core.resources.remote_config_history_open_version
import one.zerosixteen.stackconnect.core.resources.remote_config_history_reload_list
import one.zerosixteen.stackconnect.core.resources.remote_config_history_rollback_note
import one.zerosixteen.stackconnect.core.resources.remote_config_history_search_changes
import one.zerosixteen.stackconnect.core.resources.remote_config_history_unrecognized_message
import one.zerosixteen.stackconnect.core.resources.remote_config_history_unrecognized_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_version_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_view_contents
import one.zerosixteen.stackconnect.core.resources.remote_config_history_view_jsondiff
import one.zerosixteen.stackconnect.core.resources.remote_config_order_title
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigComparisonRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigContentsRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigValueRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigVersionParameterRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigVersionRoute
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class VersionDetailActions(
    val onNewer: () -> Unit = {},
    val onOlder: () -> Unit = {},
    val onOpenVersion: (String) -> Unit = {},
    val onCompareWithCurrent: () -> Unit = {},
    val onCompareWithAnother: () -> Unit = {},
    val onContents: () -> Unit = {},
    val onConsole: () -> Unit = {},
    val onFilter: (RemoteConfigChangeFilter) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onOpenValue: (ValueKey) -> Unit = {},
    val onOpenParameter: (String) -> Unit = {},
    val onJsonDiff: () -> Unit = {},
    val onReloadList: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param onBack `null` in the pane beside the list. */
@Composable
internal fun VersionDetail(accountId: String, projectId: String, number: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<VersionDetailViewModel> { parametersOf(accountId, projectId, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var isPicking by rememberSaveable { mutableStateOf(false) }

    fun compareWith(other: String) {
        val (from, to) = inOrder(state.number, other)
        navigator.open(RemoteConfigComparisonRoute(accountId, projectId, from, to))
    }
    FeatureScreen(viewModel, snackbar) {
        VersionDetailScreen(
            state,
            VersionDetailActions(
                viewModel::showNewer,
                viewModel::showOlder,
                {
                    viewModel.tap(AnalyticsButton.OPEN_VERSION)
                    navigator.open(RemoteConfigVersionRoute(accountId, projectId, it))
                },
                {
                    viewModel.tap(AnalyticsButton.COMPARE_WITH_CURRENT)
                    state.current?.let(::compareWith)
                },
                { isPicking = true },
                {
                    viewModel.tap(AnalyticsButton.VIEW_CONTENTS)
                    navigator.open(RemoteConfigContentsRoute(accountId, projectId, state.number))
                },
                {
                    viewModel.tap(AnalyticsButton.OPEN_FIREBASE_CONSOLE)
                    browser.openUri(consolePage(projectId))
                },
                viewModel::pick,
                viewModel::search,
                { key ->
                    viewModel.tap(AnalyticsButton.OPEN_VALUE)
                    navigator.open(
                        RemoteConfigValueRoute(accountId, projectId, state.changes?.since, state.number, key.parameter, key.condition),
                    )
                },
                { navigator.open(RemoteConfigVersionParameterRoute(accountId, projectId, state.number, it)) },
                {
                    viewModel.tap(AnalyticsButton.VIEW_JSONDIFF)
                    navigator.open(RemoteConfigValueRoute(accountId, projectId, state.changes?.since, state.number))
                },
                {
                    viewModel.reloadList()
                    onBack?.invoke()
                },
                failureActions(viewModel, accountId, navigator, onBack, viewModel::retry),
            ),
            snackbar,
        )
        if (isPicking) {
            ScreenScope {
                VersionPicker(accountId, projectId, except = state.number, {
                    isPicking = false
                    compareWith(it)
                }, { isPicking = false })
            }
        }
    }
}

@Composable
internal fun VersionDetailScreen(
    state: VersionDetailState,
    actions: VersionDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.remote_config_history_version_title, state.number),
            onBack = actions.failure.onBack,
            actions = listOf(
                StackAction(
                    stringResource(Res.string.remote_config_history_newer),
                    StackIcons.ArrowUpward,
                    isEnabled = state.hasNewer,
                    onClick = actions.onNewer,
                ),
                StackAction(
                    stringResource(Res.string.remote_config_history_older),
                    StackIcons.ArrowDownward,
                    isEnabled = state.hasOlder,
                    onClick = actions.onOlder,
                ),
            ),
            menu = listOf(detailMenu(state, actions)),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    val failure = state.load.blocking(hasContent = state.content != null)
    when {
        state.isExpired -> Expired(state.number, actions.onReloadList, Modifier.padding(padding))
        failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
        state.version == null -> StackSkeletonRows(Modifier.padding(padding))
        else -> DetailContent(state, state.version, actions, padding)
    }
}

@Composable
private fun detailMenu(state: VersionDetailState, actions: VersionDetailActions) = listOfNotNull(
    StackAction(
        stringResource(Res.string.remote_config_compare_with_current),
        StackIcons.CompareArrows,
        onClick = actions.onCompareWithCurrent,
    ).takeIf { state.version?.isCurrent == false },
    StackAction(
        stringResource(Res.string.remote_config_compare_with_another),
        StackIcons.CompareArrows,
        onClick = actions.onCompareWithAnother,
    ),
    StackAction(stringResource(Res.string.remote_config_history_view_contents), StackIcons.ListAlt, onClick = actions.onContents),
    StackAction(stringResource(Res.string.remote_config_history_open_console), StackIcons.OpenInNew, onClick = actions.onConsole),
)

@Composable
internal fun Expired(number: String, onReloadList: () -> Unit, modifier: Modifier = Modifier) = StackEmptyState(
    stringResource(Res.string.remote_config_history_expired_title, number),
    modifier,
    stringResource(Res.string.remote_config_history_expired_message),
    StackIcons.History,
    stringResource(Res.string.remote_config_history_reload_list),
    onReloadList,
)

@Composable
private fun DetailContent(state: VersionDetailState, version: VersionItem, actions: VersionDetailActions, padding: PaddingValues) =
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = padding.withExtra(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        item(key = "header") { VersionHeader(version, state.changes?.since, actions) }
        when (val content = state.content) {
            null -> {
                item(key = "loading") { StackSkeletonRows(count = 3) }
            }

            is VersionContent.First -> {
                item(key = "first") { StackSectionHeader(stringResource(Res.string.remote_config_history_first_title)) }
                contents(content.contents, actions.onOpenParameter)
            }

            VersionContent.NoEarlier -> {
                item(key = "none") { NoEarlier(version, actions) }
            }

            is VersionContent.Changes -> {
                state.changes?.let { changes(it, state.filter, actions) }
            }
        }
    }

@Composable
private fun VersionHeader(version: VersionItem, since: String?, actions: VersionDetailActions) = Column(
    Modifier.padding(horizontal = screenMargin()).padding(top = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    VersionBadges(version)
    Text("#${version.number}", style = MaterialTheme.typography.headlineMedium)
    Text(
        listOfNotNull(version.time?.asDateTime(), joined(version.author, version.origin).asString()).joinToString("\n"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    version.serviceEmail?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium) } }
    Text(version.note ?: stringResource(Res.string.remote_config_history_no_note), style = MaterialTheme.typography.bodyLarge)
    if (version.isForced) StackMessageCard(stringResource(Res.string.remote_config_history_forced_note), tone = StatusTone.WARNING)
    val source = version.rollbackSource
    if (source != null && since != null) {
        StackMessageCard(stringResource(Res.string.remote_config_history_rollback_note, source, since), tone = StatusTone.INFO, actions = {
            StackButton(
                stringResource(Res.string.remote_config_history_open_version, source),
                { actions.onOpenVersion(source) },
                emphasis = ButtonEmphasis.TEXT,
            )
        })
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackButton(
            stringResource(Res.string.remote_config_compare_with),
            actions.onCompareWithAnother,
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.CompareArrows,
        )
        StackButton(
            stringResource(Res.string.remote_config_history_view_contents),
            actions.onContents,
            emphasis = ButtonEmphasis.OUTLINED,
            icon = StackIcons.ListAlt,
        )
    }
}

@Composable
private fun NoEarlier(version: VersionItem, actions: VersionDetailActions) = StackEmptyState(
    stringResource(Res.string.remote_config_history_no_earlier_title),
    message = stringResource(Res.string.remote_config_history_no_earlier_message),
    icon = StackIcons.History,
    extra = {
        if (!version.isCurrent) {
            StackButton(
                stringResource(Res.string.remote_config_compare_with_current),
                actions.onCompareWithCurrent,
                emphasis = ButtonEmphasis.TEXT,
            )
        }
    },
)

private fun LazyListScope.changes(changes: ShownChanges, filter: RemoteConfigChangeFilter, actions: VersionDetailActions) {
    if (changes.isSame) {
        item(key = "same") {
            StackEmptyState(
                stringResource(Res.string.remote_config_history_no_changes_title),
                message = stringResource(Res.string.remote_config_history_no_changes_message, changes.since),
                icon = StackIcons.CheckCircle,
            )
        }
        return
    }
    item(key = "since") { ChangesHeader(changes) }
    if (changes.isSearchable) item(key = "search") { ChangeSearch(changes.filters, filter, actions.onFilter, actions.onSearch) }
    if (changes.hasUnknown) item(key = "unknown") { UnknownChange(actions.onJsonDiff) }
    if (changes.cards.all.isEmpty() && !changes.hasUnknown) item(key = "nothing") { StackNoResults("") }
    cards(Res.string.conditions_97d4, changes.cards.conditions, actions.onOpenValue)
    cards(Res.string.parameters, changes.cards.parameters, actions.onOpenValue)
    cards(Res.string.remote_config_groups, changes.cards.groups, actions.onOpenValue)
}

@Composable
private fun ChangesHeader(changes: ShownChanges) {
    val title = stringResource(Res.string.remote_config_history_changes_since, changes.since)
    val count = changeCount(changes.parameterCount, changes.conditionCount, changes.groupCount)
    // Beside large text the title would get a word per line.
    if (isLargeText) {
        Column {
            StackSectionHeader(title)
            StackSectionFooter(count)
        }
    } else {
        StackSectionHeader(title) {
            Text(count, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun LazyListScope.cards(title: StringResource, cards: List<ChangeCard>, onOpenValue: (ValueKey) -> Unit) {
    if (cards.isEmpty()) return
    item(key = title.key, contentType = "header") { StackSectionHeader(stringResource(title)) }
    items(cards, key = ChangeCard::key, contentType = { "card" }) { card ->
        ChangeCardView(card, onOpenValue, Modifier.padding(horizontal = screenMargin()))
    }
}

/** For a long list of changes only. */
@Composable
internal fun ChangeSearch(
    filters: List<FilterCount>,
    selected: RemoteConfigChangeFilter,
    onFilter: (RemoteConfigChangeFilter) -> Unit,
    onSearch: (String) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    val query = rememberTextFieldState()
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.drop(1).collect { onSearch(it) } }
    FilterField(query, stringResource(Res.string.remote_config_history_search_changes), Modifier.padding(horizontal = screenMargin()))
    if (filters.isNotEmpty()) {
        val names = filters.associate { it.filter to "${stringResource(it.filter.title)} (${it.count})" }
        StackFilterChips(filters.map { it.filter }, selected, names::getValue, onFilter)
    }
}

private val RemoteConfigChangeFilter.title: StringResource
    get() = when (this) {
        RemoteConfigChangeFilter.ALL -> Res.string.all
        RemoteConfigChangeFilter.ADDED -> Res.string.remote_config_change_added
        RemoteConfigChangeFilter.CHANGED -> Res.string.remote_config_change_changed
        RemoteConfigChangeFilter.REMOVED -> Res.string.remote_config_change_removed
    }

@Composable
internal fun UnknownChange(onJsonDiff: () -> Unit) = StackMessageCard(
    stringResource(Res.string.remote_config_history_unrecognized_message),
    Modifier.padding(horizontal = screenMargin()),
    title = stringResource(Res.string.remote_config_history_unrecognized_title),
    tone = StatusTone.WARNING,
    actions = {
        StackButton(stringResource(Res.string.remote_config_history_view_jsondiff), onJsonDiff, emphasis = ButtonEmphasis.TEXT)
    },
)

internal val previewCards = ChangeCards(
    parameters = listOf(
        ChangeCard(
            "parameter/min_supported_version",
            UiText.Plain("min_supported_version"),
            ChangeKind.CHANGED,
            UiText.Plain("4.0.0 → 4.2.0"),
            parts = listOf(
                ChangePart.Sides(
                    UiText.of(Res.string.default_value),
                    listOf(
                        Side(UiText.of(Res.string.remote_config_field_before), UiText.Plain("4.0.0"), ChangeSide.Kind.BEFORE),
                        Side(UiText.of(Res.string.remote_config_field_after), UiText.Plain("4.2.0"), ChangeSide.Kind.AFTER),
                    ),
                ),
            ),
        ),
    ),
    conditions = listOf(
        ChangeCard(
            "order",
            UiText.of(Res.string.remote_config_order_title),
            ChangeKind.REORDERED,
            UiText.Plain(""),
            order = OrderChange(
                listOf("iOS users", "Brazil", "Beta testers"),
                listOf("iOS users", "Beta testers", "Brazil"),
                setOf("Beta testers"),
                emptyList(),
                listOf("welcome_message"),
            ),
        ),
    ),
)

@Composable
private fun PreviewDetail(content: VersionContent, version: VersionItem, changes: ShownChanges? = null) = PreviewTheme {
    VersionDetailScreen(
        VersionDetailState(version.number, LoadState(isSyncing = false), version, content, changes, hasOlder = true),
        VersionDetailActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun ChangesPreview() = PreviewDetail(
    VersionContent.Changes("46", RemoteConfigDiff(emptyList(), emptyList(), null, emptyList(), 1u, 2u, hasUnrecognizedChanges = false)),
    previewVersion("47", "Enable the shade forecast for iOS", isCurrent = true),
    ShownChanges("46", isSame = false, hasUnknown = true, previewCards, 1, 1, 0, isSearchable = false, emptyList()),
)

@StackScreenPreview
@Composable
private fun NoEarlierPreview() = PreviewDetail(VersionContent.NoEarlier, previewVersion("41", null).copy(isForced = true))

@StackScreenPreview
@Composable
private fun ExpiredPreview() = PreviewTheme {
    VersionDetailScreen(VersionDetailState("109", isExpired = true), VersionDetailActions(), rememberStackSnackbarState())
}
