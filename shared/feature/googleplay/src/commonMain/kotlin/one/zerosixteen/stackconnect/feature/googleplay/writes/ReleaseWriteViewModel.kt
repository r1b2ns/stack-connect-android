package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.GooglePlayBundleModel
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayNewRelease
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseMetadataUpdate
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.this_release_changed_on_google_play
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseWriter
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.sections.EditReads

internal enum class WriteStep { FORM, BUNDLES, CHECKLIST }

/** The release notes of one language. @param isDefault the language of the store page the others follow. */
@Stable
internal class NoteField(val language: String, text: String, val copiedFrom: UiText?, val isDefault: Boolean) {
    val state = TextFieldState(text)
    val text: String get() = state.text.toString()
    val isTooLong: Boolean get() = state.text.length > MAX_NOTES
}

@Immutable
internal data class TrackChoice(val track: String, val title: UiText, val hint: UiText)

@Immutable
internal data class BundlesState(
    val bundles: List<GooglePlayBundleModel>? = null,
    val isLoading: Boolean = false,
    val failure: PlayFailure? = null,
)

/** What happens to a change once Google has it. */
@Serializable
@Immutable
internal data class SendOptions(val sendForReview: Boolean = true, val cancelsReview: Boolean = false) {
    fun toCommit() = GooglePlayCommitOptions(
        sendForReview,
        if (cancelsReview) {
            GooglePlayCommitOptions.ReviewInProgress.CANCEL_AND_RESUBMIT
        } else {
            GooglePlayCommitOptions.ReviewInProgress.STOP_AND_REPORT
        },
    )
}

@Immutable
internal data class ReleaseWriteState(
    /** Nothing shows before: it takes no time, all of it is stored. */
    val isReady: Boolean = false,
    val step: WriteStep = WriteStep.FORM,
    /** Where the change is made. */
    val track: String = "",
    /** The release that changes, or that is copied. `null` when it is gone, and for a new one. */
    val release: GooglePlayReleaseModel? = null,
    /** The track [release] is copied from. */
    val promotedFrom: UiText? = null,
    val rollout: RolloutForm = RolloutForm(),
    val form: NewReleaseForm = NewReleaseForm("production"),
    val tracks: List<TrackChoice> = emptyList(),
    val notes: List<NoteField> = emptyList(),
    val bundles: BundlesState = BundlesState(),
    val versionProblem: UiText? = null,
    /** The user went on without one. */
    val isBundleMissing: Boolean = false,
    /** Nothing would change. */
    val isUnchanged: Boolean = false,
    val question: UiText? = null,
    val summary: UiText? = null,
    val items: List<ReviewItem> = emptyList(),
    val options: SendOptions = SendOptions(),
    /** The person signed in with Google: other words say whose edits are cancelled. */
    val isGoogleLogin: Boolean = false,
    val failure: PlayFailure? = null,
    /** It is made: what to say. */
    val done: UiText? = null,
)

internal class ReleaseWriteDependencies(
    val access: PlayAccess,
    val apps: PlayAppRepository,
    val writer: PlayReleaseWriter,
    val reads: EditReads,
)

/** @param saved what [ReleaseWriteViewModel.save] gave before the system closed the app. */
internal class WriteTask(val accountId: String, val packageName: String, val request: WriteRequest, val saved: String? = null)

/**
 * One change of a release, from its form to Google. Nothing is sent before the user confirmed what the checklist or the
 * question says.
 */
@Suppress("TooManyFunctions")
internal class ReleaseWriteViewModel(
    private val task: WriteTask,
    private val dependencies: ReleaseWriteDependencies,
    tracker: AnalyticsTracker,
) : PlayViewModel(task.accountId, dependencies.access, tracker, task.request.screen) {
    private val packageName = task.packageName
    private val request = task.request
    private val current = MutableStateFlow(ReleaseWriteState())
    private var stored: List<GooglePlayTrackModel> = emptyList()
    private var languages: List<String> = emptyList()

    /** What is about to be sent. */
    private var change: GooglePlayReleaseChange? = null

    /** The notes as they were filled in: changed ones stay when the track changes. */
    private var filledNotes: Map<String, String> = emptyMap()

    val name = TextFieldState()
    val state: StateFlow<ReleaseWriteState> = current.asStateFlow()

    /** Something typed or chosen would be lost. */
    var hasChanges: () -> Boolean = { false }
        private set

    init {
        viewModelScope.launch {
            stored = dependencies.apps
                .observeTracks(accountId, packageName)
                .first()
                ?.tracks
                .orEmpty()
            languages = dependencies.writer.listingLanguages(accountId, packageName)
            val account = access.accounts.find(accountId)
            current.update { it.copy(isGoogleLogin = account != null && access.caller.of(account) is PlayCaller.GoogleLogin) }
            start()
            task.saved?.let(::restore)
            val initial = snapshot()
            hasChanges = { snapshot().copy(step = initial.step, options = initial.options) != initial || task.saved != null }
            current.update { it.copy(isReady = true) }
        }
    }

    private fun start() = when (request) {
        is WriteRequest.Rollout -> {
            val release = find(request.track, request.versionCodes)
            current.update { it.copy(track = request.track, release = release, rollout = RolloutForm.of(release, request.isIncrease)) }
        }

        is WriteRequest.SetRollout -> {
            review(
                request.track,
                GooglePlayReleaseChange.SetRollout(request.versionCodes, request.percent / EVERYONE.toDouble()),
            )
        }

        is WriteRequest.Halt -> {
            review(request.track, GooglePlayReleaseChange.Halt(request.versionCodes))
        }

        is WriteRequest.Resume -> {
            review(request.track, GooglePlayReleaseChange.Resume(request.versionCodes))
        }

        is WriteRequest.Complete -> {
            review(request.track, GooglePlayReleaseChange.Complete(request.versionCodes))
        }

        is WriteRequest.Metadata -> {
            review(
                request.track,
                GooglePlayReleaseChange.UpdateMetadata(
                    request.versionCodes,
                    GooglePlayReleaseMetadataUpdate(request.name, request.notes, request.priority),
                ),
            )
        }

        is WriteRequest.NewRelease -> {
            startForm(NewReleaseForm(request.track ?: "production"), source = null)
        }

        is WriteRequest.Promote -> {
            val source = find(request.fromTrack, request.versionCodes)
            name.setTextAndPlaceCursorAtEnd(source?.name.orEmpty())
            startForm(
                NewReleaseForm(nextTrack(request.fromTrack), request.versionCodes, source?.inAppUpdatePriority ?: 0),
                source,
            )
        }
    }

    private fun startForm(form: NewReleaseForm, source: GooglePlayReleaseModel?) {
        val choices = trackChoices(stored, (request as? WriteRequest.Promote)?.fromTrack).map { track ->
            TrackChoice(track, GooglePlayTrackKind.of(track).title, trackHint(trackOf(track)))
        }
        val from = (request as? WriteRequest.Promote)?.let { GooglePlayTrackKind.of(it.fromTrack).title }
        current.update { it.copy(tracks = choices, release = source, promotedFrom = from) }
        setForm(form)
        fillNotes(form.track)
    }

    private fun trackOf(track: String) = stored.firstOrNull { it.track == track }

    private fun find(track: String, codes: List<String>) =
        trackOf(track)?.releases?.firstOrNull { it.versionCodes.sorted() == codes.sorted() }

    // The rollout

    fun setRollout(form: RolloutForm) = current.update { it.copy(rollout = form, isUnchanged = false) }

    /** Ends the form: the checklist comes next. */
    fun reviewRollout() {
        tap(AnalyticsButton.SAVE)
        val state = current.value
        val release = state.release
        val change = release?.let(state.rollout::change)
        when {
            release == null -> current.update { it.copy(failure = PlayFailure(UiText.of(Res.string.this_release_changed_on_google_play))) }
            change == null -> current.update { it.copy(isUnchanged = true) }
            else -> review(state.track, change)
        }
    }

    // A new release

    fun setForm(form: NewReleaseForm) = current.update {
        it.copy(form = form, track = form.track, versionProblem = versionProblem(form, stored), isBundleMissing = false)
    }

    fun selectTrack(track: String) {
        setForm(current.value.form.onTrack(track))
        if (snapshotNotes() == filledNotes) fillNotes(track)
    }

    private fun fillNotes(track: String) {
        val fields = initialNotes(trackOf(track), current.value.release, languages).mapIndexed { index, draft ->
            NoteField(draft.language, draft.text, draft.from, isDefault = index == 0)
        }
        filledNotes = fields.associate { it.language to it.text }
        current.update { it.copy(notes = fields) }
    }

    private fun snapshotNotes() = current.value.notes.associate { it.language to it.text }

    fun openBundles() {
        current.update { it.copy(step = WriteStep.BUNDLES) }
        if (current.value.bundles.bundles == null) loadBundles()
    }

    fun loadBundles() {
        if (current.value.bundles.isLoading) return
        current.update { it.copy(bundles = BundlesState(isLoading = true)) }
        viewModelScope.launch {
            val outcome = dependencies.reads.run { withAccount { dependencies.writer.bundles(it, packageName) } }
            val count = outcome.getOrNull()?.size
            track(AnalyticsAction.FETCH_BUNDLES, outcome, count?.let { mapOf(AnalyticsParameterKey.COUNT to it.analytics) }.orEmpty())
            val failure = outcome.errorOrNull()?.let { explain(it, PlayOperation.APP_CONTENT_READ) }
            current.update { it.copy(bundles = BundlesState(outcome.getOrNull(), failure = failure)) }
        }
    }

    fun pickBundle(bundle: GooglePlayBundleModel) {
        setForm(current.value.form.copy(versionCodes = listOf(bundle.versionCode)))
        current.update { it.copy(step = WriteStep.FORM) }
    }

    fun reviewForm() {
        tap(AnalyticsButton.NEXT)
        val state = current.value
        val isMissing = state.form.versionCodes.isEmpty()
        current.update { it.copy(isBundleMissing = isMissing) }
        if (isMissing || state.versionProblem != null || state.notes.any { it.isTooLong }) return
        review(state.form.track, state.toChange())
    }

    private fun ReleaseWriteState.toChange(): GooglePlayReleaseChange {
        val typedName = name.text
            .trim()
            .toString()
            .ifEmpty { null }
        val texts = notes.mapNotNull { note ->
            note.text
                .trim()
                .ifEmpty { null }
                ?.let { GooglePlayLocalizedTextModel(note.language, it) }
        }
        val copied = release?.inAppUpdatePriority
        // Without one Google keeps the value of the copied release: only then a zero has to be sent.
        val priority = form.priority.takeIf { it > 0 || (copied ?: 0) > 0 }
        return if (request is WriteRequest.Promote) {
            GooglePlayReleaseChange.Promote(request.fromTrack, form.versionCodes, form.status, typedName, texts, priority)
        } else {
            GooglePlayReleaseChange.Create(GooglePlayNewRelease(form.versionCodes, typedName, texts, form.status, priority))
        }
    }

    // The checklist

    private fun review(track: String, change: GooglePlayReleaseChange) {
        this.change = change
        val release = when (change) {
            is GooglePlayReleaseChange.Create -> null
            is GooglePlayReleaseChange.Promote -> find(change.fromTrack, change.versionCodes)
            else -> find(track, change.versionCodes)
        }
        val subject = ReviewSubject(track, release, stored, languages)
        current.update {
            it.copy(
                step = WriteStep.CHECKLIST,
                track = track,
                release = release,
                question = change.question,
                summary = changeSummary(change, subject),
                items = reviewItems(change, subject),
                failure = null,
            )
        }
    }

    fun setOptions(options: SendOptions) = current.update { it.copy(options = options) }

    /** @return `false` on the first step: the flow closes. */
    fun back(): Boolean {
        // Made or not, nobody knows: the form would only make it a second time.
        if (!request.hasForm || current.value.step == WriteStep.FORM || current.value.failure?.isUncertain == true) return false
        current.update { it.copy(step = WriteStep.FORM, failure = null) }
        return true
    }

    /** Sends it, once. After an answer that got lost it is not offered again. */
    fun publish() {
        val change = change ?: return
        val state = current.value
        if (state.done != null || state.failure?.isUncertain == true) return
        current.update { it.copy(failure = null) }
        val details = changeAnalytics(change, state.track, state.options.sendForReview)
        write(
            AnalyticsAction.RELEASE_WRITE,
            details,
            onFailure = { error ->
                viewModelScope.launch {
                    val failure = explain(error, PlayOperation.RELEASE_CHANGE)
                    current.update { it.copy(failure = failure) }
                }
            },
            change = {
                withAccount { dependencies.writer.apply(it, packageName, state.track, change, state.options.toCommit()) }
            },
        ) { current.update { it.copy(done = change.doneText) } }
    }

    // The app was closed by the system

    @Serializable
    private data class Snapshot(
        val step: WriteStep,
        val rollout: RolloutForm,
        val form: NewReleaseForm,
        val name: String,
        val notes: Map<String, String>,
        val options: SendOptions,
    )

    private fun snapshot() = current.value.run {
        Snapshot(step, rollout, form, this@ReleaseWriteViewModel.name.text.toString(), snapshotNotes(), options)
    }

    fun save(): String? = if (current.value.isReady && hasChanges()) Json.encodeToString(snapshot()) else null

    private fun restore(json: String) {
        val saved = runCatching { Json.decodeFromString<Snapshot>(json) }.getOrNull() ?: return
        name.setTextAndPlaceCursorAtEnd(saved.name)
        if (request is WriteRequest.NewRelease || request is WriteRequest.Promote) {
            setForm(saved.form)
            fillNotes(saved.form.track)
            current.value.notes.forEach { note -> saved.notes[note.language]?.let(note.state::setTextAndPlaceCursorAtEnd) }
        }
        // The form comes back, not the checklist: what is live may have changed meanwhile.
        current.update { it.copy(rollout = saved.rollout, options = saved.options) }
    }
}

private val WriteRequest.screen: AnalyticsScreen
    get() = when (this) {
        is WriteRequest.Rollout -> AnalyticsScreen.GOOGLE_PLAY_ROLLOUT
        is WriteRequest.NewRelease -> AnalyticsScreen.GOOGLE_PLAY_NEW_RELEASE
        is WriteRequest.Promote -> AnalyticsScreen.GOOGLE_PLAY_PROMOTE_RELEASE
        else -> AnalyticsScreen.GOOGLE_PLAY_REVIEW_CHECKLIST
    }
