package one.zerosixteen.stackconnect.feature.code.history

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffState
import one.zerosixteen.stackconnect.feature.code.diff.FileStepperViewModel

/** The changes of one file of a commit, and the way through the others. */
class CommitFileViewModel(
    target: RepositoryRef,
    private val sha: String,
    path: String,
    hosts: CodeHosts,
    private val store: HistoryStore,
    tracker: AnalyticsTracker,
) : FileStepperViewModel(hosts, tracker, AnalyticsScreen.CODE_FILE_DIFF, target, path) {
    val state: StateFlow<FileDiffState> get() = files.state

    init {
        open()
    }

    override fun open() {
        files.loading()
        viewModelScope.launch {
            when (val commit = store.detail(target, sha)) {
                is Outcome.Success -> files.setFiles(commit.value.files, commit.value.commit.webUrl)
                is Outcome.Failure -> files.fail(commit.error.toProblem(host))
            }
        }
    }

    override suspend fun compare(file: CodeFileChange): Outcome<CodeDiff> = when (val commit = store.detail(target, sha)) {
        is Outcome.Success -> ask { history.commitFileDiff(it, commit.value, file) }
        is Outcome.Failure -> commit
    }
}
