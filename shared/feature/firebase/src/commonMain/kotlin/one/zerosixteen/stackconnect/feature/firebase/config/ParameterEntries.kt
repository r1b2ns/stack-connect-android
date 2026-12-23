package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.StackDiscardDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.new_parameter
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigConditionsRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigHistoryRoute
import one.zerosixteen.stackconnect.feature.firebase.RemoteConfigParameterRoute
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Whether the form beside the list has something to lose. */
@Stable
internal class FormGuard {
    var hasChanges: Boolean by mutableStateOf(false)
}

/** The parameters of a project, beside the one that is open when the window is wide. */
@Composable
internal fun ParameterListPanes(accountId: String, projectId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        val guard = remember { FormGuard() }
        StackListDetail(
            list = {
                selected,
                onOpen,
                ->
                GuardedList(guard, selected, onOpen) { ParameterList(accountId, projectId, navigator, it, selected) }
            },
            detail = { name, onBack ->
                key(name) { ScreenScope { ParameterDetail(accountId, projectId, name, navigator, onBack, guard) } }
            },
        )
    } else {
        ParameterList(accountId, projectId, navigator, { navigator.open(RemoteConfigParameterRoute(accountId, projectId, it)) })
    }
}

/** Asks before another parameter takes the place of one with changes. */
@Composable
private fun GuardedList(
    guard: FormGuard,
    selected: String?,
    onOpen: (String) -> Unit,
    list: @Composable (onOpen: (String) -> Unit) -> Unit,
) {
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    list { name -> if (guard.hasChanges && name != selected) wanted = name else onOpen(name) }
    wanted?.let { name ->
        StackDiscardDialog(onDiscard = {
            wanted = null
            guard.hasChanges = false
            onOpen(name)
        }, onKeepEditing = { wanted = null })
    }
}

@Composable
private fun ParameterList(
    accountId: String,
    projectId: String,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selectedName: String? = null,
) {
    val viewModel = koinViewModel<ParameterListViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    FeatureScreen(viewModel, snackbar) {
        ParameterListScreen(
            state,
            ParameterListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.PARAMETER)
                    onOpen(it)
                },
                onAdd = {
                    viewModel.tap(AnalyticsButton.ADD)
                    isAdding = true
                },
                onConditions = { navigator.open(RemoteConfigConditionsRoute(accountId, projectId)) },
                onHistory = { navigator.open(RemoteConfigHistoryRoute(accountId, projectId)) },
                onDelete = viewModel::delete,
                onRefresh = viewModel::refresh,
                onPublish = viewModel::publish,
                onDiscard = viewModel::discard,
                onKeepEditing = { viewModel.tap(AnalyticsButton.KEEP_EDITING) },
                onLoadLatest = viewModel::loadLatest,
                onCloseIssue = viewModel::closeIssue,
                failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::retry),
            ),
            snackbar,
            isPublishing,
            selectedName = selectedName,
        )
    }
    if (isAdding) ScreenScope { NewParameter(accountId, projectId) { isAdding = false } }
}

@Composable
internal fun ParameterDetail(
    accountId: String,
    projectId: String,
    name: String,
    navigator: Navigator,
    onBack: (() -> Unit)?,
    guard: FormGuard? = null,
) {
    val viewModel = koinViewModel<ParameterViewModel> { parametersOf(accountId, projectId, name) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsForm(viewModel, state.form, ParameterForm.texts)
    val snackbar = rememberStackSnackbarState()
    val hasChanges = state.form?.hasChanges == true
    LaunchedEffect(hasChanges) { guard?.hasChanges = hasChanges }
    LaunchedEffect(state.isDone) { if (state.isDone) onBack?.invoke() ?: viewModel.stay() }
    val close = onBack?.let {
        rememberGuardedClose(hasChanges) {
            viewModel.tap(AnalyticsButton.CANCEL)
            it()
        }
    }
    FeatureScreen(viewModel, snackbar) {
        ParameterScreen(
            state,
            ParameterActions(
                viewModel::save,
                viewModel::delete,
                viewModel::addValue,
                viewModel::removeValue,
                viewModel::tap,
                failureActions(viewModel, accountId, navigator, onBack, viewModel::retry),
            ),
            snackbar,
            close,
        )
    }
}

/** Made from the list, so it is a form over it. */
@Composable
private fun NewParameter(accountId: String, projectId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<ParameterViewModel> { parametersOf(accountId, projectId, null) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsForm(viewModel, state.form, ParameterForm.texts)
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    FeatureScreen(viewModel, snackbar) {
        StackFormDialog(
            stringResource(Res.string.new_parameter),
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose()
            },
            confirmText = stringResource(Res.string.create),
            onConfirm = viewModel::save,
            hasChanges = state.form?.hasChanges == true && !state.isDone,
            snackbar = snackbar,
        ) { padding ->
            state.form?.let { ParameterFields(it, emptyList(), ParameterActions(), padding) } ?: StackLoading(Modifier.padding(padding))
        }
    }
}
