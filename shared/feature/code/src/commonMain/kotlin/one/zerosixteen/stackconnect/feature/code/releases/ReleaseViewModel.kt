package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownBlock
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_release_gone
import one.zerosixteen.stackconnect.feature.code.browsing.documentOf
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.toProblem

@Immutable
data class ReleaseState(
    val host: CodeHostKind,
    val path: String,
    val release: Part<CodeRelease> = Part(),
    /** `null` while they are read. */
    val notes: List<MarkdownBlock>? = null,
    val isRefreshing: Boolean = false,
)

/**
 * One release with its notes and files.
 *
 * @param tag what a link names; a GitHub notification only has [releaseId], and a draft is only found by it.
 */
class ReleaseViewModel(
    target: RepositoryRef,
    private val tag: String?,
    private val releaseId: String?,
    hosts: CodeHosts,
    private val store: ReleaseStore,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_RELEASE_DETAIL, target) {
    private data class Around(val isLoading: Boolean = true, val problem: Problem? = null, val isRefreshing: Boolean = false)

    private val around = MutableStateFlow(Around())
    private val release = store.releases.map { releases -> releases[target].orEmpty().firstOrNull { it.isThis } }.distinctUntilChanged()
    private val notes = release.map { release -> release?.let { blocksOf(it) } }
    val state: StateFlow<ReleaseState> = combine(release, notes, around) { release, notes, around ->
        ReleaseState(host, target.path, Part(release, around.isLoading, around.problem), notes, around.isRefreshing)
    }.stateIn(viewModelScope, whileShown, ReleaseState(host, target.path, Part(store.of(target).firstOrNull { it.isThis })))

    private val CodeRelease.isThis: Boolean get() = if (releaseId != null) id == releaseId else tagName == tag

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun blocksOf(release: CodeRelease): List<MarkdownBlock> {
        val repository = hosts.repository(target).getOrNull() ?: return emptyList()
        return documentOf(repository, "", release.body.orEmpty(), release.tagName, release.webUrl).blocks
    }

    private suspend fun load() {
        around.update { it.copy(isLoading = true, problem = null) }
        val fresh = ask { if (releaseId != null) releases.byId(it, releaseId) else releases.byTag(it, tag.orEmpty()) }
        val found = fresh.getOrNull()
        found?.let { store.remember(target, listOf(it)) }
        val problem = when {
            fresh is Outcome.Failure -> {
                fresh.error.toProblem(host)
            }

            found == null -> {
                AppError
                    .NotFound()
                    .toProblem(
                        host,
                    ).copy(text = UiText.of(Res.string.android_code_release_gone, host.displayName))
            }

            else -> {
                null
            }
        }
        around.update { it.copy(isLoading = false, problem = problem) }
    }

    fun refresh() {
        if (around.value.isRefreshing) return
        around.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            around.update { it.copy(isRefreshing = false) }
            track(AnalyticsAction.REFRESH, around.value.problem.outcome())
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }
}
