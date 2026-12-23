package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.no_qr_code_was_found_in_this_picture
import one.zerosixteen.stackconnect.core.resources.the_file_couldnt_be_read
import one.zerosixteen.stackconnect.core.resources.this_code_is_from_a_different_export
import one.zerosixteen.stackconnect.core.resources.this_google_authenticator_export_code
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_google_authenticator_export
import one.zerosixteen.stackconnect.feature.authenticator.imports.BitwardenExport
import one.zerosixteen.stackconnect.feature.authenticator.imports.GoogleExport
import one.zerosixteen.stackconnect.feature.authenticator.imports.GoogleExportParts
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportedCodes
import one.zerosixteen.stackconnect.feature.authenticator.imports.OtpAuthLink
import one.zerosixteen.stackconnect.feature.authenticator.platform.PickedFile

/** A step of adding codes. Some hold keys: they live in memory only and are never saved with the screen. */
internal sealed interface AddStep {
    /** The ways to add a code. */
    data object Options : AddStep

    /** @param isImport only takes the codes of an export. [parts] are the ones read so far. */
    data class Scanner(val isImport: Boolean = false, val parts: GoogleExportParts = GoogleExportParts()) : AddStep

    data class Form(val mode: FormMode) : AddStep

    data class Preview(val source: ImportSource, val codes: ImportedCodes) : AddStep
}

/** @param steps the open ones, the last in front. None when the flow is closed. */
@Immutable
internal data class AddCodeState(
    val steps: List<AddStep> = emptyList(),
    val isReading: Boolean = false,
    /** What was wrong with the last QR code, picture or file. It goes away with the next one. */
    val problem: UiText? = null,
) {
    val current: AddStep? get() = steps.lastOrNull()

    /** Whether the step in front closes to another one. */
    val hasPrevious: Boolean get() = steps.size > 1
}

internal class AddCodeViewModel(private val analytics: AnalyticsTracker, private val dispatchers: AppDispatchers) : ViewModel() {
    private val current = MutableStateFlow(AddCodeState())
    private var reading: Job? = null

    /** The camera sees the same code many times a second: one that was refused is reported once. */
    private var lastRefused: String? = null

    val state: StateFlow<AddCodeState> = current.asStateFlow()

    fun open(step: AddStep = AddStep.Options) = change(listOf(step))

    fun goTo(step: AddStep) = change(current.value.steps + step)

    fun close() = change(emptyList())

    fun back() {
        val previous = current.value.steps.dropLast(1).map {
            // All its codes were read: it would wait for one that never comes.
            if (it is AddStep.Scanner && it.parts.isComplete) it.copy(parts = GoogleExportParts()) else it
        }
        change(previous)
    }

    private fun change(steps: List<AddStep>) {
        reading?.cancel()
        lastRefused = null
        current.value = AddCodeState(steps)
    }

    /** The keys are typed, or the camera is of no use: the scanner makes room. */
    fun enterKeyInstead() = change(current.value.steps.dropLast(1) + AddStep.Form(FormMode.Typed))

    /** From the camera. */
    fun onScanned(text: String) {
        val scanner = current.value.current as? AddStep.Scanner ?: return
        if (current.value.isReading || text == lastRefused) return
        when (val result = read(text, scanner)) {
            is Reading.Refused -> {
                lastRefused = text
                current.update { it.copy(problem = result.problem) }
            }

            is Reading.Next -> {
                if (result.step != scanner) replaceScanner(result.step)
            }
        }
    }

    /** Only the codes of the export that were read so far. */
    fun continueWithScannedCodes() {
        val scanner = current.value.current as? AddStep.Scanner ?: return
        goTo(AddStep.Preview(ImportSource.GOOGLE_AUTHENTICATOR, scanner.parts.codes))
    }

    fun onPicturePicked(file: PickedFile) = reading {
        val texts = withContext(dispatchers.default) { file.qrCodes() }
        val front = current.value.current
        val scanner = front as? AddStep.Scanner ?: AddStep.Scanner()
        val readings = texts.map { read(it, scanner) }
        // A picture can show other QR codes too.
        val next = readings.firstNotNullOfOrNull { it as? Reading.Next }
        when {
            next == null -> {
                val problem = (readings.firstOrNull() as? Reading.Refused)?.problem
                current.update { it.copy(problem = problem ?: UiText.of(Res.string.no_qr_code_was_found_in_this_picture)) }
            }

            front is AddStep.Scanner -> {
                replaceScanner(next.step)
            }

            // The preview goes over the ways to add a code, not over a scanner that never showed.
            else -> {
                goTo(next.step.let { if (it is AddStep.Scanner && it.parts.isComplete) it.preview else it })
            }
        }
    }

    fun onBitwardenFilePicked(file: PickedFile) = reading {
        val content = withContext(dispatchers.io) { file.read(MAX_FILE_BYTES) }
        if (content == null) {
            trackFile(AnalyticsErrorCategory.INVALID_FILE)
            current.update { it.copy(problem = UiText.of(Res.string.the_file_couldnt_be_read)) }
            return@reading
        }
        when (val result = withContext(dispatchers.default) { BitwardenExport.parse(content) }) {
            is BitwardenExport.Result.Found -> {
                trackFile(null)
                goTo(AddStep.Preview(ImportSource.BITWARDEN, result.codes))
            }

            is BitwardenExport.Result.Problem -> {
                val isOtherFile = result == BitwardenExport.Result.Problem.OTHER_FILE
                trackFile(if (isOtherFile) AnalyticsErrorCategory.INVALID_FILE else AnalyticsErrorCategory.VALIDATION)
                current.update { it.copy(problem = result.text) }
            }
        }
    }

    private fun reading(block: suspend () -> Unit) {
        reading?.cancel()
        current.update { it.copy(isReading = true, problem = null) }
        reading = viewModelScope.launch {
            block()
            current.update { it.copy(isReading = false) }
        }
    }

    private fun trackFile(error: AnalyticsErrorCategory?) = analytics.track(
        AnalyticsEvent.action(
            AnalyticsAction.READ_AUTHENTICATOR_IMPORT,
            if (error == null) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
            AnalyticsScreen.AUTHENTICATOR_ADD,
            buildMap {
                put(AnalyticsParameterKey.KIND, ImportSource.BITWARDEN.analyticsValue.analytics)
                if (error != null) put(AnalyticsParameterKey.ERROR_CATEGORY, error.value.analytics)
            },
        ),
    )

    private sealed interface Reading {
        data class Refused(val problem: UiText) : Reading

        /** The same scanner when the code was read before. */
        data class Next(val step: AddStep) : Reading
    }

    /** A setup code leads to the form. A part of an export is added to the others of [scanner]. */
    private fun read(text: String, scanner: AddStep.Scanner): Reading = when {
        GoogleExport.isExport(text) -> readPart(text, scanner.parts)

        scanner.isImport -> Reading.Refused(UiText.of(Res.string.this_isnt_a_google_authenticator_export))

        else -> when (val link = OtpAuthLink.parse(text)) {
            is OtpAuthLink.Refused -> Reading.Refused(link.problem.text)
            is OtpAuthLink.Code -> Reading.Next(AddStep.Form(FormMode.Scanned(link.code)))
        }
    }

    private fun readPart(text: String, others: GoogleExportParts): Reading {
        val part = GoogleExport.parse(text) ?: return Reading.Refused(UiText.of(Res.string.this_google_authenticator_export_code))
        val parts = others.with(part) ?: return Reading.Refused(UiText.of(Res.string.this_code_is_from_a_different_export))
        return Reading.Next(AddStep.Scanner(isImport = true, parts))
    }

    private fun replaceScanner(step: AddStep) {
        val before = current.value.steps.dropLast(1)
        change(if (step is AddStep.Scanner && step.parts.isComplete) before + step + step.preview else before + step)
    }

    private val AddStep.Scanner.preview get() = AddStep.Preview(ImportSource.GOOGLE_AUTHENTICATOR, parts.codes)

    private companion object {
        const val MAX_FILE_BYTES = 20 * 1024 * 1024
    }
}
