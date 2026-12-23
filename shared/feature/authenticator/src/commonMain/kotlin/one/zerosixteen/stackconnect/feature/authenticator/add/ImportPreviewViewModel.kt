package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.the_codes_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportedCodes
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry

/** @param isAdded the same code is saved already, or comes twice in the export: it cannot be chosen. */
@Immutable
internal data class ImportRow(val service: String, val account: String, val isAdded: Boolean) {
    val name: String get() = service.ifEmpty { account }
    val detail: String? get() = account.takeIf { service.isNotEmpty() && it.isNotEmpty() }
}

@Immutable
internal data class ImportPreviewState(
    val isLoading: Boolean = true,
    val rows: List<ImportRow> = emptyList(),
    /** Places in [rows]. */
    val selected: Set<Int> = emptySet(),
    val skipped: List<SkippedEntry> = emptyList(),
    val isSaving: Boolean = false,
    val problem: UiText? = null,
    /** How many were saved, once they are. */
    val importedCount: Int? = null,
) {
    val selectable: Set<Int> get() = rows.indices.filterNotTo(mutableSetOf()) { rows[it].isAdded }
    val isEverythingSelected: Boolean get() = selected.size == selectable.size
}

internal class ImportPreviewViewModel(
    private val source: ImportSource,
    private val found: ImportedCodes,
    private val repository: AuthenticatorRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val current = MutableStateFlow(ImportPreviewState(skipped = found.skipped))

    val state: StateFlow<ImportPreviewState> = current.asStateFlow()

    init {
        viewModelScope.launch {
            // If they cannot be read now, saving will say so.
            val known = repository
                .all()
                .getOrNull()
                .orEmpty()
                .mapTo(mutableSetOf()) { identity(it.secret, it.issuer, it.accountName) }
            val rows = found.codes.map { ImportRow(it.issuer, it.accountName, !known.add(identity(it.secret, it.issuer, it.accountName))) }
            current.update { it.copy(isLoading = false, rows = rows) }
            current.update { it.copy(selected = it.selectable) }
        }
    }

    fun toggle(index: Int) = current.update {
        when (index) {
            !in it.selectable -> it
            in it.selected -> it.copy(selected = it.selected - index)
            else -> it.copy(selected = it.selected + index)
        }
    }

    fun toggleAll() {
        track(AnalyticsButton.SELECT)
        current.update { it.copy(selected = if (it.isEverythingSelected) emptySet() else it.selectable) }
    }

    fun save() {
        val chosen = current.value.run { if (isSaving || importedCount != null) return else selected }
        if (chosen.isEmpty()) return
        track(AnalyticsButton.CONFIRM_IMPORT)
        current.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val isSaved = repository.add(found.codes.filterIndexed { index, _ -> index in chosen }) is Outcome.Success
            analytics.track(
                AnalyticsEvent.action(
                    AnalyticsAction.IMPORT_AUTHENTICATOR_CODES,
                    if (isSaved) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
                    AnalyticsScreen.AUTHENTICATOR_IMPORT_PREVIEW,
                    mapOf(
                        AnalyticsParameterKey.KIND to source.analyticsValue.analytics,
                        if (isSaved) {
                            AnalyticsParameterKey.COUNT to chosen.size.analytics
                        } else {
                            AnalyticsParameterKey.ERROR_CATEGORY to AnalyticsErrorCategory.STORAGE.value.analytics
                        },
                    ),
                ),
            )
            current.update {
                if (isSaved) {
                    it.copy(isSaving = false, importedCount = chosen.size)
                } else {
                    it.copy(isSaving = false, problem = UiText.of(Res.string.the_codes_couldnt_be_saved_to_the))
                }
            }
        }
    }

    fun onProblemClosed() = current.update { it.copy(problem = null) }

    private fun track(button: AnalyticsButton) =
        analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.AUTHENTICATOR_IMPORT_PREVIEW))

    private companion object {
        fun identity(secret: String, service: String, account: String): List<String> =
            listOf(Base32.normalized(secret), service.trim().lowercase(), account.trim().lowercase())
    }
}
