package one.zerosixteen.stackconnect.feature.code.diff

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.feature.code.common.Problem

/** The files of one change, one at a time, and the way from one to the next. Each is compared once. */
internal class FileStepper(
    private val scope: CoroutineScope,
    private val host: CodeHostKind,
    /** The file to show first. */
    private val path: String,
    private val compare: suspend (CodeFileChange) -> Outcome<CodeDiff>,
) {
    private val current = MutableStateFlow(FileDiffState(host))
    private val contents = mutableMapOf<String, DiffContent>()
    private var files: List<CodeFileChange> = emptyList()
    private var job: Job? = null
    val state: StateFlow<FileDiffState> = current.asStateFlow()
    val hasFiles: Boolean get() = files.isNotEmpty()

    fun loading() = current.update { it.copy(content = DiffContent.Loading) }

    fun fail(problem: Problem) = current.update { it.copy(content = DiffContent.Failed(problem)) }

    /** The file on screen stays when more of them are known. */
    fun setFiles(files: List<CodeFileChange>, webUrl: String?) {
        val shown = current.value.file?.path
        this.files = files
        current.update { it.copy(total = files.size, webUrl = webUrl) }
        val index = files.indexOfFirst { it.path == (shown ?: path) || it.previousPath == (shown ?: path) }.coerceAtLeast(0)
        if (shown == null || files.getOrNull(index)?.path != shown) show(index) else current.update { it.copy(index = index) }
    }

    private fun show(index: Int) {
        val file = files.getOrNull(index)
        if (file == null) {
            current.update { it.copy(content = DiffContent.Unchanged) }
            return
        }
        val known = contents[file.path]
        current.update { it.copy(file = file, index = index, content = known ?: DiffContent.Loading) }
        if (known != null) return
        job?.cancel()
        job = scope.launch {
            val content = compare(file).content(file, host)
            if (content !is DiffContent.Failed) contents[file.path] = content
            current.update { if (it.file?.path == file.path) it.copy(content = content) else it }
        }
    }

    /** After the last file comes the first. */
    fun step(by: Int) {
        if (files.size > 1) show((current.value.index + by).mod(files.size))
    }

    fun again() = show(current.value.index)

    fun setWrapsLines(wraps: Boolean) = current.update { it.copy(wrapsLines = wraps) }

    fun setOnlyChanges(only: Boolean) = current.update { it.copy(showsOnlyChanges = only) }
}
