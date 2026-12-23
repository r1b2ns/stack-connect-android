package one.zerosixteen.stackconnect.feature.code.history

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.diff.DiffContent
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffState
import one.zerosixteen.stackconnect.feature.code.diff.content

/** The changes of one file of a commit, and the way through the others. Each is worked out once. */
class CommitFileViewModel(
    target: RepositoryRef,
    private val sha: String,
    private val path: String,
    hosts: CodeHosts,
    private val store: HistoryStore,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_FILE_DIFF, target) {
    private val current = MutableStateFlow(FileDiffState(host))
    private val contents = mutableMapOf<Int, DiffContent>()
    private var commit: CodeCommitDetail? = null
    private var job: Job? = null
    val state: StateFlow<FileDiffState> = current.asStateFlow()

    init {
        open()
    }

    private fun open() {
        current.update { it.copy(content = DiffContent.Loading) }
        viewModelScope.launch {
            when (val found = store.detail(target, sha)) {
                is Outcome.Failure -> {
                    current.update { it.copy(content = DiffContent.Failed(found.error.toProblem(host))) }
                }

                is Outcome.Success -> {
                    commit = found.value
                    current.update { it.copy(total = found.value.files.size, webUrl = found.value.commit.webUrl) }
                    show(
                        found.value.files
                            .indexOfFirst { it.path == path }
                            .coerceAtLeast(0),
                    )
                }
            }
        }
    }

    private fun show(index: Int) {
        val commit = commit ?: return
        val file = commit.files.getOrNull(index)
        if (file == null) {
            current.update { it.copy(content = DiffContent.Unchanged) }
            return
        }
        current.update { it.copy(file = file, index = index, content = contents[index] ?: DiffContent.Loading) }
        if (index in contents) return
        job?.cancel()
        job = viewModelScope.launch {
            val content = ask { history.commitFileDiff(it, commit, file) }.content(file, host)
            if (content !is DiffContent.Failed) contents[index] = content
            current.update { if (it.index == index) it.copy(content = content) else it }
        }
    }

    fun step(by: Int) {
        val total = current.value.total
        if (total < 2) return
        tap(if (by > 0) AnalyticsButton.NEXT_FILE else AnalyticsButton.PREVIOUS_FILE)
        show((current.value.index + by).mod(total))
    }

    fun setWrapsLines(wraps: Boolean) {
        tap(AnalyticsButton.WRAP_LINES, details = mapOf(AnalyticsParameterKey.ENABLED to wraps.analytics))
        current.update { it.copy(wrapsLines = wraps) }
    }

    fun setOnlyChanges(only: Boolean) {
        tap(AnalyticsButton.ONLY_CHANGES, details = mapOf(AnalyticsParameterKey.ENABLED to only.analytics))
        current.update { it.copy(showsOnlyChanges = only) }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        if (commit == null) open() else show(current.value.index)
    }
}
