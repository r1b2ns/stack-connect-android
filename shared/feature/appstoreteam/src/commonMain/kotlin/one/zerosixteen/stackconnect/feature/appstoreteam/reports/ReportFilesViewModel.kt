package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.shareFolder
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.android_files_not_deleted
import one.zerosixteen.stackconnect.core.resources.android_files_not_prepared
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.data.ReportGranularity
import one.zerosixteen.stackconnect.core.sync.data.SavedReport
import one.zerosixteen.stackconnect.feature.appstoreteam.common.newExportFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Immutable
data class ReportFilesState(
    val isLoading: Boolean = true,
    val files: List<SavedReport> = emptyList(),
    /** `null` while nothing is being selected. */
    val selected: Set<String>? = null,
    val isPreparing: Boolean = false,
    val asksToDelete: Boolean = false,
) {
    val chosen: List<SavedReport> get() = files.filter { it.id in selected.orEmpty() }
}

/** What happens with files that are ready. */
internal enum class FileUse { SHARE, SAVE, OPEN }

/** @param isZip several files in one */
internal class ReadyFile(val file: File, val use: FileUse, val isZip: Boolean)

/** The files of one report that are on the device. */
class ReportFilesViewModel(
    accountId: String,
    appId: String,
    name: String,
    private val dependencies: ReportDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.ANALYTICS_REPORT_FILES) {
    val report: CatalogReport = checkNotNull(ReportCatalog.find(name)) { "No such report" }
    private val key = report.key(appId)
    private val app = dependencies.access.app(accountId, appId)
    private val current = MutableStateFlow(ReportFilesState())
    val state: StateFlow<ReportFilesState> = current.asStateFlow()
    private val ready = Channel<ReadyFile>(Channel.BUFFERED)
    internal val readyFiles: Flow<ReadyFile> = ready.receiveAsFlow()

    init {
        val _ = viewModelScope.launch { read() }
    }

    private suspend fun read() {
        val files = ReportGranularity.entries.flatMap { dependencies.store.reports(key, it) }
        current.update { it.copy(isLoading = false, files = files) }
    }

    fun startSelecting(file: SavedReport? = null) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(selected = setOfNotNull(file?.id)) }
    }

    fun stopSelecting() {
        tap(AnalyticsButton.DONE)
        current.update { it.copy(selected = null) }
    }

    fun toggle(file: SavedReport) = current.update { state ->
        val selected = state.selected ?: return@update state
        state.copy(selected = if (file.id in selected) selected - file.id else selected + file.id)
    }

    /** @param shown what the filter leaves: nothing that cannot be seen is ever selected. */
    fun selectAll(shown: List<SavedReport>) {
        tap(AnalyticsButton.SELECT_ALL)
        current.update { it.copy(selected = shown.mapTo(mutableSetOf()) { file -> file.id }) }
    }

    fun askToDelete() {
        tap(AnalyticsButton.DELETE)
        if (current.value.chosen.isNotEmpty()) current.update { it.copy(asksToDelete = true) }
    }

    fun cancelDeletion() {
        tap(AnalyticsButton.CANCEL)
        current.update { it.copy(asksToDelete = false) }
    }

    fun delete() {
        val chosen = current.value.takeIf { it.asksToDelete }?.chosen ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        current.update { it.copy(asksToDelete = false, selected = null) }
        val _ = viewModelScope.launch {
            val failed = dependencies.store.delete(chosen)
            track(
                AnalyticsAction.DELETE_FILES,
                if (failed < chosen.size) Outcome.Success(Unit) else Outcome.Failure(AppError.Storage()),
                mapOf(
                    AnalyticsParameterKey.COUNT to (chosen.size - failed).analytics,
                    AnalyticsParameterKey.FAILED_COUNT to failed.analytics,
                ),
            )
            if (failed > 0) tell(Res.string.android_files_not_deleted)
            read()
        }
    }

    internal fun use(files: List<SavedReport>, use: FileUse) {
        if (files.isEmpty() || current.value.isPreparing) return
        if (use != FileUse.OPEN) tap(if (use == FileUse.SHARE) AnalyticsButton.SHARE else AnalyticsButton.SAVE)
        current.update { it.copy(isPreparing = true) }
        val _ = viewModelScope.launch {
            val appName = app.first()?.name.orEmpty()
            val outcome = prepare(files, appName)
            if (use == FileUse.SHARE) {
                track(AnalyticsAction.SHARE_FILES, outcome, mapOf(AnalyticsParameterKey.COUNT to files.size.analytics))
            }
            when (outcome) {
                is Outcome.Success -> ready.send(ReadyFile(outcome.value, use, isZip = files.size > 1))
                is Outcome.Failure -> tell(Res.string.android_files_not_prepared)
            }
            current.update { it.copy(isPreparing = false) }
        }
    }

    /** Other apps get a copy, or all of them in one zip: the files of the app are its own. */
    private suspend fun prepare(files: List<SavedReport>, appName: String): Outcome<File> = outcomeOf {
        withContext(Dispatchers.IO) {
            try {
                val folder = newExportFolder(shareFolder(), dependencies.clock.now())
                val only = files.singleOrNull()
                if (only != null) return@withContext only.file.copyTo(File(folder, only.file.name))
                val title = AnalyticsReportStore.safeName("$appName-${report.name}-files")
                File(folder, "$title.zip").also { zip(files, it) }
            } catch (error: IOException) {
                throw AppError.Storage(error)
            }
        }
    }

    private fun zip(files: List<SavedReport>, target: File) = ZipOutputStream(target.outputStream().buffered()).use { zip ->
        files.forEach { report ->
            // The same day has a file in each granularity.
            zip.putNextEntry(ZipEntry("${report.granularity}-${report.file.name}"))
            report.file.inputStream().use { val _ = it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    internal fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_file_saved else Res.string.android_save_failed)
}
