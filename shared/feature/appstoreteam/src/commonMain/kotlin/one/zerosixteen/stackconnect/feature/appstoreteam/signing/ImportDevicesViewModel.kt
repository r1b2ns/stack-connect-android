package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.runtime.Immutable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.providers.appstore.DeviceImport
import one.zerosixteen.stackconnect.core.providers.appstore.DeviceImportException
import one.zerosixteen.stackconnect.core.providers.appstore.ImportedDevice
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_devices_not_tried
import one.zerosixteen.stackconnect.core.resources.android_file_unreadable
import one.zerosixteen.stackconnect.core.resources.imported_device
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Why a row of the file is not sent. */
enum class RowIssue { WRONG_UDID, REGISTERED, REPEATED }

/** @param id its place in the file: nothing else in it is sure to be unique. */
@Immutable
data class DeviceRow(val id: Int, val device: ImportedDevice, val issue: RowIssue?)

@Immutable
data class FailedDevice(val device: ImportedDevice, val reason: UiText)

@Immutable
sealed interface ImportDevicesState {
    data class Pick(val isReading: Boolean = false, val error: UiText? = null) : ImportDevicesState

    data class Preview(
        val fileName: String,
        val rows: List<DeviceRow>,
        val selected: Set<Int>,
        val platform: String,
        val error: UiText? = null,
    ) : ImportDevicesState {
        val valid: List<DeviceRow> get() = rows.filter { it.issue == null }
    }

    data class Running(val done: Int, val total: Int, val isWaiting: Boolean = false) : ImportDevicesState

    data class Finished(val succeeded: Int, val failures: List<FailedDevice>) : ImportDevicesState
}

/** Registers the devices of a file, one after the other. */
class ImportDevicesViewModel(private val accountId: String, private val dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.IMPORT_DEVICES) {
    private val current = MutableStateFlow<ImportDevicesState>(ImportDevicesState.Pick())
    val state: StateFlow<ImportDevicesState> = current.asStateFlow()
    private var importing: Job? = null

    internal fun open(file: ChosenFile) {
        current.value = ImportDevicesState.Pick(isReading = true)
        val _ = viewModelScope.launch {
            val name = file.name()
            val outcome = read(file, name)
            track(
                AnalyticsAction.LOAD_DEVICES_FILE,
                outcome,
                outcome.getOrNull()?.let { mapOf(AnalyticsParameterKey.COUNT to it.size.analytics) }.orEmpty(),
            )
            current.value = when (outcome) {
                is Outcome.Success -> preview(name, outcome.value)

                is Outcome.Failure -> ImportDevicesState.Pick(
                    error = (outcome.error.cause as? DeviceImportException)?.text ?: UiText.of(Res.string.android_file_unreadable),
                )
            }
        }
    }

    private suspend fun read(file: ChosenFile, name: String): Outcome<List<ImportedDevice>> {
        val content = file.read(FILE_LIMIT) ?: return Outcome.Failure(AppError.Storage())
        return withContext(Dispatchers.Default) {
            try {
                Outcome.Success(DeviceImport.parse(content, name))
            } catch (error: DeviceImportException) {
                Outcome.Failure(AppError.InvalidResponse(cause = error))
            }
        }
    }

    private suspend fun preview(name: String, devices: List<ImportedDevice>): ImportDevicesState.Preview {
        val seen = registered().toMutableSet()
        val registered = seen.toSet()
        val rows = devices.mapIndexed { index, device ->
            val udid = device.udid.lowercase()
            val issue = when {
                !device.looksValid -> RowIssue.WRONG_UDID
                udid in registered -> RowIssue.REGISTERED
                !seen.add(udid) -> RowIssue.REPEATED
                else -> null
            }
            DeviceRow(index, device, issue)
        }
        return ImportDevicesState.Preview(
            name,
            rows,
            selected = rows.filter { it.issue == null }.mapTo(mutableSetOf()) { it.id },
            platform = devices.firstNotNullOfOrNull { it.platform } ?: "IOS",
        )
    }

    /** Without the list every row is offered: Apple refuses what it has. */
    private suspend fun registered(): Set<String> {
        val known = dependencies.provisioning.observeDevices(accountId)
        if (known.first() == null) {
            val _ = dependencies.provisioning.refreshDevices(accountId)
        }
        return known.first().orEmpty().mapNotNullTo(mutableSetOf()) { it.udid?.lowercase() }
    }

    private fun change(change: (ImportDevicesState.Preview) -> ImportDevicesState.Preview) =
        current.update { state -> (state as? ImportDevicesState.Preview)?.let(change) ?: state }

    fun pickPlatform(platform: String) = change { it.copy(platform = platform) }

    fun select(row: DeviceRow, isSelected: Boolean) {
        if (row.issue != null) return
        tap(AnalyticsButton.SELECT)
        change { it.copy(selected = if (isSelected) it.selected + row.id else it.selected - row.id) }
    }

    fun selectAll(areSelected: Boolean) {
        tap(if (areSelected) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE)
        change { preview -> preview.copy(selected = if (areSelected) preview.valid.mapTo(mutableSetOf()) { it.id } else emptySet()) }
    }

    fun start() {
        val preview = current.value as? ImportDevicesState.Preview ?: return
        val devices = preview.rows
            .filter { it.id in preview.selected }
            .map { it.device.copy(platform = it.device.platform ?: preview.platform) }
            .ifEmpty { return }
        tap(AnalyticsButton.REGISTER)
        current.value = ImportDevicesState.Running(done = 0, devices.size)
        val failures = mutableListOf<FailedDevice>()
        var done = 0
        importing = viewModelScope.launch {
            val job = currentCoroutineContext().job
            try {
                val outcome = dependencies.access.withAccount(accountId) { account ->
                    devices.forEach { device ->
                        // Apple may have it already when the user stops: it is still counted right.
                        val error = withContext(NonCancellable) { register(account, device, isStopped = job::isCancelled) }
                        error?.let { failures += FailedDevice(device, AppStoreErrors.text(it)) }
                        done++
                        current.value = ImportDevicesState.Running(done, devices.size)
                        currentCoroutineContext().ensureActive()
                    }
                    Outcome.Success(Unit)
                }
                outcome.errorOrNull()?.let { error ->
                    current.value = preview.copy(error = AppStoreErrors.text(error))
                    return@launch
                }
            } finally {
                if (current.value is ImportDevicesState.Running) finish(done, failures, notTried = devices.drop(done))
            }
        }
    }

    /** Waits when Apple asks for it, then tries the same one again. */
    private suspend fun register(account: AccountModel, device: ImportedDevice, isStopped: () -> Boolean): AppError? {
        var wait = FIRST_WAIT
        repeat(TRIES) { attempt ->
            val name = device.name.ifBlank { getString(Res.string.imported_device) }
            val error = dependencies.provisioning
                .registerDevice(account, name, device.platform ?: "IOS", device.udid)
                .errorOrNull()
            if (error !is AppError.RateLimited || attempt == TRIES - 1) return error
            current.update { (it as? ImportDevicesState.Running)?.copy(isWaiting = true) ?: it }
            // A stop does not have to wait for the pause.
            if (!pause(error.retryAfter ?: wait, isStopped)) return error
            wait *= 2
        }
        return null
    }

    /** `false` when the user stopped in the meantime. */
    private suspend fun pause(time: Duration, isStopped: () -> Boolean): Boolean = withTimeoutOrNull(time.coerceAtMost(LONGEST_WAIT)) {
        while (!isStopped()) delay(STEP)
    } == null

    private fun finish(done: Int, failures: List<FailedDevice>, notTried: List<ImportedDevice>) {
        val succeeded = done - failures.size
        track(
            AnalyticsAction.IMPORT_DEVICES,
            if (succeeded > 0) Outcome.Success(Unit) else Outcome.Failure(AppError.Network()),
            mapOf(AnalyticsParameterKey.COUNT to succeeded.analytics, AnalyticsParameterKey.FAILED_COUNT to failures.size.analytics),
        )
        val left = notTried.map { FailedDevice(it, UiText.of(Res.string.android_devices_not_tried)) }
        current.value = ImportDevicesState.Finished(succeeded, failures + left)
    }

    /** The ones already registered stay. */
    fun stop() {
        importing?.cancel()
    }

    fun pickAnother() {
        tap(AnalyticsButton.REIMPORT)
        current.value = ImportDevicesState.Pick()
    }

    private companion object {
        const val FILE_LIMIT = 5_000_000
        const val TRIES = 4
        val FIRST_WAIT = 5.seconds
        val LONGEST_WAIT = 60.seconds
        val STEP = 200.milliseconds
    }
}
