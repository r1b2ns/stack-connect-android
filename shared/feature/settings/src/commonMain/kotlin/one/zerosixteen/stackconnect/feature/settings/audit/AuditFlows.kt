package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.files.rememberFileSaver
import one.zerosixteen.stackconnect.core.files.rememberFileSharing
import one.zerosixteen.stackconnect.core.files.rememberTextCopier
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NetworkAuditRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.choose
import one.zerosixteen.stackconnect.core.resources.choose_an_event_to_see_what_was_sent_and
import one.zerosixteen.stackconnect.core.resources.copied_78f7
import one.zerosixteen.stackconnect.core.resources.export
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.list
import one.zerosixteen.stackconnect.core.resources.log_deleted
import one.zerosixteen.stackconnect.core.resources.masked
import one.zerosixteen.stackconnect.core.resources.no_event_selected
import one.zerosixteen.stackconnect.core.resources.preview
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.the_export_couldnt_be_prepared
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.settings.backup.label
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Serializable
internal data class AuditEventRoute(val id: String) : Route

@Serializable
internal data object AuditRetentionRoute : Route

@Serializable
internal data class RecordsExportRoute(val filter: String, val query: String) : Route

@Serializable
internal data class EventExportRoute(val id: String) : Route

internal fun NavGraphBuilder.auditScreens(navigator: Navigator) {
    composable<NetworkAuditRoute> { AuditPane(AuditFilter.ALL, navigator) }
    composable<AuditEventRoute> { EventPane(it.toRoute<AuditEventRoute>().id, navigator, navigator::back) }
    composable<AuditRetentionRoute> { Retention(navigator) }
    composable<RecordsExportRoute> { entry ->
        val route = entry.toRoute<RecordsExportRoute>()
        StackCover(navigator::back) { RecordsExport(ExportSource(AuditFilter.valueOf(route.filter), route.query), navigator) }
    }
    composable<EventExportRoute> { entry ->
        StackCover(navigator::back) { EventExport(entry.toRoute<EventExportRoute>().id, navigator) }
    }
}

/** The events, with one of them at the side when the window is wide. */
@Composable
internal fun AuditPane(filter: AuditFilter, navigator: Navigator) {
    val viewModel = koinViewModel<AuditViewModel> { parametersOf(filter) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (currentWidthClass() < WidthClass.EXPANDED) {
        AuditList(state, viewModel, navigator, { navigator.open(AuditEventRoute(it)) })
        return
    }
    val first = state.firstEventId
    StackListDetail(
        list = { selected, onOpen -> AuditList(state, viewModel, navigator, onOpen, isBesideEvent = true, selected ?: first) },
        detail = { id, onBack -> key(id) { EventPane(id, navigator, onBack) } },
        placeholder = {
            if (first == null) {
                StackEmptyState(
                    stringResource(Res.string.no_event_selected),
                    message = stringResource(Res.string.choose_an_event_to_see_what_was_sent_and),
                    icon = StackIcons.ListAlt,
                )
            } else {
                key(first) { EventPane(first, navigator, onBack = null) }
            }
        },
    )
}

@Composable
private fun AuditList(
    state: AuditState,
    viewModel: AuditViewModel,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    isBesideEvent: Boolean = false,
    selectedId: String? = null,
) {
    val snackbar = rememberStackSnackbarState()
    val copy = rememberAnnouncedCopy(snackbar)
    TrackedScreen(AnalyticsScreen.NETWORK_AUDIT) {
        AuditScreen(
            state,
            viewModel.query,
            AuditActions(
                onBack = navigator::back,
                onFilter = viewModel::setFilter,
                onRefresh = viewModel::refresh,
                onOpen = { onOpen(it.id) },
                onRetention = {
                    viewModel.tap(AnalyticsButton.NETWORK_AUDIT_RETENTION)
                    navigator.open(AuditRetentionRoute)
                },
                onExport = {
                    viewModel.tap(AnalyticsButton.NETWORK_AUDIT_EXPORT)
                    navigator.open(RecordsExportRoute(state.filter.name, viewModel.query.text.toString()))
                },
                onCopyHost = { copy(it, it) },
            ),
            snackbar,
            isBesideEvent,
            selectedId,
        )
    }
}

@Composable
private fun EventPane(id: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<EventViewModel>(key = "event-$id") { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberAnnouncedCopy(snackbar)
    ShowMessages(viewModel.events, snackbar)
    if (state.revealed != null) {
        ProtectedWindow()
        // What was revealed does not wait for the user to come back.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.hide() }
    }
    TrackedScreen(AnalyticsScreen.NETWORK_AUDIT_DETAIL) {
        EventScreen(
            state,
            EventActions(
                onBack,
                onReveal = viewModel::reveal,
                onHide = viewModel::hide,
                onCopy = copy,
                onCopySecret = viewModel::copySecret,
                onExport = {
                    viewModel.tapExport()
                    navigator.open(EventExportRoute(id))
                },
            ),
            snackbar,
        )
    }
}

@Composable
private fun Retention(navigator: Navigator) {
    val viewModel = koinViewModel<RetentionViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val deleted = stringResource(Res.string.log_deleted)
    LaunchedEffect(viewModel) { viewModel.deletions.collect { snackbar.show(deleted) } }
    TrackedScreen(AnalyticsScreen.NETWORK_AUDIT_RETENTION) {
        RetentionScreen(
            state,
            RetentionActions(
                navigator::back,
                viewModel::choose,
                viewModel::reduce,
                viewModel::setRecordsBodies,
                viewModel::askToDelete,
                viewModel::deleteAll,
                viewModel::cancel,
            ),
            snackbar,
        )
    }
}

@Composable
private fun RecordsExport(source: ExportSource, navigator: Navigator) {
    val viewModel = koinViewModel<RecordsExportViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberAnnouncedCopy(snackbar)
    val preview = stringResource(Res.string.masked, stringResource(Res.string.preview))
    val canShare = rememberDelivery(state.file, viewModel::onFileTaken, snackbar)
    TrackedScreen(AnalyticsScreen.NETWORK_AUDIT_EXPORT) {
        RecordsExportScreen(
            state,
            RecordsExportActions(
                onClose = navigator::back,
                onScope = viewModel::setScope,
                onFormat = viewModel::setFormat,
                onBodies = viewModel::setIncludesBodies,
                onCopyPreview = { copy(preview, state.preview) },
                onSave = { viewModel.export(isShared = false) },
                onShare = if (canShare) ({ viewModel.export(isShared = true) }) else null,
            ),
            snackbar,
        )
    }
}

@Composable
private fun EventExport(id: String, navigator: Navigator) {
    val viewModel = koinViewModel<EventExportViewModel> { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    ShowMessages(viewModel.events, snackbar)
    if (state.includesToken) ProtectedWindow()
    val canShare = rememberDelivery(state.file, viewModel::onFileTaken, snackbar)
    TrackedScreen(AnalyticsScreen.NETWORK_AUDIT_EVENT_EXPORT) {
        EventExportScreen(
            state,
            EventExportActions(
                onClose = navigator::back,
                onFormat = viewModel::setFormat,
                onToken = viewModel::setIncludesToken,
                onBody = viewModel::setIncludesBody,
                onCopy = viewModel::copy,
                onSave = { viewModel.export(isShared = false) },
                onShare = if (canShare) ({ viewModel.export(isShared = true) }) else null,
            ),
            snackbar,
        )
    }
}

/** Gives a file that is ready to a folder of the user or to another app. It answers whether other apps can get files. */
@Composable
private fun rememberDelivery(file: ReadyFile?, onTaken: () -> Unit, snackbar: StackSnackbarState): Boolean {
    val scope = rememberCoroutineScope()
    val failed = stringResource(Res.string.the_export_couldnt_be_prepared)
    val saved = stringResource(Res.string.android_file_saved)
    val save = rememberFileSaver { isWritten -> scope.launch { snackbar.show(if (isWritten) saved else failed) } }
    val share = rememberFileSharing()
    LaunchedEffect(file) {
        if (file == null) return@LaunchedEffect
        onTaken()
        if (!file.isShared) {
            save(file.file)
        } else if (share != null) {
            // Not here: taking the file ends this effect.
            scope.launch { if (!share(file.file)) snackbar.show(failed) }
        }
    }
    return share != null
}

@Composable
private fun ShowMessages(messages: Flow<UiText>, snackbar: StackSnackbarState) =
    LaunchedEffect(messages) { messages.collect { snackbar.show(it.resolve()) } }

/** `(label, text)`: says what was copied where the system does not. */
@Composable
private fun rememberAnnouncedCopy(snackbar: StackSnackbarState): (String, String) -> Unit {
    val copy = rememberTextCopier()
    val scope = rememberCoroutineScope()
    return remember(copy, snackbar) {
        { label, text -> if (!copy(text)) scope.launch { snackbar.show(getString(Res.string.copied_78f7, label)) } }
    }
}
