package one.zerosixteen.stackconnect.feature.code.browsing

import kotlinx.coroutines.flow.MutableStateFlow
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import java.util.concurrent.ConcurrentHashMap

/** The branch or tag each open repository is browsed at: its home, its branches and its tags share it. */
class RefSelections {
    private val selected = ConcurrentHashMap<RepositoryRef, MutableStateFlow<CodeRef?>>()

    /** `null` is the default branch. */
    fun of(target: RepositoryRef): MutableStateFlow<CodeRef?> = selected.getOrPut(target) { MutableStateFlow(null) }

    /** The repository was left: the next visit starts at its default branch. */
    fun forget(target: RepositoryRef) {
        of(target).value = null
    }
}

/** What shows of a repository at [selected], or at its default branch; `null` for an empty repository. */
internal fun CodeRepository.reference(selected: CodeRef?): CodeRef? = selected ?: defaultBranch?.let { CodeRef(it, CodeRefKind.BRANCH) }
