package one.zerosixteen.stackconnect.feature.code.merge

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.offersMergeBypass
import one.zerosixteen.stackconnect.core.providers.codehosts.takesMessage
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.pulls.MergeProgress
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies
import one.zerosixteen.stackconnect.feature.code.review.isHeadChanged
import one.zerosixteen.stackconnect.feature.code.review.isOpen
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

sealed interface MergePhase {
    data object Editing : MergePhase

    data object Merging : MergePhase

    /** The host took it, and makes it when it can. */
    data class InProgress(val progress: MergeProgress) : MergePhase

    data class Merged(val isBranchDeleted: Boolean) : MergePhase
}

@Immutable
data class MergeState(
    val host: CodeHostKind,
    val number: Int,
    val detail: Part<CodePullRequestDetail> = Part(),
    val readiness: List<ReadyRow> = emptyList(),
    val method: CodeMergeMethod = CodeMergeMethod.MERGE,
    val offersBypass: Boolean = false,
    val bypasses: Boolean = false,
    val deletesBranch: Boolean = false,
    /** This token was refused before. */
    val isReadOnly: Boolean = false,
    val showsReasonNeeded: Boolean = false,
    val isHeadChanged: Boolean = false,
    val phase: MergePhase = MergePhase.Editing,
) {
    val canMerge: Boolean get() = detail.value?.let { it.isOpen && (it.mergeability.blocks.isEmpty() || bypasses) } == true

    /** GitHub deletes it on its own when the repository says so. */
    val isDeletionManaged: Boolean get() = host == CodeHostKind.GITHUB && detail.value?.deletesSourceBranchByDefault == true

    /** The branch of a fork belongs to someone else. */
    val offersDeletion: Boolean get() = detail.value?.let { !it.isFromFork && it.sourceBranch.isNotBlank() } == true
}

class MergeDependencies(val pulls: PullDependencies, val repositories: CodeRepositoryRepository, val clock: Clock)

/** Merges a pull request, once: what it needs, how, and with which words. */
class MergeViewModel(
    target: RepositoryRef,
    val number: Int,
    hosts: CodeHosts,
    private val dependencies: MergeDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_MERGE, target) {
    private data class Form(
        val method: CodeMergeMethod? = null,
        val bypasses: Boolean = false,
        val deletesBranch: Boolean? = null,
        val isReadOnly: Boolean = false,
        val showsReasonNeeded: Boolean = false,
        val isHeadChanged: Boolean = false,
        val isBypassRefused: Boolean = false,
        val phase: MergePhase = MergePhase.Editing,
    )

    private val store = dependencies.pulls.store
    private val pull = store.of(target, number)
    private val form = MutableStateFlow(Form(isBypassRefused = !store.offersBypass(accountId)))
    private var prefilled = MergeMessage("")
    val title = TextFieldState()
    val body = TextFieldState()
    val bypassReason = TextFieldState()
    val state: StateFlow<MergeState> = combine(pull.detail, pull.checks, pull.reviewers, form) { detail, checks, reviewers, form ->
        val pull = detail.value
        MergeState(
            host,
            number,
            detail,
            pull?.readiness(host, checks, reviewers.orEmpty()).orEmpty(),
            form.method ?: pull?.method ?: CodeMergeMethod.MERGE,
            pull?.offersMergeBypass(host) == true && !form.isBypassRefused,
            form.bypasses,
            form.deletesBranch ?: (pull?.deletesSourceBranchByDefault == true),
            form.isReadOnly,
            form.showsReasonNeeded,
            form.isHeadChanged,
            form.phase,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MergeState(host, number))

    init {
        viewModelScope.launch {
            if (pull.detail.value.value == null) {
                val _ = pull.readDetail()
            }
            prefill()
        }
        viewModelScope.launch {
            val denied = hosts.connection(accountId).getOrNull()?.deniedWrites ?: return@launch
            denied.collect { writes -> form.update { it.copy(isReadOnly = CodeHostWrite.MERGE in writes) } }
        }
    }

    private val CodePullRequestDetail.method: CodeMergeMethod?
        get() = defaultMergeMethod ?: allowedMergeMethods.firstOrNull()

    /** What the person wrote stays when they pick another method. */
    private fun prefill() {
        val detail = pull.detail.value.value ?: return
        val next = detail.message(target, form.value.method ?: detail.method ?: CodeMergeMethod.MERGE)
        if (title.text.toString() == prefilled.title) title.setTextAndPlaceCursorAtEnd(next.title)
        if (body.text.toString() == prefilled.body) body.setTextAndPlaceCursorAtEnd(next.body)
        prefilled = next
    }

    fun setMethod(method: CodeMergeMethod) {
        tap(AnalyticsButton.MERGE_METHOD, details = mapOf(AnalyticsParameterKey.METHOD to method.key.analytics))
        form.update { it.copy(method = method) }
        prefill()
    }

    fun setBypasses(bypasses: Boolean) = form.update { it.copy(bypasses = bypasses, showsReasonNeeded = false) }

    fun setDeletesBranch(deletes: Boolean) {
        tap(AnalyticsButton.DELETE_BRANCH, details = mapOf(AnalyticsParameterKey.ENABLED to deletes.analytics))
        form.update { it.copy(deletesBranch = deletes) }
    }

    /** Whether the form is complete: Azure DevOps wants to know why its policies are skipped. */
    fun checkReason(): Boolean {
        val isMissing = host == CodeHostKind.AZURE_DEV_OPS && form.value.bypasses && bypassReason.text.isBlank()
        form.update { it.copy(showsReasonNeeded = isMissing) }
        return !isMissing
    }

    fun merge() {
        val state = state.value
        val detail = state.detail.value ?: return
        val isReady = state.canMerge && state.phase == MergePhase.Editing && !isWriting.value
        if (!isReady || !checkReason()) return
        val choice = mapOf(
            AnalyticsParameterKey.METHOD to state.method.key.analytics,
            AnalyticsParameterKey.BYPASS to state.bypasses.analytics,
        )
        tap(AnalyticsButton.CONFIRM_MERGE, details = choice)
        form.update { it.copy(phase = MergePhase.Merging) }
        val deletes = state.offersDeletion && state.deletesBranch
        val options = CodeMergeOptions(
            state.method,
            title = title.text.toString().takeIf { host.hasMergeTitle && state.method.takesMessage && it != prefilled.title },
            commitMessage = when {
                !state.method.takesMessage -> null
                host.hasMergeTitle -> body.text.toString().takeIf { it != prefilled.body }
                else -> title.text.toString().takeIf { it != prefilled.title }
            },
            deleteSourceBranch = deletes && !state.isDeletionManaged,
            expectedHeadSha = detail.headSha,
            bypassRules = state.bypasses,
            bypassReason = bypassReason.text
                .toString()
                .trim()
                .ifEmpty { null },
        )
        write(
            CodeHostWrite.MERGE,
            AnalyticsAction.MERGE_PULL_REQUEST,
            Operation.MERGE,
            choice + (AnalyticsParameterKey.KIND to host.raw.analytics),
            onFailure = { form.update { it.copy(phase = MergePhase.Editing) } },
            // Never sent again without knowing: a second merge of the same branch would be another change.
            recover = { if (pull.readDetail().getOrNull()?.state == CodePullRequestState.MERGED) Outcome.Success(Unit) else null },
            handles = ::handle,
            change = { pullRequests.merge(it, detail, options) },
        ) { merged(detail, deletes) }
    }

    private suspend fun merged(detail: CodePullRequestDetail, isBranchDeleted: Boolean) {
        store.recordMerge(target, detail, dependencies.clock.now())
        pull.setMergeProgress(null)
        pull.change { it.copy(state = CodePullRequestState.MERGED) }
        form.update { it.copy(phase = MergePhase.Merged(isBranchDeleted)) }
        val _ = dependencies.repositories.recordMerge(accountId, hosts.current(target).id)
    }

    private fun handle(error: AppError): Boolean {
        val reason = (error as? AppError.Refused)?.reason
        when (reason) {
            AppError.Refused.Reason.HEAD_CHANGED -> {
                form.update { it.copy(isHeadChanged = true) }
            }

            AppError.Refused.Reason.MERGE_STILL_PROCESSING -> {
                wait(MergeProgress.PROCESSING)
            }

            AppError.Refused.Reason.MERGE_QUEUED -> {
                wait(MergeProgress.QUEUED)
            }

            AppError.Refused.Reason.BYPASS_UNSUPPORTED -> {
                store.bypassRefused(accountId)
                form.update { it.copy(isBypassRefused = true, bypasses = false) }
                return false
            }

            else -> {
                return false
            }
        }
        return true
    }

    /** A merge that is being made ends soon: it is looked at for a while. A queue takes as long as it takes. */
    private fun wait(progress: MergeProgress) {
        pull.setMergeProgress(progress)
        form.update { it.copy(phase = MergePhase.InProgress(progress)) }
        if (progress != MergeProgress.PROCESSING) return
        val deletes = state.value.offersDeletion && state.value.deletesBranch
        viewModelScope.launch {
            repeat(LOOKS) {
                delay(BETWEEN_LOOKS)
                val detail = pull.readDetail().getOrNull()
                if (detail?.state == CodePullRequestState.MERGED) {
                    merged(detail, deletes)
                    return@launch
                }
            }
        }
    }

    /** The person looks at what was pushed before they decide again. */
    fun reload() {
        form.update { it.copy(isHeadChanged = false, bypasses = false) }
        viewModelScope.launch {
            val _ = pull.readDetail()
            launch { pull.openFiles() }
            launch { pull.readChecks(dependencies.pulls.checks) }
            prefill()
        }
    }

    fun dismissHeadChanged() = form.update { it.copy(isHeadChanged = false) }

    private companion object {
        const val LOOKS = 10
        val BETWEEN_LOOKS = 3.seconds
    }
}
