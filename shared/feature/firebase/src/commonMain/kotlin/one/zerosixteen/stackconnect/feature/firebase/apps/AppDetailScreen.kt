package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSaver
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSharing
import one.zerosixteen.stackconnect.core.appstoreui.shareFolder
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRowButtons
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_firebase_app_gone
import one.zerosixteen.stackconnect.core.resources.android_firebase_saving
import one.zerosixteen.stackconnect.core.resources.app_id
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.configuration_file
import one.zerosixteen.stackconnect.core.resources.couldnt_load_the_configuration_file
import one.zerosixteen.stackconnect.core.resources.delete_app
import one.zerosixteen.stackconnect.core.resources.display_name
import one.zerosixteen.stackconnect.core.resources.identifier
import one.zerosixteen.stackconnect.core.resources.information
import one.zerosixteen.stackconnect.core.resources.loading_config
import one.zerosixteen.stackconnect.core.resources.nickname
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.the_app_will_be_removed_from_this
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import one.zerosixteen.stackconnect.feature.firebase.common.icon
import one.zerosixteen.stackconnect.feature.firebase.common.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.io.File

@Composable
internal fun AppDetail(accountId: String, projectId: String, appId: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<AppDetailViewModel> { parametersOf(accountId, projectId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberCopy()
    val scope = rememberCoroutineScope()
    val mime = if (state.app?.platform == FirebaseAppPlatform.IOS) "application/x-plist" else "application/json"
    val share = rememberFileSharing(mime)
    val save = rememberFileSaver(mime, viewModel::tellSaved)
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onBack?.invoke() }

    fun export(target: (File) -> Unit) {
        scope.launch { viewModel.exportConfig(File(shareFolder(), "firebase"))?.let(target) }
    }
    FeatureScreen(viewModel, snackbar) {
        AppDetailScreen(
            state,
            AppDetailActions(
                onCopy = copy,
                onShareConfig = share?.let { { export(it) } },
                onSaveConfig = { export(save) },
                onRetryConfig = viewModel::retryConfig,
                onRename = viewModel::startRenaming,
                onSaveName = viewModel::rename,
                onStopRenaming = viewModel::stopRenaming,
                onAskDelete = { viewModel.tap(AnalyticsButton.DELETE) },
                onDelete = viewModel::delete,
                failure = failureActions(viewModel, accountId, navigator, onBack, viewModel::retry),
            ),
            snackbar,
            isWriting = isWriting,
        )
    }
}

internal class AppDetailActions(
    val onCopy: (String) -> Unit = {},
    /** `null` where the system has no share sheet. */
    val onShareConfig: (() -> Unit)? = {},
    val onSaveConfig: () -> Unit = {},
    val onRetryConfig: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onSaveName: (String) -> Unit = {},
    val onStopRenaming: () -> Unit = {},
    val onAskDelete: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

@Composable
internal fun AppDetailScreen(
    state: AppDetailState,
    actions: AppDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isWriting: Boolean = false,
) {
    StackScaffold(
        topBar = { StackTopAppBar(state.app?.displayName.orEmpty(), onBack = actions.failure.onBack, scrollBehavior = it) },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.android_firebase_saving).takeIf { isWriting },
    ) { padding ->
        val failure = state.load.blocking(hasContent = state.app != null)
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.app != null -> AppContent(state.app, state.config, actions, padding)

            state.isGone || state.isDeleted -> StackEmptyState(
                stringResource(Res.string.android_firebase_app_gone),
                Modifier.padding(padding),
                icon = StackIcons.AppsFilled,
            )

            else -> StackLoading(Modifier.padding(padding))
        }
    }
    if (state.isRenaming && state.app != null) {
        StackNameDialog(
            stringResource(Res.string.nickname),
            stringResource(Res.string.nickname),
            state.app.displayName,
            actions.onSaveName,
            actions.onStopRenaming,
        )
    }
}

@Composable
private fun AppContent(app: FirebaseAppModel, config: ConfigFile, actions: AppDetailActions, padding: PaddingValues) {
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            .padding(bottom = Spacing.xl),
    ) {
        val rows = if (app.identifier == null) 2 else 3
        StackSectionHeader(stringResource(Res.string.information))
        StackListRow(
            stringResource(Res.string.platform),
            subtitle = app.platform.title.asString(),
            leading = { StackIcon(app.platform.icon, contentDescription = null) },
            position = RowPosition(0, rows),
        )
        app.identifier?.let {
            StackCopyableRow(stringResource(Res.string.identifier), it, { actions.onCopy(it) }, position = RowPosition(1, rows))
        }
        StackCopyableRow(
            stringResource(Res.string.app_id),
            app.appId,
            { actions.onCopy(app.appId) },
            isMonospaced = true,
            position = RowPosition(rows - 1, rows),
        )
        StackSectionHeader(stringResource(Res.string.display_name))
        StackListRow(
            stringResource(Res.string.nickname),
            subtitle = app.displayName,
            trailing = { StackIcon(StackIcons.Edit, contentDescription = null) },
            onClick = actions.onRename,
            position = RowPosition(0, 1),
        )
        StackSectionHeader(stringResource(Res.string.configuration_file))
        ConfigRow(config, actions)
        StackListRow(
            stringResource(Res.string.delete_app),
            Modifier.padding(top = Spacing.xl),
            leading = { StackIcon(StackIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = {
                actions.onAskDelete()
                isDeleting = true
            },
            position = RowPosition(0, 1),
        )
        StackSectionFooter(stringResource(Res.string.the_app_will_be_removed_from_this))
    }
    if (isDeleting) {
        DeleteAppDialog(app.displayName, onDelete = {
            isDeleting = false
            actions.onDelete()
        }, onDismiss = { isDeleting = false })
    }
}

@Composable
private fun ConfigRow(config: ConfigFile, actions: AppDetailActions) = when (config) {
    ConfigFile.Loading -> {
        val label = stringResource(Res.string.loading_config)
        StackListRow(label, leading = { StackProgress(label) }, position = RowPosition(0, 1))
    }

    ConfigFile.Failed -> {
        StackInlineError(
            stringResource(Res.string.couldnt_load_the_configuration_file),
            Modifier.padding(horizontal = screenMargin()),
            onRetry = actions.onRetryConfig,
        )
    }

    is ConfigFile.Ready -> {
        StackListRow(
            config.name,
            leading = { StackIcon(StackIcons.DescriptionFilled, contentDescription = null) },
            trailing = {
                StackRowButtons {
                    actions.onShareConfig?.let { StackIconButton(StackIcons.Share, stringResource(Res.string.share), it) }
                    StackIconButton(StackIcons.Save, stringResource(Res.string.save), actions.onSaveConfig)
                }
            },
            position = RowPosition(0, 1),
        )
    }
}

@Composable
private fun PreviewApp(config: ConfigFile, isRenaming: Boolean = false) = PreviewTheme {
    val state = AppDetailState(LoadState(isSyncing = false), previewApps[1], config, isRenaming)
    AppDetailScreen(state, AppDetailActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun AppDetailPreview() = PreviewApp(ConfigFile.Ready("google-services.json"))

@StackScreenPreview
@Composable
private fun AppConfigFailedPreview() = PreviewApp(ConfigFile.Failed)

@StackScreenPreview
@Composable
private fun RenameAppPreview() = PreviewApp(ConfigFile.Loading, isRenaming = true)
