package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText

/** Where the reading of a list is. The rows are apart: they stay while it reads again. */
@Immutable
data class LoadState(
    val isRefreshing: Boolean = false,
    /** Only without rows: with them a failure is a snackbar. */
    val error: UiText? = null,
    val hasContent: Boolean = false,
) {
    val isLoading: Boolean get() = !hasContent && error == null
}

/** A screen that reads a list when it opens and again when the user asks. */
abstract class ListViewModel(tracker: AnalyticsTracker, screen: AnalyticsScreen) : FeatureViewModel(tracker, screen) {
    private val progress = MutableStateFlow(LoadState())

    /** Its `hasContent` is up to the screen, which knows its rows. */
    protected val loading: StateFlow<LoadState> = progress.asStateFlow()

    /** Reads everything of the screen and keeps it. */
    protected abstract suspend fun read(): Outcome<*>

    /** Whether there is something to see, from this reading or from an earlier one. */
    protected abstract suspend fun hasRows(): Boolean

    /** What a failure of the first reading says. */
    protected open fun errorText(error: AppError): UiText = AppStoreErrors.text(error)

    protected fun load() {
        val _ = viewModelScope.launch { readOnce() }
    }

    fun refresh() {
        val _ = viewModelScope.launch { readOnce()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    /** `null` when it is already reading. */
    private suspend fun readOnce(): Outcome<*>? {
        val before = progress.value
        if (before.isRefreshing || !progress.compareAndSet(before, LoadState(isRefreshing = true))) return null
        val outcome = read()
        val error = outcome.errorOrNull()
        val hasRows = hasRows()
        progress.value = LoadState(error = error?.takeIf { !hasRows }?.let(::errorText))
        if (error != null && hasRows) tellRefreshFailed(error, ::refresh)
        return outcome
    }
}
