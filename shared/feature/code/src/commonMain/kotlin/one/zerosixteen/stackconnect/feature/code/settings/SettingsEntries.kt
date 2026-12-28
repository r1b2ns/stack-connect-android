package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RepositoryPushSettingsRoute
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.diff.change
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun RepositorySettings(target: RepositoryRef, navigator: Navigator) {
    val viewModel = koinViewModel<SettingsViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val updateToken = {
        viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
        navigator.updateToken(target.accountId)
    }
    val openOnHost = {
        viewModel.tap(AnalyticsButton.OPEN_REPOSITORY_SETTINGS_ON_WEB)
        state.webUrl?.let(browser::openUri)
        Unit
    }
    CodeScreen(viewModel, snackbar, navigator) {
        SettingsScreen(
            state,
            SettingsActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onRetry = {
                    viewModel.tap(AnalyticsButton.TRY_AGAIN)
                    val _ = viewModel.load()
                },
                onUpdateToken = updateToken,
                onAskForAccess = { state.repositoryUrl?.let(browser::openUri) },
                onOpenPush = {
                    viewModel.tap(AnalyticsButton.REPOSITORY_PUSH)
                    navigator.open(RepositoryPushSettingsRoute(target.accountId, target.id))
                }.takeIf { LocalHasPush.current },
                onOpenEditor = viewModel::open,
                onChange = viewModel::change,
                onShowPolicies = viewModel::showPolicies,
                onRetryPolicies = viewModel::retryPolicies,
                onChangePolicies = viewModel::changePolicies,
                onImport = viewModel::import,
                onStopImporting = viewModel::stopImporting,
                onOpenOnHost = openOnHost,
                onOpenRulesets = {
                    viewModel.tap(AnalyticsButton.OPEN_REPOSITORY_SETTINGS_ON_WEB)
                    state.rulesetsUrl?.let(browser::openUri)
                },
            ),
            snackbar,
        )
        state.editor?.let { editor ->
            TrackedScreen(AnalyticsScreen.CODE_REPOSITORY_SETTINGS_SHEET) {
                SettingsEditorDialog(
                    editor,
                    state,
                    EditorActions(
                        onEdit = viewModel::edit,
                        onSave = viewModel::saveEditor,
                        onRemoveProtection = viewModel::removeProtection,
                        onRetry = viewModel::retryEditor,
                        onUpdateToken = updateToken,
                        onClose = viewModel::closeEditor,
                    ),
                )
            }
        }
    }
}
