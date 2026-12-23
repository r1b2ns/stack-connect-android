package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.ktor.client.request.parameter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorDot
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_parameter_gone
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.data_type
import one.zerosixteen.stackconnect.core.resources.default_value
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.remote_config_field_group
import one.zerosixteen.stackconnect.core.resources.remote_config_field_value_for
import one.zerosixteen.stackconnect.core.resources.remote_config_history_conditions_in_order
import one.zerosixteen.stackconnect.core.resources.remote_config_history_contents_note
import one.zerosixteen.stackconnect.core.resources.remote_config_history_contents_title
import one.zerosixteen.stackconnect.core.resources.remote_config_history_empty_contents
import one.zerosixteen.stackconnect.core.resources.remote_config_history_read_only
import one.zerosixteen.stackconnect.core.resources.remote_config_history_search_changes
import one.zerosixteen.stackconnect.core.resources.remote_config_no_group
import one.zerosixteen.stackconnect.core.resources.remote_config_value_view_full
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigValueRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigVersionParameterRoute
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import one.zerosixteen.stackconnect.feature.firebase.config.ValueTypeTile
import one.zerosixteen.stackconnect.feature.firebase.config.summary
import one.zerosixteen.stackconnect.feature.firebase.config.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ContentsActions(
    val onOpenParameter: (String) -> Unit = {},
    val onOpenValue: (ValueKey) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onReloadList: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param parameter `null` for everything the version has. */
@Composable
internal fun VersionContents(accountId: String, projectId: String, number: String, parameter: String?, navigator: Navigator) {
    val viewModel = koinViewModel<ContentsViewModel> { parametersOf(accountId, projectId, number, parameter) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val actions = ContentsActions(
        { navigator.open(RemoteConfigVersionParameterRoute(accountId, projectId, number, it)) },
        {
            viewModel.tap(AnalyticsButton.OPEN_VALUE)
            navigator.open(RemoteConfigValueRoute(accountId, projectId, null, number, it.parameter, it.condition))
        },
        viewModel::search,
        {
            viewModel.reloadList()
            navigator.back()
        },
        failureActions(viewModel, accountId, navigator, onRetry = viewModel::retry),
    )
    FeatureScreen(viewModel, snackbar) {
        if (parameter == null) ContentsScreen(state, actions, snackbar) else ContentsParameterScreen(parameter, state, actions, snackbar)
    }
}

@Composable
private fun ContentsScaffold(
    title: String,
    state: ContentsState,
    actions: ContentsActions,
    snackbar: StackSnackbarState,
    modifier: Modifier,
    content: @Composable (ContentsModel, PaddingValues) -> Unit,
) = StackScaffold(
    topBar = { StackTopAppBar(title, onBack = actions.failure.onBack, scrollBehavior = it) },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    val failure = state.load.blocking(hasContent = state.contents != null)
    when {
        state.isExpired -> Expired(state.number, actions.onReloadList, Modifier.padding(padding))
        failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
        state.contents == null -> StackSkeletonRows(Modifier.padding(padding))
        else -> content(state.contents, padding)
    }
}

@Composable
internal fun ContentsScreen(state: ContentsState, actions: ContentsActions, snackbar: StackSnackbarState, modifier: Modifier = Modifier) =
    ContentsScaffold(
        stringResource(Res.string.remote_config_history_contents_title, state.number),
        state,
        actions,
        snackbar,
        modifier,
    ) { contents, padding ->
        if (state.isEmpty) {
            StackEmptyState(
                stringResource(Res.string.remote_config_history_empty_contents),
                Modifier.padding(padding),
                icon = StackIcons.Tune,
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "note") {
                    StackSectionFooter(
                        contents.time?.let { stringResource(Res.string.remote_config_history_contents_note, it.asDate()) }
                            ?: stringResource(Res.string.remote_config_history_read_only),
                    )
                }
                item(key = "search") { ContentsSearch(actions.onSearch) }
                if (contents.isEmpty) item(key = "nothing") { StackNoResults("") }
                contents(contents, actions.onOpenParameter)
            }
        }
    }

@Composable
private fun ContentsSearch(onSearch: (String) -> Unit) {
    val query = rememberTextFieldState()
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.drop(1).collect { onSearch(it.trim()) } }
    FilterField(query, stringResource(Res.string.remote_config_history_search_changes), Modifier.padding(horizontal = screenMargin()))
}

/** The conditions in their order and the parameters by group. */
internal fun LazyListScope.contents(contents: ContentsModel, onOpenParameter: (String) -> Unit) {
    if (contents.conditions.isNotEmpty()) {
        header("conditions") { stringResource(Res.string.remote_config_history_conditions_in_order) }
        stackGroup(contents.conditions, key = { "condition.${it.name}" }) { condition, position ->
            StackListRow(
                "${condition.priority} · ${condition.name}",
                subtitle = condition.expression,
                leading = { StackColorDot(condition.color) },
                position = position,
            )
        }
    }
    contents.groups.forEach { group ->
        header("group.${group.name}") { group.name ?: stringResource(Res.string.remote_config_no_group) }
        stackGroup(group.parameters, key = { "parameter.${it.info.name}" }) { row, position ->
            StackListRow(
                row.info.name,
                subtitle = row.summary.asString(),
                leading = { ValueTypeTile(row.info.valueType) },
                onClick = { onOpenParameter(row.info.name) },
                position = position,
            )
        }
        group.description?.let { item(key = "footer.${group.name}") { StackSectionFooter(it) } }
    }
}

private fun LazyListScope.header(key: String, title: @Composable () -> String) =
    stickyHeader(key = key, contentType = "header") { Surface(Modifier.fillMaxWidth()) { StackSectionHeader(title()) } }

/** A parameter as one version has it. Nothing can be changed here. */
@Composable
internal fun ContentsParameterScreen(
    name: String,
    state: ContentsState,
    actions: ContentsActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = ContentsScaffold(name, state, actions, snackbar, modifier) { _, padding ->
    val info = state.parameter
    if (info == null) {
        StackEmptyState(stringResource(Res.string.android_rc_parameter_gone), Modifier.padding(padding), icon = StackIcons.Tune)
    } else {
        StackFormColumn(padding) {
            val facts = listOfNotNull(
                stringResource(Res.string.data_type) to info.valueType.title.asString(),
                stringResource(Res.string.remote_config_field_group) to (info.group ?: stringResource(Res.string.remote_config_no_group)),
                info.description?.ifBlank { null }?.let { stringResource(Res.string.description) to it },
            )
            StackCardSection(footer = stringResource(Res.string.remote_config_history_read_only)) {
                facts.forEachIndexed { index, (title, value) ->
                    StackListRow(title, subtitle = value, position = RowPosition(index, facts.size))
                }
            }
            FullValue(stringResource(Res.string.default_value), info.defaultValue) { actions.onOpenValue(ValueKey(info.name)) }
            info.conditionalValues.forEach { (condition, value) ->
                FullValue(stringResource(Res.string.remote_config_field_value_for, condition), value) {
                    actions.onOpenValue(ValueKey(info.name, condition))
                }
            }
        }
    }
}

@Composable
private fun FullValue(title: String, value: RemoteConfigValueInfo?, onOpen: () -> Unit) = StackCardSection(title = title) {
    val text = (value?.content as? RemoteConfigValueContent.Text)?.value?.ifEmpty { null }
    if (text == null) {
        Text(value?.content.fullText.asString(), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyLarge)
    } else {
        StackCodeBlock(text, maxLines = SHORT_VALUE)
        if (text.length > LONG_VALUE || text.count { it == '\n' } >= SHORT_VALUE) {
            StackButton(stringResource(Res.string.remote_config_value_view_full), onOpen, emphasis = ButtonEmphasis.TEXT)
        }
    }
}

private const val SHORT_VALUE = 8
private const val LONG_VALUE = 80

private val previewInfo = RemoteConfigParameterInfo(
    "welcome_message",
    group = null,
    RemoteConfigValueInfo(RemoteConfigValueContent.Text("Find your next trail")),
    mapOf("Brazil" to RemoteConfigValueInfo(RemoteConfigValueContent.Text("Encontre sua próxima trilha"))),
    "Headline on the Explore tab",
    RemoteConfigValueType.Text,
)

private val previewContents = ContentsState(
    "47",
    LoadState(isSyncing = false),
    ContentsModel(
        time = null,
        listOf(ContentsCondition(1, "Brazil", "device.country in ['BR']", TileColors.green)),
        listOf(ContentsSection(null, null, listOf(ContentsRow(previewInfo, UiText.Plain("Find your next trail"))))),
    ),
    parameter = previewInfo,
)

@StackScreenPreview
@Composable
private fun ContentsPreview() = PreviewTheme { ContentsScreen(previewContents, ContentsActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun ContentsParameterPreview() = PreviewTheme {
    ContentsParameterScreen("welcome_message", previewContents, ContentsActions(), rememberStackSnackbarState())
}
