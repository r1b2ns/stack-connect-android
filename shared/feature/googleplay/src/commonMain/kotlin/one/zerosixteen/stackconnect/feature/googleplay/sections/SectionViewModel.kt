package one.zerosixteen.stackconnect.feature.googleplay.sections

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.googleplay.playSectionDenial
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.googleplay.common.DeniedState
import one.zerosixteen.stackconnect.feature.googleplay.common.FailureState
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel

/** What Google only gives inside an edit is read one section at a time: a second edit would cancel the first. */
class EditReads {
    private val mutex = Mutex()

    suspend fun <T> run(read: suspend () -> T): T = mutex.withLock { read() }
}

/** @param T what a section shows. */
@Immutable
data class SectionState<T>(
    val content: T? = null,
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    /** Why the last read failed. Without [content] it is all there is to show. */
    val failure: PlayFailure? = null,
    /** Why this account may not open it. */
    val denial: UiText? = null,
)

/**
 * A section of an app that opens an edit at Google Play to be read, which cancels an edit open somewhere else: it shows
 * what is stored and reads once per visit, not each time the user comes back to it.
 */
internal abstract class SectionViewModel<T : Any>(
    accountId: String,
    protected val packageName: String,
    access: PlayAccess,
    private val reads: EditReads,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
    private val resource: AccountRuleResource = AccountRuleResource.APPS,
) : PlayViewModel(accountId, access, tracker, screen) {
    protected abstract val stored: Flow<T?>

    protected abstract suspend fun read(account: AccountModel): Outcome<Unit>

    private class Progress(val isReading: Boolean = false, val hasRead: Boolean = false, val failure: PlayFailure? = null)

    private val progress = MutableStateFlow(Progress())

    val state: StateFlow<SectionState<T>> by lazy {
        combine(account, stored, progress) { account, content, progress ->
            SectionState(
                content = content,
                isLoading = content == null && !progress.hasRead,
                isSyncing = progress.isReading,
                failure = progress.failure,
                denial = account?.let { playSectionDenial(it, packageName, resource) },
            )
        }.stateIn(viewModelScope, whileShown, SectionState())
    }

    /** Call it at the end of `init`. */
    protected fun load() = read(AnalyticsAction.LOAD)

    fun refresh() = read(AnalyticsAction.REFRESH)

    private fun read(action: AnalyticsAction) {
        if (progress.value.isReading) return
        progress.update { Progress(isReading = true, it.hasRead, it.failure) }
        viewModelScope.launch {
            val account = access.accounts.find(accountId)
            if (account != null && playSectionDenial(account, packageName, resource) != null) {
                progress.value = Progress(hasRead = true)
                return@launch
            }
            val outcome = reads.run { withAccount(::read) }
            track(action, outcome)
            val error = outcome.errorOrNull()
            val isSilent = error is AppError.Offline && stored.first() != null
            progress.value = Progress(
                hasRead = true,
                failure = error?.takeUnless { isSilent }?.let { explain(it, PlayOperation.APP_CONTENT_READ) },
            )
        }
    }
}

/** Loading, a refusal or the content of a section, with what is wrong above it. */
@Composable
internal fun <T : Any> SectionContent(
    state: SectionState<T>,
    padding: PaddingValues,
    onRefresh: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
    content: @Composable (content: T, header: LazyListScope.() -> Unit) -> Unit,
) {
    when {
        state.denial != null -> DeniedState(state.denial, Modifier.padding(padding))

        state.content != null -> StackPullToRefresh(state.isSyncing, onRefresh) {
            content(state.content) {
                state.failure?.let { failure ->
                    item(key = "failure") {
                        InlineFailure(failure, Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s), onRefresh, onTap)
                    }
                }
            }
        }

        state.failure != null -> FailureState(state.failure, onRefresh, Modifier.padding(padding), onTap)

        else -> StackSkeletonRows(Modifier.padding(padding))
    }
}
