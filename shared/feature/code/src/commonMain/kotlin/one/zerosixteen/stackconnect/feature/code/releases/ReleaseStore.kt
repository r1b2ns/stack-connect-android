package one.zerosixteen.stackconnect.feature.code.releases

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef

/** What the screens of the releases share while the app runs. */
class ReleaseStore {
    private val known = MutableStateFlow<Map<RepositoryRef, List<CodeRelease>>>(emptyMap())
    private val news = MutableSharedFlow<RepositoryRef>(extraBufferCapacity = 16)
    val releases: StateFlow<Map<RepositoryRef, List<CodeRelease>>> = known.asStateFlow()

    /** Repositories with a new release. */
    val changes: SharedFlow<RepositoryRef> = news.asSharedFlow()

    fun of(target: RepositoryRef): List<CodeRelease> = known.value[target].orEmpty()

    /** One release read alone does not know whether it is the latest: what a list said stays. */
    fun remember(target: RepositoryRef, releases: List<CodeRelease>, isList: Boolean = false) = known.update { old ->
        val before = old[target].orEmpty()
        val fresh = releases.map { release ->
            val wasLatest = !isList && before.any { it.id == release.id && it.isLatest }
            release.copy(isLatest = release.isLatest || wasLatest)
        }
        val ids = fresh.map { it.id }.toSet()
        old + (target to fresh + before.filterNot { it.id in ids })
    }

    fun created(target: RepositoryRef, release: CodeRelease) {
        remember(target, listOf(release))
        val _ = news.tryEmit(target)
    }
}
