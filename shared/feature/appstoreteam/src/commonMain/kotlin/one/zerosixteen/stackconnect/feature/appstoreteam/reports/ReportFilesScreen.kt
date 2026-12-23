package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileOpener
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSaver
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSharing
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSelectionTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.android_size_kb
import one.zerosixteen.stackconnect.core.resources.android_size_mb
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_files
import one.zerosixteen.stackconnect.core.resources.no_analytics_files_downloaded_yet
import one.zerosixteen.stackconnect.core.resources.no_files
import one.zerosixteen.stackconnect.core.resources.preparing_5d1f
import one.zerosixteen.stackconnect.core.resources.search_files
import one.zerosixteen.stackconnect.core.resources.select
import one.zerosixteen.stackconnect.core.resources.select_all
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.this_permanently_removes_the_selected_64fa
import one.zerosixteen.stackconnect.core.sync.data.ReportGranularity
import one.zerosixteen.stackconnect.core.sync.data.SavedReport
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.previewNow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.io.File
import java.text.NumberFormat

@Composable
internal fun ReportFiles(accountId: String, appId: String, name: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<ReportFilesViewModel> { parametersOf(accountId, appId, name) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    HandOver(viewModel.readyFiles, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) {
        ReportFilesScreen(
            stringResource(viewModel.report.title),
            state,
            snackbar,
            ReportFilesActions(
                onBack = onBack,
                onSelect = viewModel::startSelecting,
                onDone = viewModel::stopSelecting,
                onToggle = viewModel::toggle,
                onSelectAll = viewModel::selectAll,
                onUse = viewModel::use,
                onDelete = viewModel::askToDelete,
            ),
        )
        if (state.asksToDelete) {
            StackConfirmDialog(
                stringResource(Res.string.delete_files),
                stringResource(Res.string.this_permanently_removes_the_selected_64fa),
                stringResource(Res.string.delete),
                viewModel::delete,
                viewModel::cancelDeletion,
                isDestructive = true,
            )
        }
    }
}

@Composable
private fun HandOver(files: Flow<ReadyFile>, onSaved: (Boolean) -> Unit) {
    val share = listOf(ExportType.CSV, ExportType.ZIP).associateWith { rememberFileSharing(it.mime) }
    val save = listOf(ExportType.CSV, ExportType.ZIP).associateWith { rememberFileSaver(it.mime, onSaved) }
    val open = rememberFileOpener(ExportType.CSV.mime)
    val onReady by rememberUpdatedState { ready: ReadyFile ->
        val type = if (ready.isZip) ExportType.ZIP else ExportType.CSV
        val keep = save.getValue(type)
        when (ready.use) {
            FileUse.SAVE -> keep(ready.file)

            FileUse.SHARE -> (share[type] ?: keep)(ready.file)

            // Without an app for tables it can still go to another one.
            FileUse.OPEN -> if (!open(ready.file)) (share[type] ?: keep)(ready.file)
        }
    }
    LaunchedEffect(files) { files.collect { onReady(it) } }
}

internal class ReportFilesActions(
    val onBack: () -> Unit = {},
    val onSelect: (SavedReport?) -> Unit = {},
    val onDone: () -> Unit = {},
    val onToggle: (SavedReport) -> Unit = {},
    val onSelectAll: (List<SavedReport>) -> Unit = {},
    val onUse: (List<SavedReport>, FileUse) -> Unit = { _, _ -> },
    val onDelete: () -> Unit = {},
)

@Composable
internal fun ReportFilesScreen(
    title: String,
    state: ReportFilesState,
    snackbar: StackSnackbarState,
    actions: ReportFilesActions,
    modifier: Modifier = Modifier,
) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val labels = ReportGranularity.entries.associateWith { stringResource(it.label) }
    val shown = StackSearch.filter(state.files, text) { listOf(it.name, labels[it.granularity]) }
    TrackSearch(text, shown.size)
    StackBackHandler(isEnabled = state.selected != null, actions.onDone)
    StackScaffold(
        topBar = { behavior ->
            if (state.selected == null) {
                StackTopAppBar(
                    title,
                    onBack = actions.onBack,
                    actions = if (state.files.isEmpty()) {
                        emptyList()
                    } else {
                        listOf(StackAction(stringResource(Res.string.select), StackIcons.CheckBox) { actions.onSelect(null) })
                    },
                    scrollBehavior = behavior,
                )
            } else {
                SelectionBar(state, shown, actions)
            }
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.preparing_5d1f).takeIf { state.isPreparing },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.files.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_files),
                Modifier.padding(padding),
                stringResource(Res.string.no_analytics_files_downloaded_yet),
                StackIcons.Inbox,
            )

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                // While files are selected the filter stays as it is: what is selected is always in sight.
                if (state.selected == null) {
                    item(key = "search") {
                        FilterField(
                            query,
                            stringResource(Res.string.search_files),
                            Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
                        )
                        if (shown.isEmpty()) StackNoResults(text)
                    }
                }
                shown.groupBy { it.granularity }.forEach { (granularity, files) ->
                    item(key = granularity) { StackSectionHeader(labels.getValue(granularity)) }
                    stackGroup(files, key = { it.id }) { file, position -> FileRow(file, state.selected, position, actions) }
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(state: ReportFilesState, shown: List<SavedReport>, actions: ReportFilesActions) {
    val canAct = state.chosen.isNotEmpty() && !state.isPreparing
    StackSelectionTopAppBar(
        state.chosen.size,
        actions.onDone,
        actions = listOf(
            StackAction(stringResource(Res.string.share), StackIcons.Share, canAct) { actions.onUse(state.chosen, FileUse.SHARE) },
            StackAction(stringResource(Res.string.delete), StackIcons.Delete, canAct, onClick = actions.onDelete),
        ),
        menu = listOf(
            listOf(
                StackAction(stringResource(Res.string.select_all), StackIcons.CheckBox) { actions.onSelectAll(shown) },
                StackAction(stringResource(Res.string.android_save_to_device), StackIcons.Download, canAct) {
                    actions.onUse(state.chosen, FileUse.SAVE)
                },
            ),
        ),
    )
}

@Composable
private fun FileRow(file: SavedReport, selected: Set<String>?, position: RowPosition, actions: ReportFilesActions) {
    val details = "${file.savedAt.asDate()} · ${file.size.asFileSize()}"
    if (selected != null) {
        StackCheckRow(file.name, file.id in selected, { actions.onToggle(file) }, subtitle = details, position = position)
    } else {
        StackListRow(
            file.name,
            subtitle = details,
            leading = { StackIcon(StackIcons.Description, contentDescription = null) },
            onClick = { actions.onUse(listOf(file), FileUse.OPEN) },
            onLongClick = { actions.onSelect(file) },
            position = position,
        )
    }
}

@Composable
private fun Long.asFileSize(): String {
    val kilobytes = this / BYTES
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
    return if (kilobytes < BYTES) {
        stringResource(Res.string.android_size_kb, format.format(kilobytes))
    } else {
        stringResource(Res.string.android_size_mb, format.format(kilobytes / BYTES))
    }
}

private const val BYTES = 1_000.0

// Previews

internal val previewFiles = listOf(
    SavedReport(File("/reports/Trailhead-20261221.csv"), ReportGranularity.DAILY, previewNow, 14_200),
    SavedReport(File("/reports/Trailhead-20261220.csv"), ReportGranularity.DAILY, previewNow, 2_140_000),
    SavedReport(File("/reports/weekly/Trailhead-20261214.csv"), ReportGranularity.WEEKLY, previewNow, 9_800),
)

@StackScreenPreview
@Composable
private fun FilesPreview() = PreviewTheme {
    ReportFilesScreen(
        "Downloads",
        ReportFilesState(isLoading = false, previewFiles),
        rememberStackSnackbarState(),
        ReportFilesActions(),
    )
}

@StackScreenPreview
@Composable
private fun SelectingPreview() = PreviewTheme {
    ReportFilesScreen(
        "Downloads",
        ReportFilesState(isLoading = false, previewFiles, setOf(previewFiles[0].id)),
        rememberStackSnackbarState(),
        ReportFilesActions(),
    )
}
