package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.files.FileType
import one.zerosixteen.stackconnect.core.files.OutgoingFile
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditExport
import one.zerosixteen.stackconnect.core.networkaudit.AuditExportFormat
import one.zerosixteen.stackconnect.core.networkaudit.AuditExporter
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_audit_events
import one.zerosixteen.stackconnect.core.resources.entire_log
import one.zerosixteen.stackconnect.core.resources.today
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant

internal enum class ExportScope { FILTER, TODAY, ENTIRE_LOG }

/** What the list shows, for the default choice. */
@Immutable
internal data class ExportSource(val filter: AuditFilter, val query: String)

@Immutable
internal data class RecordsExportState(
    val source: ExportSource,
    val scope: ExportScope = ExportScope.FILTER,
    val counts: Map<ExportScope, Int> = emptyMap(),
    val retentionDays: Int = AuditRetention.FIFTEEN_DAYS.days,
    val format: AuditExportFormat = AuditExportFormat.JSON,
    val includesBodies: Boolean = true,
    val preview: String = "",
    val isWorking: Boolean = false,
    /** Ready, and waiting for the user to say where. */
    val file: ReadyFile? = null,
) {
    val eventCount: Int get() = counts[scope] ?: 0
    val canIncludeBodies: Boolean get() = format != AuditExportFormat.CSV
}

/** @param isShared goes to another app, instead of a folder of the user */
@Immutable
internal class ReadyFile(val file: OutgoingFile, val isShared: Boolean)

internal class RecordsExportViewModel(
    source: ExportSource,
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val recorder: AuditRecorder,
    appInfo: AppInfo,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val texts: suspend (UiText) -> String,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val exporter = AuditExporter(appInfo.versionName, zone)
    private val current = MutableStateFlow(RecordsExportState(source))
    val state: StateFlow<RecordsExportState> = current.asStateFlow()
    private var log: Map<ExportScope, List<AuditEventSummary>> = emptyMap()

    init {
        viewModelScope.launch {
            val retention = settings.currentRetention()
            val all = store.summaries(retention.cutoff(clock.now()))
            val today = clock
                .now()
                .toJavaInstant()
                .atZone(zone)
                .toLocalDate()
            log = mapOf(
                ExportScope.FILTER to all.matching(source.filter, source.query),
                ExportScope.TODAY to all
                    .byDay(zone)
                    .firstOrNull { it.date == today }
                    ?.events
                    .orEmpty(),
                ExportScope.ENTIRE_LOG to all,
            )
            current.update { it.copy(counts = log.mapValues { (_, events) -> events.size }, retentionDays = retention.days) }
            showPreview()
        }
    }

    fun setScope(scope: ExportScope) = change { it.copy(scope = scope) }

    fun setFormat(format: AuditExportFormat) = change { it.copy(format = format) }

    fun setIncludesBodies(isOn: Boolean) = change { it.copy(includesBodies = isOn) }

    private fun change(change: (RecordsExportState) -> RecordsExportState) {
        current.update(change)
        viewModelScope.launch { showPreview() }
    }

    private suspend fun showPreview() {
        val state = current.value
        val text = write(state, PREVIEW_EVENTS).lineSequence().take(PREVIEW_LINES).joinToString("\n")
        // The user may have changed something else meanwhile.
        current.update { if (it.scope == state.scope && it.format == state.format) it.copy(preview = text) else it }
    }

    private suspend fun write(state: RecordsExportState, limit: Int = Int.MAX_VALUE): String = withContext(dispatchers.default) {
        val events = log[state.scope].orEmpty().take(limit).mapNotNull { store.event(it) }
        val includesBodies = state.includesBodies && state.canIncludeBodies
        when (state.format) {
            AuditExportFormat.HAR -> exporter.har(events, includesBodies)
            AuditExportFormat.CSV -> exporter.csv(events)
            else -> exporter.json(events, includesBodies)
        }
    }

    fun export(isShared: Boolean) {
        val state = current.value
        if (state.isWorking || state.eventCount == 0) return
        current.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val bytes = write(state).encodeToByteArray()
            val name = "StackConnect-Audit-${fileStamp(clock.now(), zone)}.${state.format.fileExtension}"
            // As soon as it exists: where it goes after that is not known.
            val subject = texts(UiText.of(Res.plurals.android_audit_events, state.eventCount)) + " · " + texts(state.scopeName)
            recorder.recordExport(
                AuditExport(state.format.name, subject, wasCopied = false, includesRealToken = false, bytes.size.toLong()),
            )
            val file = ReadyFile(OutgoingFile(name, bytes, state.format.fileType), isShared)
            current.update { it.copy(isWorking = false, file = file) }
        }
    }

    fun onFileTaken() = current.update { it.copy(file = null) }

    private companion object {
        const val PREVIEW_EVENTS = 2
        const val PREVIEW_LINES = 18
    }
}

internal val RecordsExportState.scopeName: UiText
    get() = when (scope) {
        ExportScope.FILTER -> source.filter.label
        ExportScope.TODAY -> UiText.of(Res.string.today)
        ExportScope.ENTIRE_LOG -> UiText.of(Res.string.entire_log)
    }

internal val AuditFilter.label: UiText get() = title?.let { UiText.of(it) } ?: UiText.Plain(text)

internal val AuditExportFormat.fileType: FileType
    get() = when (this) {
        AuditExportFormat.JSON, AuditExportFormat.HAR -> FileType.JSON
        AuditExportFormat.CSV -> FileType.CSV
        AuditExportFormat.CURL, AuditExportFormat.TEXT -> FileType.TEXT
    }

/** `20261223-141500`, in the names of the files. */
internal fun fileStamp(now: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT).format(now.toJavaInstant().atZone(zone))
