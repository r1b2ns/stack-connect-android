package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.request.parameter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigChangeFilter
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.core.providers.firebase.isSearchable
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_from_to
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.conditions_97d4
import one.zerosixteen.stackconnect.core.resources.parameters
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_choose_another
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_failed_loaded
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_failed_retry
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_failed_title
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_from
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_note
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_same_message
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_same_title
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_title
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_to
import one.zerosixteen.stackconnect.core.resources.remote_config_groups
import one.zerosixteen.stackconnect.core.resources.remote_config_history_current
import one.zerosixteen.stackconnect.core.resources.remote_config_history_expired_message
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigValueRoute
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import one.zerosixteen.stackconnect.feature.firebase.config.summary
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ComparisonActions(
    val onOpen: (String) -> Unit = {},
    val onFilter: (RemoteConfigChangeFilter) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onJsonDiff: () -> Unit = {},
    val onChooseAnother: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** The differences, beside the one that is open when the window is wide. */
@Composable
internal fun ComparisonPanes(accountId: String, projectId: String, from: String, to: String, navigator: Navigator) {
    val viewModel = koinViewModel<ComparisonViewModel> { parametersOf(accountId, projectId, from, to) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isPicking by rememberSaveable { mutableStateOf(false) }

    fun openValue(key: ValueKey) {
        viewModel.tap(AnalyticsButton.OPEN_VALUE)
        navigator.open(RemoteConfigValueRoute(accountId, projectId, state.from, state.to, key.parameter, key.condition))
    }
    FeatureScreen(viewModel, snackbar) {
        val failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::retry)
        StackListDetail(
            list = { selected, onOpen ->
                ComparisonScreen(
                    state,
                    ComparisonActions(
                        onOpen,
                        viewModel::pick,
                        viewModel::search,
                        {
                            viewModel.tap(AnalyticsButton.VIEW_JSONDIFF)
                            navigator.open(RemoteConfigValueRoute(accountId, projectId, state.from, state.to))
                        },
                        { isPicking = true },
                        failure,
                    ),
                    snackbar,
                    selected = selected,
                )
            },
            detail = { key, onBack ->
                TrackedScreen(AnalyticsScreen.REMOTE_CONFIG_CHANGE_DETAIL) { ChangeDetailScreen(state, key, ::openValue, onBack) }
            },
        )
        val loaded = state.failedSide?.loaded
        if (isPicking && loaded != null) {
            ScreenScope {
                VersionPicker(accountId, projectId, loaded, {
                    isPicking = false
                    viewModel.replaceFailed(it)
                }, { isPicking = false })
            }
        }
    }
}

/** @param selected the change open in the pane beside the list. */
@Composable
internal fun ComparisonScreen(
    state: ComparisonState,
    actions: ComparisonActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selected: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(stringResource(Res.string.remote_config_compare_title), onBack = actions.failure.onBack, scrollBehavior = it)
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    val failure = state.load.blocking(hasContent = state.changes != null)
    when {
        failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
        state.failedSide != null -> FailedSideView(state.failedSide, actions, Modifier.padding(padding))
        state.changes == null -> StackSkeletonRows(Modifier.padding(padding))
        else -> Differences(state, state.changes, actions, padding, selected)
    }
}

@Composable
private fun FailedSideView(failed: FailedSide, actions: ComparisonActions, modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.remote_config_compare_failed_title, failed.number),
    modifier,
    "${failed.reason.asString()} ${stringResource(Res.string.remote_config_compare_failed_loaded, failed.loaded)}",
    StackIcons.Error,
    // Google dropped it: trying again does not help.
    if (failed.isExpired) null else stringResource(Res.string.remote_config_compare_failed_retry, failed.number),
    if (failed.isExpired) null else actions.failure.onRetry,
    extra = {
        StackButton(
            stringResource(Res.string.remote_config_compare_choose_another),
            actions.onChooseAnother,
            emphasis = ButtonEmphasis.TEXT,
        )
    },
)

@Composable
private fun Differences(
    state: ComparisonState,
    changes: ShownChanges,
    actions: ComparisonActions,
    padding: PaddingValues,
    selected: String?,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    item(key = "versions") { Sides(state) }
    item(key = "note") { StackSectionFooter(stringResource(Res.string.remote_config_compare_note)) }
    if (changes.isSame) {
        item(key = "same") {
            StackEmptyState(
                stringResource(Res.string.remote_config_compare_same_title),
                message = stringResource(Res.string.remote_config_compare_same_message),
                icon = StackIcons.CheckCircle,
            )
        }
        return@LazyColumn
    }
    if (changes.isSearchable) item(key = "search") { ChangeSearch(changes.filters, state.filter, actions.onFilter, actions.onSearch) }
    item(key = "count") {
        val count = changeCount(changes.parameterCount, changes.conditionCount, changes.groupCount)
        if (count.isNotEmpty()) StackSectionHeader(count)
    }
    if (changes.hasUnknown) item(key = "unknown") { UnknownChange(actions.onJsonDiff) }
    if (changes.cards.all.isEmpty() && !changes.hasUnknown) item(key = "nothing") { StackNoResults("") }
    rows(Res.string.conditions_97d4, changes.cards.conditions, selected, actions.onOpen)
    rows(Res.string.parameters, changes.cards.parameters, selected, actions.onOpen)
    rows(Res.string.remote_config_groups, changes.cards.groups, selected, actions.onOpen)
}

private fun LazyListScope.rows(title: StringResource, cards: List<ChangeCard>, selected: String?, onOpen: (String) -> Unit) {
    if (cards.isEmpty()) return
    item(key = title.key, contentType = "header") { StackSectionHeader(stringResource(title)) }
    stackGroup(cards, key = ChangeCard::key) { card, position ->
        StackListRow(
            card.title.asString(),
            subtitle = card.summary.asString().ifEmpty { null },
            trailing = { ChangeBadge(card.kind) },
            onClick = { onOpen(card.key) },
            isSelected = selected?.let { it == card.key },
            position = position,
        )
    }
}

@Composable
private fun Sides(state: ComparisonState) = Row(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    SideOfComparison(stringResource(Res.string.remote_config_compare_from), state.from, state.fromVersion, Modifier.weight(1f))
    StackIcon(StackIcons.ArrowForward, contentDescription = null)
    SideOfComparison(stringResource(Res.string.remote_config_compare_to), state.to, state.toVersion, Modifier.weight(1f))
}

@Composable
private fun SideOfComparison(label: String, number: String, version: VersionItem?, modifier: Modifier) =
    Column(modifier.semantics(mergeDescendants = true) { }) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Text("#$number", style = MaterialTheme.typography.titleLarge)
        if (version != null) {
            val date = version.time?.let { UiText.Plain(it.asDate()) }
            val current = UiText.of(Res.string.remote_config_history_current)
            Text(
                (if (version.isCurrent) joined(current, date) else joined(date, version.author)).asString(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

/** @param onBack `null` in the pane beside the list. */
@Composable
internal fun ChangeDetailScreen(
    state: ComparisonState,
    key: String,
    onOpenValue: (ValueKey) -> Unit,
    onBack: (() -> Unit)?,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.android_rc_from_to, "#${state.from}", "#${state.to}"),
            onBack = onBack,
            scrollBehavior = it,
        )
    },
) { padding ->
    val card = state.changes
        ?.cards
        ?.all
        ?.firstOrNull { it.key == key }
    if (card == null) {
        StackNothingSelected(Modifier.padding(padding))
    } else {
        StackFormColumn(padding) { ChangeCardView(card, onOpenValue) }
    }
}

@Composable
private fun PreviewComparison(state: ComparisonState) =
    PreviewTheme { ComparisonScreen(state, ComparisonActions(), rememberStackSnackbarState()) }

private val previewComparison = ComparisonState(
    "44",
    "47",
    LoadState(isSyncing = false),
    previewVersion("44", "Monthly paywall first"),
    previewVersion("47", null, isCurrent = true),
)

@StackScreenPreview
@Composable
private fun DifferencesPreview() = PreviewComparison(
    previewComparison.copy(
        changes = ShownChanges("44", isSame = false, hasUnknown = false, previewCards, 1, 1, 0, isSearchable = false, emptyList()),
    ),
)

@StackScreenPreview
@Composable
private fun FailedSidePreview() = PreviewComparison(
    previewComparison.copy(
        failedSide = FailedSide("44", "47", UiText.of(Res.string.remote_config_history_expired_message), isExpired = true),
    ),
)
