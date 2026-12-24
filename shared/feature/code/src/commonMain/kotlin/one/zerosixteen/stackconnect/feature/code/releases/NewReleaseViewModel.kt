package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostWriteAccess
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseDraft
import one.zerosixteen.stackconnect.core.model.CodeReleaseLink
import one.zerosixteen.stackconnect.core.model.CodeReleaseNotesRequest
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestion
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_release_notes_replaced
import one.zerosixteen.stackconnect.core.resources.code_new_release_failed
import one.zerosixteen.stackconnect.core.resources.code_new_release_notes_failed
import one.zerosixteen.stackconnect.core.resources.code_new_tag_already_exists
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.common.page
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.toRow
import one.zerosixteen.stackconnect.feature.code.review.notes
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

enum class ReleaseStep { TAG, NOTES, OPTIONS, REVIEW }

enum class TagMode { NEW, EXISTING }

sealed interface NewReleasePhase {
    data object Editing : NewReleasePhase

    data object Publishing : NewReleasePhase

    data class Published(val release: CodeRelease) : NewReleasePhase
}

/** What GitHub or GitLab can do with a release, beside its tag and its notes. */
@Immutable
data class ReleaseExtras(
    val isDraft: Boolean = false,
    val isPrerelease: Boolean = false,
    val makesLatest: Boolean = true,
    val isScheduled: Boolean = false,
    val date: Instant,
    val isDateInPast: Boolean = false,
    val milestones: List<String> = emptyList(),
    val chosenMilestones: Set<String> = emptySet(),
    val links: List<CodeReleaseLink> = emptyList(),
) {
    val isLatest: Boolean get() = makesLatest && !isDraft && !isPrerelease
}

@Immutable
data class NewReleaseState(
    val host: CodeHostKind,
    val path: String,
    val step: ReleaseStep = ReleaseStep.TAG,
    val mode: TagMode = TagMode.NEW,
    /** Of the new tag, without spaces around. */
    val newName: String = "",
    val nameIssue: CodeTagNameIssue? = null,
    val suggestions: CodeVersionSuggestions = CodeVersionSuggestions(),
    val branches: Part<List<RefRow>> = Part(),
    val branch: RefRow? = null,
    val tags: Part<List<RefRow>> = Part(),
    val tag: RefRow? = null,
    val showsProblems: Boolean = false,
    /** The tag the notes start from. */
    val previous: RefRow? = null,
    val hasGenerated: Boolean = false,
    val isGenerating: Boolean = false,
    val extras: ReleaseExtras,
    /** A rule of the repository refused this tag. */
    val isBlocked: Boolean = false,
    val isReadOnly: Boolean = false,
    val webUrl: String? = null,
    val phase: NewReleasePhase = NewReleasePhase.Editing,
) {
    val tagName: String get() = if (mode == TagMode.NEW) newName else tag?.name.orEmpty()
    val freeTags: List<RefRow> get() = tags.value.orEmpty().filterNot { it.hasRelease }
    val otherTags: List<RefRow> get() = tags.value.orEmpty().filterNot { it.name == tagName }
    val loadProblem: Problem? get() = branches.problem ?: tags.problem
}

/** Four steps to a release. The last one says what will be published: it is the confirmation. */
class NewReleaseViewModel(
    target: RepositoryRef,
    tag: String?,
    hosts: CodeHosts,
    private val store: ReleaseStore,
    private val rules: CodeHostRules,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_NEW_RELEASE, target) {
    private val current = MutableStateFlow(
        NewReleaseState(
            host,
            target.path,
            mode = if (tag == null) TagMode.NEW else TagMode.EXISTING,
            tag = tag?.let { RefRow(CodeRef(it, CodeRefKind.TAG)) },
            extras = ReleaseExtras(date = tomorrow()),
        ),
    )
    val state: StateFlow<NewReleaseState> = current.asStateFlow()
    val name = TextFieldState()
    val message = TextFieldState()
    val title = TextFieldState()
    val notes = TextFieldState()
    private var suggestedTitle = ""
    private var suggestedName = ""
    private var generated = ""
    private var chosePrevious = false

    val hasChanges: Boolean
        get() = current.value.step != ReleaseStep.TAG || name.text.toString() != suggestedName || message.text.isNotEmpty() ||
            notes.text.isNotEmpty()

    init {
        load()
        viewModelScope.launch { hosts.newTokens(accountId).collect { load() } }
        viewModelScope.launch { snapshotFlow { name.text.toString() }.collectLatest(::nameChanged) }
    }

    /** The first step is the screen itself, which is counted already. */
    fun stepShown(step: ReleaseStep) {
        if (step == ReleaseStep.TAG) return
        tracker.track(AnalyticsEvent.screenView(screen, mapOf(AnalyticsParameterKey.STEP to (step.ordinal + 1).toString().analytics)))
    }

    private fun changeExtras(change: ReleaseExtras.() -> ReleaseExtras) = current.update { it.copy(extras = it.extras.change()) }

    fun load() {
        current.update { it.copy(branches = it.branches.loading(), tags = it.tags.loading()) }
        viewModelScope.launch {
            launch { loadBranches() }
            launch { loadTags() }
            launch {
                val milestones = ask { releases.milestones(it) }.getOrNull().orEmpty()
                changeExtras { copy(milestones = milestones) }
            }
            launch {
                val url = hosts.repository(target).getOrNull()?.page(gitHub = "releases", gitLab = "releases", azure = null)
                current.update { it.copy(webUrl = url) }
            }
            launch {
                val access = ask { repository -> Outcome.Success(repositories.writeAccess(repository)) }.getOrNull()
                val denied = hosts
                    .connection(accountId)
                    .getOrNull()
                    ?.deniedWrites
                    ?.value
                    .orEmpty()
                val isReadOnly = access == CodeHostWriteAccess.READ_ONLY || CodeHostWrite.TAGS_AND_RELEASES in denied
                current.update { it.copy(isReadOnly = isReadOnly) }
            }
        }
    }

    private suspend fun loadBranches() {
        val branches = ask { history.branches(it) }.map { list -> list.map { it.toRow() } }
        current.update {
            it.copy(branches = it.branches.with(branches, host), branch = it.branch ?: branches.getOrNull()?.firstOrNull())
        }
    }

    private suspend fun loadTags() {
        val tags = ask { history.tags(it, withDetails = true) }.map { list -> list.map { it.toRow() } }
        val suggestions = rules.versionSuggestions(tags.getOrNull().orEmpty().map { it.name })
        current.update { state ->
            val rows = tags.getOrNull().orEmpty()
            val tag = rows.firstOrNull { it.name == state.tag?.name } ?: state.tag ?: rows.firstOrNull { !it.hasRelease }
            state.copy(tags = state.tags.with(tags, host), tag = tag, suggestions = suggestions)
        }
        if (name.text.isEmpty()) {
            suggestedName = suggestions.suggestions
                .firstOrNull()
                ?.name
                .orEmpty()
            name.setTextAndPlaceCursorAtEnd(suggestedName)
        }
        nameChanged(name.text.toString())
    }

    private fun existing(): List<String> = current.value.tags.value
        .orEmpty()
        .map { it.name }

    private suspend fun nameChanged(name: String) {
        val issue = rules.tagNameIssue(name.trim(), existing())
        // Somebody typed on while it was checked: what comes next says what is wrong.
        if (this.name.text.toString() != name) return
        current.update {
            // The same name checked again is still the one the host refused.
            it.copy(newName = name.trim(), nameIssue = issue, isBlocked = it.isBlocked && it.newName == name.trim())
        }
        followTag()
    }

    /** Until the user writes a title, it is the tag. */
    private fun followTag() {
        if (title.text.toString() != suggestedTitle) return
        suggestedTitle = current.value.tagName
        title.setTextAndPlaceCursorAtEnd(suggestedTitle)
    }

    fun suggest(suggestion: CodeVersionSuggestion) {
        val bump = suggestion.bump.name
            .lowercase()
            .analytics
        tap(AnalyticsButton.TAG_VERSION_SUGGESTION, details = mapOf(AnalyticsParameterKey.KIND to bump))
        name.setTextAndPlaceCursorAtEnd(suggestion.name)
    }

    fun setMode(mode: TagMode) {
        current.update { it.copy(mode = mode, showsProblems = false, isBlocked = false) }
        followTag()
    }

    fun setBranch(branch: RefRow) = current.update { it.copy(branch = branch) }

    fun setTag(tag: RefRow) {
        current.update { it.copy(tag = tag, isBlocked = false) }
        followTag()
    }

    fun setPrevious(tag: RefRow?) {
        chosePrevious = true
        current.update { it.copy(previous = tag) }
    }

    fun setDraft(isOn: Boolean) = changeExtras { copy(isDraft = isOn) }

    fun setPrerelease(isOn: Boolean) = changeExtras { copy(isPrerelease = isOn) }

    fun setLatest(isOn: Boolean) = changeExtras { copy(makesLatest = isOn) }

    fun setScheduled(isOn: Boolean) = changeExtras { copy(isScheduled = isOn, isDateInPast = false) }

    fun setDate(date: Instant) = changeExtras { copy(date = date, isDateInPast = date <= Clock.System.now()) }

    fun toggleMilestone(milestone: String) = changeExtras {
        copy(chosenMilestones = if (milestone in chosenMilestones) chosenMilestones - milestone else chosenMilestones + milestone)
    }

    fun addLink(link: CodeReleaseLink) {
        tap(AnalyticsButton.ADD_RELEASE_LINK)
        changeExtras { copy(links = links + link) }
    }

    fun removeLink(link: CodeReleaseLink) = changeExtras { copy(links = links - link) }

    fun back() = current.update {
        if (it.phase == NewReleasePhase.Publishing) it else it.copy(step = ReleaseStep.entries[(it.step.ordinal - 1).coerceAtLeast(0)])
    }

    fun next() {
        when (current.value.step) {
            ReleaseStep.TAG -> {
                viewModelScope.launch { leaveTag() }
            }

            ReleaseStep.NOTES -> {
                current.update { it.copy(step = ReleaseStep.OPTIONS) }
            }

            ReleaseStep.OPTIONS -> {
                current.value.extras.let { if (it.isScheduled) setDate(it.date) }
                if (!current.value.extras.isDateInPast) current.update { it.copy(step = ReleaseStep.REVIEW) }
            }

            ReleaseStep.REVIEW -> {
                publish()
            }
        }
    }

    private suspend fun leaveTag() {
        // Read again: the last letter may have been typed a moment ago.
        nameChanged(name.text.toString())
        val form = current.value
        val isComplete = if (form.mode == TagMode.NEW) form.nameIssue == null && form.branch != null else form.tag != null
        if (!isComplete) {
            current.update { it.copy(showsProblems = true) }
            return
        }
        val previous = if (chosePrevious) null else rules.previousTag(form.tagName, existing())
        current.update { state ->
            state.copy(
                step = ReleaseStep.NOTES,
                previous = if (chosePrevious) {
                    state.previous?.takeIf { it.name != form.tagName }
                } else {
                    state.otherTags.firstOrNull { it.name == previous }
                },
            )
        }
    }

    /** GitHub writes them; for GitLab the app lists the commits. */
    fun generate() {
        val form = current.value
        if (form.isGenerating || form.isReadOnly) return
        current.update { it.copy(isGenerating = true) }
        val target = form.branch?.name?.takeIf { form.mode == TagMode.NEW }
        viewModelScope.launch {
            val text = ask { repository ->
                if (host == CodeHostKind.GITHUB) {
                    releases.generateNotes(repository, CodeReleaseNotesRequest(form.tagName, target, form.previous?.name))
                } else {
                    history
                        .commitsBetween(repository, form.previous?.name, target ?: form.tagName)
                        .map { rules.releaseNotes(it, form.previous?.name) }
                }
            }
            track(AnalyticsAction.GENERATE_RELEASE_NOTES, text)
            when (text) {
                is Outcome.Success -> replaceNotes(text.value)
                is Outcome.Failure -> show(text.error.toProblem(host).copy(title = Res.string.code_new_release_notes_failed))
            }
            current.update { it.copy(isGenerating = false, hasGenerated = it.hasGenerated || text is Outcome.Success) }
        }
    }

    /** What the user wrote is not lost: the snackbar brings it back. */
    private fun replaceNotes(text: String) {
        val before = notes.text.toString()
        notes.setTextAndPlaceCursorAtEnd(text)
        if (before.isNotBlank() && before != generated) {
            offer(UiText.of(Res.string.android_code_release_notes_replaced), UiText.of(Res.string.now_card_undo)) {
                notes.setTextAndPlaceCursorAtEnd(before)
            }
        }
        generated = text
    }

    private fun publish() {
        val form = current.value
        val extras = form.extras
        if (form.phase != NewReleasePhase.Editing || form.isReadOnly || isWriting.value) return
        if (extras.isScheduled && extras.date <= Clock.System.now()) {
            changeExtras { copy(isDateInPast = true) }
            current.update { it.copy(step = ReleaseStep.OPTIONS) }
            return
        }
        val isGitHub = host == CodeHostKind.GITHUB
        val draft = CodeReleaseDraft(
            tagName = form.tagName,
            newTagTarget = form.branch?.name?.takeIf { form.mode == TagMode.NEW },
            name = title.text
                .toString()
                .trim()
                .ifEmpty { form.tagName },
            notes = notes.text.toString().trim(),
            isDraft = isGitHub && extras.isDraft,
            isPrerelease = isGitHub && extras.isPrerelease,
            makeLatest = isGitHub && extras.isLatest,
            tagMessage = message.text
                .toString()
                .trim()
                .takeIf { !isGitHub && form.mode == TagMode.NEW && it.isNotEmpty() },
            milestones = extras.chosenMilestones.toList(),
            releasedAt = extras.date.takeIf { !isGitHub && extras.isScheduled },
            links = extras.links,
        )
        val mode = when {
            draft.isDraft -> "draft"
            draft.isPrerelease -> "prerelease"
            draft.releasedAt != null -> "scheduled"
            else -> "published"
        }
        current.update { it.copy(phase = NewReleasePhase.Publishing) }
        write(
            CodeHostWrite.TAGS_AND_RELEASES,
            AnalyticsAction.CREATE_RELEASE,
            Operation.CREATE_TAG,
            mapOf(AnalyticsParameterKey.MODE to mode.analytics),
            onFailure = ::refused,
            recover = { made(draft) },
            handles = { true },
            change = { releases.create(it, draft) },
        ) { release ->
            store.created(target, release)
            current.update { it.copy(phase = NewReleasePhase.Published(release)) }
        }
    }

    /** After an answer that never came. A draft has no tag to be found by: it is on the list of who can write. */
    private suspend fun made(draft: CodeReleaseDraft): Outcome<CodeRelease>? {
        val release = if (draft.isDraft) {
            ask { releases.list(it) }
                .getOrNull()
                ?.items
                ?.firstOrNull { it.isDraft && it.tagName == draft.tagName && it.name == draft.name && it.body.orEmpty() == draft.notes }
        } else {
            ask { releases.byTag(it, draft.tagName) }.getOrNull()
        }
        return release?.let { Outcome.Success(it) }
    }

    private fun refused(error: AppError) {
        val reason = (error as? AppError.Refused)?.reason
        val isBlocked = reason == AppError.Refused.Reason.BLOCKED_BY_RULE
        current.update {
            it.copy(phase = NewReleasePhase.Editing, isBlocked = isBlocked, isReadOnly = it.isReadOnly || error.lacksPermission)
        }
        if (isBlocked || error.lacksPermission) return
        val problem = error.toProblem(host, Operation.CREATE_TAG).copy(title = Res.string.code_new_release_failed)
        val isTaken = reason == AppError.Refused.Reason.DUPLICATE_NAME
        show(if (isTaken) problem.copy(text = UiText.of(Res.string.code_new_tag_already_exists)) else problem)
    }

    private companion object {
        fun tomorrow(): Instant = LocalDate
            .now()
            .plusDays(1)
            .atTime(MORNING, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toKotlinInstant()

        const val MORNING = 10
    }
}
