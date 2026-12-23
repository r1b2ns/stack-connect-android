package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.files.OutgoingFile
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditExport
import one.zerosixteen.stackconnect.core.networkaudit.AuditExportFormat
import one.zerosixteen.stackconnect.core.networkaudit.AuditExporter
import one.zerosixteen.stackconnect.core.networkaudit.AuditHeader
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStatus
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.AuditTextLabels
import one.zerosixteen.stackconnect.core.networkaudit.AuditTokenInclusion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_reveal_needs_lock
import one.zerosixteen.stackconnect.core.resources.copied_masked
import one.zerosixteen.stackconnect.core.resources.copied_with_token_clears_in_2_min
import one.zerosixteen.stackconnect.core.resources.face_id_confirmed
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.include_the_real_token_in_the_curl
import one.zerosixteen.stackconnect.core.resources.method
import one.zerosixteen.stackconnect.core.resources.origin_7bec
import one.zerosixteen.stackconnect.core.resources.purpose_7eab
import one.zerosixteen.stackconnect.core.resources.request
import one.zerosixteen.stackconnect.core.resources.response
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.sent_received_18dd
import one.zerosixteen.stackconnect.core.resources.status_1d80
import one.zerosixteen.stackconnect.core.resources.the_token_cant_be_decrypted_on_this
import one.zerosixteen.stackconnect.core.resources.when_text
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.SecretAccess
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asExactTime
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@Immutable
internal data class EventExportState(
    val isLoading: Boolean = true,
    val event: AuditEvent? = null,
    val format: AuditExportFormat = AuditExportFormat.CURL,
    val includesBody: Boolean = true,
    /** The user confirmed who they are, and the command carries the token. */
    val includesToken: Boolean = false,
    val token: AuditTokenInclusion = AuditTokenInclusion.NotApplicable,
    val minutesLeft: Int = 0,
    val preview: String = "",
    val file: ReadyFile? = null,
) {
    val secretCount: Int get() = event?.let { (it.requestHeaders + it.responseHeaders).count(AuditHeader::isSecret) } ?: 0
}

internal class EventExportViewModel(
    private val id: String,
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val vault: AuditSecretVault,
    private val recorder: AuditRecorder,
    private val lock: AppLock,
    private val clipboard: SecretClipboard,
    appInfo: AppInfo,
    private val clock: Clock,
    private val texts: suspend (UiText) -> String,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val exporter = AuditExporter(appInfo.versionName, zone)
    private val current = MutableStateFlow(EventExportState())
    val state: StateFlow<EventExportState> = current.asStateFlow()
    private val messages = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = messages.receiveAsFlow()

    /** The whole header, only while the user wants it in the command. */
    private var authorization: String? = null

    init {
        viewModelScope.launch {
            val event = store.find(id, settings.currentRetention().cutoff(clock.now()))
            // Only a request can be repeated.
            val format = if (event?.kind == AuditEventKind.HTTP) AuditExportFormat.CURL else AuditExportFormat.JSON
            current.update { it.copy(isLoading = false, event = event, format = format) }
            while (event != null) {
                checkToken(event)
                delay(TOKEN_CHECK)
            }
        }
    }

    /** One that expires while the screen is open leaves the command. */
    private suspend fun checkToken(event: AuditEvent) {
        val token = AuditTokenInclusion.of(event, clock.now())
        val until = (token as? AuditTokenInclusion.Available)?.until
        if (until == null) authorization = null
        current.update {
            it.copy(
                token = token,
                minutesLeft = until?.let { end -> (end - clock.now()).inWholeMinutes.toInt() } ?: 0,
                includesToken = it.includesToken && until != null,
            )
        }
        showPreview()
    }

    fun setFormat(format: AuditExportFormat) {
        if (format != AuditExportFormat.CURL) authorization = null
        current.update { it.copy(format = format, includesToken = it.includesToken && format == AuditExportFormat.CURL) }
        viewModelScope.launch { showPreview() }
    }

    fun setIncludesBody(isOn: Boolean) {
        current.update { it.copy(includesBody = isOn) }
        viewModelScope.launch { showPreview() }
    }

    fun setIncludesToken(isOn: Boolean) {
        if (!isOn) {
            authorization = null
            current.update { it.copy(includesToken = false) }
            viewModelScope.launch { showPreview() }
            return
        }
        viewModelScope.launch { includeToken() }
    }

    private suspend fun includeToken() {
        val event = current.value.event ?: return
        if (current.value.token !is AuditTokenInclusion.Available) return
        when (lock.requestSecretAccess(UiText.of(Res.string.include_the_real_token_in_the_curl))) {
            SecretAccess.DENIED -> {}

            SecretAccess.NO_SCREEN_LOCK -> {
                messages.send(UiText.of(Res.string.android_reveal_needs_lock))
            }

            SecretAccess.GRANTED -> {
                val index = event.requestHeaders.indexOfFirst { it.name.equals("Authorization", ignoreCase = true) }
                val value = event.sealedSecrets?.let { vault.open(it) }?.get(AuditRecorder.secretKey(isRequest = true, index))
                if (value == null) {
                    messages.send(UiText.of(Res.string.the_token_cant_be_decrypted_on_this))
                } else {
                    authorization = value
                    current.update { it.copy(includesToken = true) }
                    showPreview()
                    messages.send(UiText.of(Res.string.face_id_confirmed))
                }
            }
        }
    }

    private suspend fun showPreview() {
        // Enough to recognize it, not to use it.
        val text = write(authorization?.let { it.take(VISIBLE_TOKEN + it.indexOf(' ') + 1) + "…" }) ?: return
        current.update { it.copy(preview = text.lineSequence().take(PREVIEW_LINES).joinToString("\n")) }
    }

    private suspend fun write(authorization: String?): String? {
        val state = current.value
        val event = state.event ?: return null
        return when (state.format) {
            AuditExportFormat.CURL -> exporter.curl(event, state.includesBody, authorization)
            AuditExportFormat.HAR -> exporter.har(listOf(event), state.includesBody)
            AuditExportFormat.TEXT -> exporter.text(event, state.includesBody, labels(event))
            else -> exporter.json(event, state.includesBody, isSingle = true)
        }
    }

    /** The exporter asks for its words without waiting, so they are ready before. */
    private suspend fun labels(event: AuditEvent): AuditTextLabels {
        val failed = texts(UiText.of(Res.string.failed_031a))
        val status = texts(UiText.of(Res.string.status_1d80, AuditStatus.title(event, failed)))
        val date = texts(UiText.of(Res.string.when_text, event.date.asExactTime()))
        val origin = texts(UiText.of(Res.string.origin_7bec, event.origin.orEmpty()))
        val purpose = texts(UiText.of(Res.string.purpose_7eab, event.purpose.orEmpty()))
        val sizes = UiText.of(Res.string.sent_received_18dd, event.bytesSent.asByteCount(), event.bytesReceived.asByteCount())
        val sizesText = texts(sizes)
        return AuditTextLabels(
            status = { status },
            date = { date },
            origin = { origin },
            purpose = { purpose },
            sizes = { _, _ -> sizesText },
            request = texts(UiText.of(Res.string.request)),
            response = texts(UiText.of(Res.string.response)),
            failed = failed,
        )
    }

    fun copy() {
        viewModelScope.launch {
            val hasToken = authorization != null
            val text = write(authorization) ?: return@launch
            clipboard.copy(text, SecretClipboard.CREDENTIAL_LIFETIME)
            record(text, wasCopied = true, hasToken)
            if (!clipboard.confirmsCopies) {
                messages.send(UiText.of(if (hasToken) Res.string.copied_with_token_clears_in_2_min else Res.string.copied_masked))
            }
        }
    }

    fun export(isShared: Boolean) {
        viewModelScope.launch {
            val hasToken = authorization != null
            val event = current.value.event ?: return@launch
            val text = write(authorization) ?: return@launch
            record(text, wasCopied = false, hasToken)
            val format = current.value.format
            val name = "StackConnect-${event.method}-${fileStamp(clock.now(), zone)}.${format.fileExtension}"
            val file = ReadyFile(OutgoingFile(name, text.encodeToByteArray(), format.fileType), isShared)
            current.update { it.copy(file = file) }
        }
    }

    fun onFileTaken() = current.update { it.copy(file = null) }

    private suspend fun record(text: String, wasCopied: Boolean, hasToken: Boolean) {
        val event = current.value.event ?: return
        val subject = "${event.method} ${event.host}${event.path}"
        val size = text.encodeToByteArray().size.toLong()
        recorder.recordExport(AuditExport(current.value.format.title, subject, wasCopied, hasToken, size))
    }

    private companion object {
        val TOKEN_CHECK = 5.seconds
        const val PREVIEW_LINES = 24
        const val VISIBLE_TOKEN = 12
    }
}

internal val AuditExportFormat.title: String
    get() = when (this) {
        AuditExportFormat.CURL -> "cURL"
        AuditExportFormat.TEXT -> "TXT"
        else -> name
    }
