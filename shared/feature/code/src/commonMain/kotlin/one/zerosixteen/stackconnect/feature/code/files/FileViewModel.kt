package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.material3.Text
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.model.CodeFileBody
import one.zerosixteen.stackconnect.core.model.CodeFileContent
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryDocument
import one.zerosixteen.stackconnect.feature.code.browsing.documentOf
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel

/** What shows of a file. */
@Immutable
sealed interface FileContent {
    val webUrl: String?

    /** @param document the same text as Markdown, for a file that is. */
    data class Text(val text: String, val lines: DiffRows, val document: RepositoryDocument?, override val webUrl: String?) : FileContent

    /** A picture the app can draw. */
    data class Picture(override val webUrl: String?) : FileContent

    data class NotShown(val isTooLarge: Boolean, override val webUrl: String?) : FileContent
}

@Immutable
data class FileState(
    val host: CodeHostKind,
    val reference: CodeRef,
    val path: String,
    val content: Part<FileContent> = Part(),
    val wrapsLines: Boolean = false,
    /** Of a Markdown file: its text as it was written. */
    val showsSource: Boolean = false,
)

class FileViewModel(
    target: RepositoryRef,
    private val reference: CodeRef,
    private val path: String,
    hosts: CodeHosts,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_FILE, target) {
    private val current = MutableStateFlow(FileState(host, reference, path))
    val state: StateFlow<FileState> = current.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load(): Outcome<FileContent> {
        current.update { it.copy(content = it.content.loading()) }
        val content = ask { repository -> contents.file(repository, path, reference).map { read(repository, it) } }
        current.update { it.copy(content = it.content.with(content, host)) }
        return content
    }

    private suspend fun read(repository: CodeRepository, file: CodeFileContent): FileContent {
        val extension = path.substringAfterLast('.', "").lowercase()
        return when (val body = file.body) {
            is CodeFileBody.Text -> {
                val lines = withContext(Dispatchers.Default) { DiffRows.ofText(body.text).highlighted(path) }
                val document = if (extension in markdown) documentOf(repository, path, body.text, reference.name, file.webUrl) else null
                FileContent.Text(body.text, lines, document, file.webUrl)
            }

            CodeFileBody.Binary -> {
                if (extension in pictures) FileContent.Picture(file.webUrl) else FileContent.NotShown(isTooLarge = false, file.webUrl)
            }

            CodeFileBody.TooLarge -> {
                FileContent.NotShown(isTooLarge = true, file.webUrl)
            }
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { track(AnalyticsAction.REFRESH, load()) }
    }

    fun toggleWrap() = current.update { it.copy(wrapsLines = !it.wrapsLines) }

    fun showSource(isOn: Boolean) = current.update { it.copy(showsSource = isOn) }

    private companion object {
        val markdown = setOf("md", "markdown")
    }
}

/** What Android and the desktop draw on their own. */
internal val pictures = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
