package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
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
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostWriteAccess
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTagDraft
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestion
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_new_tag_already_exists
import one.zerosixteen.stackconnect.core.resources.code_new_tag_failed
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.common.toProblem

enum class TagSource { BRANCH, COMMIT }

sealed interface NewTagPhase {
    data object Editing : NewTagPhase

    data object Creating : NewTagPhase

    data class Created(val name: String, val isAnnotated: Boolean, val branch: String, val sha: String) : NewTagPhase
}

@Immutable
data class NewTagState(
    val host: CodeHostKind,
    val branches: Part<List<RefRow>> = Part(),
    val branch: RefRow? = null,
    val source: TagSource = TagSource.BRANCH,
    val commits: Part<List<CommitRow>> = Part.idle(),
    val commit: CommitRow? = null,
    val isAnnotated: Boolean = true,
    val suggestions: CodeVersionSuggestions = CodeVersionSuggestions(),
    /** Of the name as it is; shown once the user tried to create the tag, or typed one that exists. */
    val nameIssue: CodeTagNameIssue? = null,
    val showsProblems: Boolean = false,
    /** A rule of the repository refused this name. */
    val isBlocked: Boolean = false,
    val isReadOnly: Boolean = false,
    val loadProblem: Problem? = null,
    val phase: NewTagPhase = NewTagPhase.Editing,
)

/** Creates a tag on the tip of a branch or on one of its last commits. */
class NewTagViewModel(target: RepositoryRef, hosts: CodeHosts, private val rules: CodeHostRules, tracker: AnalyticsTracker) :
    RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_NEW_TAG, target) {
    private val current = MutableStateFlow(NewTagState(host))
    val state: StateFlow<NewTagState> = current.asStateFlow()
    val name = TextFieldState()
    val message = TextFieldState()
    private var existing: List<String> = emptyList()
    private var suggestedMessage = ""

    /** The name a rule refused. The check of that same name may end after the answer of the host. */
    private var blockedName: String? = null

    init {
        load()
        viewModelScope.launch { hosts.newTokens(accountId).collect { load() } }
        viewModelScope.launch { snapshotFlow { name.text.toString() }.collectLatest(::nameChanged) }
    }

    fun load() {
        current.update { it.copy(branches = it.branches.loading(), loadProblem = null) }
        viewModelScope.launch {
            launch { loadBranches() }
            launch { loadTags() }
            launch {
                val isReadOnly =
                    ask { repository -> Outcome.Success(repositories.writeAccess(repository)) }.getOrNull() == CodeHostWriteAccess.READ_ONLY
                val wasRefused =
                    hosts.connection(accountId).getOrNull()?.let { CodeHostWrite.TAGS_AND_RELEASES in it.deniedWrites.value } == true
                current.update { it.copy(isReadOnly = isReadOnly || wasRefused) }
            }
        }
    }

    private suspend fun loadBranches() {
        val branches = ask { history.branches(it) }.map { list -> list.map { it.toRow() } }
        current.update { state ->
            state.copy(
                branches = state.branches.with(branches, host),
                branch = state.branch ?: branches.getOrNull()?.firstOrNull(),
                loadProblem = state.loadProblem ?: branches.errorOrNull()?.toProblem(host),
            )
        }
    }

    private suspend fun loadTags() {
        val tags = ask { history.tags(it, withDetails = false) }
        existing = tags.getOrNull().orEmpty().map { it.name }
        val suggestions = rules.versionSuggestions(existing)
        current.update { it.copy(suggestions = suggestions, loadProblem = it.loadProblem ?: tags.errorOrNull()?.toProblem(host)) }
        if (name.text.isEmpty()) suggestions.suggestions.firstOrNull()?.let { name.setTextAndPlaceCursorAtEnd(it.name) }
        nameChanged(name.text.toString())
    }

    private suspend fun nameChanged(name: String) {
        // Until the user writes a message it follows the name. It goes into the repository, so it is not translated.
        if (message.text.toString() == suggestedMessage) {
            suggestedMessage = if (name.isBlank()) "" else "Release ${name.trim()}"
            message.setTextAndPlaceCursorAtEnd(suggestedMessage)
        }
        val issue = rules.tagNameIssue(name.trim(), existing)
        // Somebody typed on while it was checked: what comes next says what is wrong.
        if (this.name.text.toString() != name) return
        current.update { it.copy(nameIssue = issue, isBlocked = it.isBlocked && name.trim() == blockedName) }
    }

    fun suggest(suggestion: CodeVersionSuggestion) {
        tap(
            AnalyticsButton.TAG_VERSION_SUGGESTION,
            details = mapOf(
                AnalyticsParameterKey.KIND to suggestion.bump.name
                    .lowercase()
                    .analytics,
            ),
        )
        name.setTextAndPlaceCursorAtEnd(suggestion.name)
    }

    fun setSource(source: TagSource) {
        current.update { it.copy(source = source) }
        if (source == TagSource.COMMIT && current.value.commits.value == null) loadCommits()
    }

    fun setBranch(branch: RefRow) {
        current.update { it.copy(branch = branch, commit = null, commits = Part.idle()) }
        if (current.value.source == TagSource.COMMIT) loadCommits()
    }

    private fun loadCommits() {
        val branch = current.value.branch ?: return
        current.update { it.copy(commits = it.commits.loading()) }
        viewModelScope.launch {
            val commits = ask { history.commits(it, branch.reference) }.map { page -> page.items.take(COMMITS).map { it.toRow() } }
            current.update {
                if (it.branch != branch) return@update it
                it.copy(commits = it.commits.with(commits, host), commit = it.commit ?: commits.getOrNull()?.firstOrNull())
            }
        }
    }

    fun setCommit(commit: CommitRow) = current.update { it.copy(commit = commit) }

    fun setAnnotated(isAnnotated: Boolean) = current.update { it.copy(isAnnotated = isAnnotated) }

    fun create() {
        val form = current.value
        val branch = form.branch
        val text = message.text.trim().toString()
        val isIncomplete =
            branch == null || (form.isAnnotated && text.isEmpty()) || (form.source == TagSource.COMMIT && form.commit == null)
        if (form.phase != NewTagPhase.Editing || form.isReadOnly) return
        val name = name.text.trim().toString()
        single {
            // Asked again: the last letter may have been typed a moment ago.
            val issue = rules.tagNameIssue(name, existing)
            current.update { it.copy(nameIssue = issue, showsProblems = true) }
            if (issue != null || isIncomplete) return@single
            current.update { it.copy(phase = NewTagPhase.Creating) }
            val tag = ask { repository ->
                val sha = when (form.source) {
                    TagSource.COMMIT -> Outcome.Success(form.commit?.sha.orEmpty())
                    TagSource.BRANCH -> tip(repository, branch)
                }
                when (sha) {
                    is Outcome.Success -> history.createTag(repository, CodeTagDraft(name, sha.value, text.takeIf { form.isAnnotated }))
                    is Outcome.Failure -> sha
                }
            }
            track(AnalyticsAction.CREATE_TAG, tag)
            when (tag) {
                is Outcome.Success -> current.update {
                    it.copy(phase = NewTagPhase.Created(tag.value.name, form.isAnnotated, branch.name, tag.value.commitSha.orEmpty()))
                }

                is Outcome.Failure -> refused(name, tag.error)
            }
        }
    }

    /** The commit a branch is at right now: somebody may have pushed while the form was open. */
    private suspend fun CodeHostConnection.tip(repository: CodeRepository, branch: RefRow): Outcome<String> =
        when (val page = history.commits(repository, branch.reference)) {
            is Outcome.Success -> {
                page.value.items
                    .firstOrNull()
                    ?.let { Outcome.Success(it.sha) } ?: Outcome.Failure(AppError.NotFound())
            }

            is Outcome.Failure -> {
                page
            }
        }

    private fun refused(name: String, error: AppError) {
        val reason = (error as? AppError.Refused)?.reason
        blockedName = name.takeIf { reason == AppError.Refused.Reason.BLOCKED_BY_RULE }
        current.update {
            it.copy(
                phase = NewTagPhase.Editing,
                isBlocked = reason == AppError.Refused.Reason.BLOCKED_BY_RULE,
                isReadOnly = error.lacksPermission,
            )
        }
        if (reason == AppError.Refused.Reason.BLOCKED_BY_RULE || error.lacksPermission) return
        val problem = error.toProblem(host, CodeHostErrors.Operation.CREATE_TAG).copy(title = Res.string.code_new_tag_failed)
        val isTaken = reason == AppError.Refused.Reason.DUPLICATE_NAME
        show(if (isTaken) problem.copy(text = UiText.of(Res.string.code_new_tag_already_exists)) else problem)
    }

    val hasChanges: Boolean
        get() = message.text.toString() != suggestedMessage ||
            current.value.suggestions.suggestions
                .none { it.name == name.text.toString() }

    private companion object {
        const val COMMITS = 10
    }
}
