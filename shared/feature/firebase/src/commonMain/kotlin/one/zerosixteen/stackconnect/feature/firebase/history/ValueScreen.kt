package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.request.parameter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeLines
import one.zerosixteen.stackconnect.core.designsystem.code.StackDiffLines
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoData
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_from_to
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_diff_only_changes
import one.zerosixteen.stackconnect.core.resources.code_diff_wrap_lines
import one.zerosixteen.stackconnect.core.resources.default_value
import one.zerosixteen.stackconnect.core.resources.remote_config_field_after
import one.zerosixteen.stackconnect.core.resources.remote_config_field_before
import one.zerosixteen.stackconnect.core.resources.remote_config_field_value_for
import one.zerosixteen.stackconnect.core.resources.remote_config_value_copy
import one.zerosixteen.stackconnect.core.resources.remote_config_value_copy_new
import one.zerosixteen.stackconnect.core.resources.remote_config_value_none
import one.zerosixteen.stackconnect.core.resources.remote_config_value_sorted_keys
import one.zerosixteen.stackconnect.core.resources.remote_config_value_template
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ValueActions(
    val onCopy: (String) -> Unit = {},
    val onToggle: (AnalyticsButton, Boolean) -> Unit = { _, _ -> },
    val failure: FailureActions = FailureActions(onBack = {}),
)

@Composable
internal fun ValueDetail(accountId: String, projectId: String, from: String?, to: String, key: ValueKey, navigator: Navigator) {
    val viewModel = koinViewModel<ValueViewModel> { parametersOf(accountId, projectId, from, to, key) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberCopy()
    FeatureScreen(viewModel, snackbar) {
        ValueScreen(
            state,
            ValueActions(
                {
                    copy(it)
                    viewModel.tellCopied()
                },
                viewModel::tellToggle,
                failureActions(viewModel, accountId, navigator, onRetry = viewModel::retry),
            ),
            snackbar,
        )
    }
}

@Composable
internal fun ValueScreen(state: ValueState, actions: ValueActions, snackbar: StackSnackbarState, modifier: Modifier = Modifier) {
    var wrapsLines by rememberSaveable { mutableStateOf(true) }
    var onlyChanges by rememberSaveable { mutableStateOf(false) }
    val failure = state.load.blocking(hasContent = state.after != null || state.before != null)
    val copied = state.after ?: state.before
    StackScaffold(
        fillsWidth = true,
        topBar = {
            val wrap = StackAction(stringResource(Res.string.code_diff_wrap_lines), isChecked = wrapsLines) {
                wrapsLines = !wrapsLines
                actions.onToggle(AnalyticsButton.WRAP_LINES, wrapsLines)
            }
            val changes = StackAction(stringResource(Res.string.code_diff_only_changes), isChecked = onlyChanges) {
                onlyChanges = !onlyChanges
                actions.onToggle(AnalyticsButton.ONLY_CHANGES, onlyChanges)
            }
            val copy = StackAction(
                stringResource(if (state.from == null) Res.string.remote_config_value_copy else Res.string.remote_config_value_copy_new),
                StackIcons.ContentCopy,
                isEnabled = copied != null,
            ) { copied?.let { actions.onCopy(it.text) } }
            StackTopAppBar(
                state.key.title.asString(),
                subtitle = state.subtitle.asString(),
                onBack = actions.failure.onBack,
                actions = listOf(copy),
                menu = listOf(listOfNotNull(wrap, changes.takeIf { state.diff != null })),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            copied == null && state.load.isSyncing -> StackLoading(Modifier.padding(padding))

            copied == null -> StackNoData(Modifier.padding(padding), stringResource(Res.string.remote_config_value_none))

            state.diff != null -> StackDiffLines(
                state.diff,
                Modifier.fillMaxSize(),
                onlyChanges = onlyChanges,
                wrapsLines = wrapsLines,
                contentPadding = padding,
                header = { DiffHeader(state, state.diff) },
            )

            else -> Texts(state, wrapsLines, padding)
        }
    }
}

private val ValueKey.title: UiText
    get() = when {
        parameter == null -> UiText.of(Res.string.remote_config_value_template)
        condition != null -> UiText.of(Res.string.remote_config_field_value_for, condition)
        else -> UiText.of(Res.string.default_value)
    }

private val ValueState.subtitle: UiText
    get() {
        val versions = if (from == null) UiText.Plain("#$to") else UiText.of(Res.string.android_rc_from_to, "#$from", "#$to")
        return joined(key.parameter?.let(UiText::Plain), versions, UiText.Plain("JSON").takeIf { isJson && key.parameter != null })
    }

@Composable
private fun DiffHeader(state: ValueState, rows: DiffRows) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    StackLineCounts(rows.additions, rows.deletions)
    if (state.isJson) {
        Text(
            stringResource(Res.string.remote_config_value_sorted_keys),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** The texts one at a time, the new one first. */
@Composable
private fun Texts(state: ValueState, wrapsLines: Boolean, padding: PaddingValues) {
    var showsBefore by rememberSaveable { mutableStateOf(false) }
    val shown = (if (showsBefore) state.before else state.after) ?: state.after ?: state.before ?: return
    Column(Modifier.fillMaxSize().padding(padding)) {
        if (state.before != null && state.after != null) {
            val names = mapOf(
                true to stringResource(Res.string.remote_config_field_before),
                false to stringResource(Res.string.remote_config_field_after),
            )
            StackSegmentedChoice(
                listOf(true, false),
                showsBefore,
                names::getValue,
                { showsBefore = it },
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            )
        }
        StackCodeLines(shown.rows, Modifier.weight(1f).fillMaxWidth(), wrapsLines = wrapsLines)
    }
}

private const val PREVIEW_JSON = "{\n  \"contourInterval\": 10,\n  \"darkMode\": \"auto\"\n}"

@StackScreenPreview
@Composable
private fun ValuePreview() = PreviewTheme {
    ValueScreen(
        ValueState(
            ValueKey("map_style_config"),
            from = "46",
            to = "47",
            LoadState(isSyncing = false),
            isJson = true,
            before = ValueText("{}", DiffRows.ofText("{}")),
            after = ValueText(PREVIEW_JSON, DiffRows.ofText(PREVIEW_JSON)),
        ),
        ValueActions(),
        rememberStackSnackbarState(),
    )
}
