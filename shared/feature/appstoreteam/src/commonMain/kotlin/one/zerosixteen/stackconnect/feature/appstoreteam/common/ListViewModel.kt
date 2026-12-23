package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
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
    protected val loading: StateFlow<LoadState> = progress.asStateFlow()

    /** Reads everything of the screen and keeps it. */
    protected abstract suspend fun read(): Outcome<*>

    protected fun load() {
        val _ = viewModelScope.launch { readOnce() }
    }

    fun refresh() {
        val _ = viewModelScope.launch { readOnce()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    /** `null` when it is already reading. */
    protected suspend fun readOnce(): Outcome<*>? {
        val before = progress.value
        if (before.isRefreshing || !progress.compareAndSet(before, before.copy(isRefreshing = true, error = null))) return null
        val outcome = read()
        val error = outcome.errorOrNull()
        progress.update {
            it.copy(
                isRefreshing = false,
                hasContent = it.hasContent || error == null,
                error = error?.takeIf { _ -> !it.hasContent }?.let(AppStoreErrors::text),
            )
        }
        if (error != null && progress.value.hasContent) tellRefreshFailed(error, ::refresh)
        return outcome
    }
}
