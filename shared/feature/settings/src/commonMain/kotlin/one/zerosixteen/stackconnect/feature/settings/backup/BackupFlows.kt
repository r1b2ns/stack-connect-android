package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.files.rememberFilePicker
import one.zerosixteen.stackconnect.core.files.rememberFileSaver
import one.zerosixteen.stackconnect.core.files.rememberFileSharing
import one.zerosixteen.stackconnect.core.files.rememberStoreOpener
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.BackupFollowUp
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.android_backup_not_saved
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.choose
import one.zerosixteen.stackconnect.core.resources.copied
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.export
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun BackupExportFlow(navigator: Navigator) {
    val viewModel = koinViewModel<BackupExportViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val scope = rememberCoroutineScope()
    val copied = stringResource(Res.string.copied)
    val notSaved = stringResource(Res.string.android_backup_not_saved)

    fun say(message: String) {
        scope.launch { snackbar.show(message) }
    }

    fun close() {
        if (viewModel.finish()) navigator.back()
    }
    val save = rememberFileSaver { if (it) viewModel.onSaved() else say(notSaved) }
    val share = rememberFileSharing()
    ProtectedWindow()
    StackBackHandler(isEnabled = state.done != null, onBack = ::close)
    TrackedScreen(AnalyticsScreen.BACKUP_EXPORT) {
        BackupExportScreen(
            state,
            viewModel.fields,
            viewModel.canExport(state),
            BackupExportActions(
                onBack = ::close,
                onToggleAccount = viewModel::toggleAccount,
                onSelectAll = viewModel::selectAllAccounts,
                onToggleData = viewModel::toggleData,
                onProtect = viewModel::setProtected,
                onToggleReveal = { viewModel.tap(AnalyticsButton.TOGGLE_PASSWORD_VISIBILITY) },
                onGenerate = viewModel::generatePassword,
                onCopy = { if (viewModel.copyPassword()) say(copied) },
                onExport = viewModel::export,
                onSave = {
                    viewModel.tap(AnalyticsButton.SAVE)
                    state.done?.let { save(it.file) }
                },
                onShare = share?.let {
                    {
                        viewModel.tap(AnalyticsButton.SHARE)
                        scope.launch { state.done?.let { done -> if (share(done.file)) viewModel.onShared() else say(notSaved) } }
                    }
                },
                onDone = {
                    viewModel.tap(AnalyticsButton.DONE)
                    close()
                },
                dialogs = BackupExportDialogActions(
                    onExportWithoutMissing = viewModel::exportWithoutMissing,
                    onReconnect = {
                        viewModel.tap(AnalyticsButton.RECONNECT_ACCOUNT)
                        viewModel.closeDialog()
                        navigator.open(AccountRoute(it))
                    },
                    onRetry = viewModel::retry,
                    onCancel = viewModel::cancel,
                    onLeave = {
                        viewModel.closeDialog()
                        navigator.back()
                    },
                    onStay = viewModel::closeDialog,
                ),
            ),
            snackbar,
        )
    }
    state.run?.let { BackupExportRunning(state, it) }
}

/** Covers the app from the file to the result. The wizard of an account opens over it and comes back to it. */
@Composable
internal fun BackupImportFlow(source: BackupSource, navigator: Navigator) {
    val viewModel = koinViewModel<BackupImportViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val koin = getKoin()
    val followUps = remember { koin.getAll<BackupFollowUp>() }
    val openStore = rememberStoreOpener()
    val pick = rememberFilePicker(viewModel::onPickCancelled, viewModel::onFileChosen)
    val connectSource = if (source == BackupSource.ONBOARDING) ConnectSource.ONBOARDING else ConnectSource.SETTINGS

    fun chooseFile() {
        val button =
            if (state.phase == BackupImportPhase.PICK) AnalyticsButton.CHOOSE_BACKUP_FILE else AnalyticsButton.ANOTHER_BACKUP_FILE
        viewModel.tap(button)
        viewModel.closeDialog()
        pick()
    }

    fun cancel(then: () -> Unit) {
        viewModel.tap(AnalyticsButton.CANCEL)
        then()
    }
    StackCover(onBack = {}) {
        BackupImportScreen(
            state,
            viewModel.password,
            BackupImportActions(
                onClose = { cancel(navigator::back) },
                onChooseFile = ::chooseFile,
                onOpen = viewModel::openWithPassword,
                onBackToPick = { cancel(viewModel::backToPick) },
                onForgotPassword = viewModel::askForgotPassword,
                onToggleReveal = { viewModel.tap(AnalyticsButton.TOGGLE_PASSWORD_VISIBILITY) },
                preview = BackupPreviewActions(
                    onBack = viewModel::backToPick,
                    onToggleAccount = viewModel::toggleAccount,
                    onSelectAll = viewModel::selectAllAccounts,
                    onChoose = viewModel::choose,
                    onToggleData = viewModel::toggleData,
                    onImport = viewModel::import,
                ),
                result = BackupResultActions(
                    onFix = {
                        val isSignIn = it.reason == AccountToFix.Reason.SIGN_IN
                        viewModel.tap(
                            if (isSignIn) AnalyticsButton.SIGN_IN_AGAIN else AnalyticsButton.RECONNECT_ACCOUNT,
                            AnalyticsScreen.BACKUP_IMPORT_RESULT,
                        )
                        navigator.open(ConnectAccountRoute.reconnect(it.account.id, connectSource))
                    },
                    onRetry = viewModel::retry,
                    onBackToSelection = viewModel::backToSelection,
                    onDone = {
                        viewModel.tap(AnalyticsButton.DONE, AnalyticsScreen.BACKUP_IMPORT_RESULT)
                        navigator.back()
                    },
                ),
                dialogs = BackupImportDialogActions(
                    onImportAccount = {
                        viewModel.handOverAccountFile()
                        navigator.open(ConnectAccountRoute.importFile(connectSource))
                    },
                    onConnectManually = {
                        viewModel.tap(AnalyticsButton.CONNECT_ACCOUNTS_MANUALLY)
                        viewModel.closeDialog()
                        navigator.open(ConnectAccountRoute.choose(connectSource))
                    },
                    onOpenStore = {
                        viewModel.tap(AnalyticsButton.OPEN_APP_STORE)
                        viewModel.closeDialog()
                        openStore()
                    },
                    onClose = {
                        viewModel.tap(AnalyticsButton.CANCEL)
                        viewModel.closeDialog()
                    },
                ),
            ),
            followUps,
        )
    }
}
