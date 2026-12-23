package one.zerosixteen.stackconnect.feature.googleplay

import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayNewRelease
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseMetadataUpdate
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.draft_f409
import one.zerosixteen.stackconnect.core.resources.live_at
import one.zerosixteen.stackconnect.core.resources.live_cee3
import one.zerosixteen.stackconnect.core.resources.no_releases
import one.zerosixteen.stackconnect.feature.googleplay.app.appTracks
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.tracks.asBoard
import one.zerosixteen.stackconnect.feature.googleplay.tracks.trackBlocks
import one.zerosixteen.stackconnect.feature.googleplay.writes.MAX_NOTES
import one.zerosixteen.stackconnect.feature.googleplay.writes.NewReleaseForm
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReviewSubject
import one.zerosixteen.stackconnect.feature.googleplay.writes.RolloutForm
import one.zerosixteen.stackconnect.feature.googleplay.writes.initialNotes
import one.zerosixteen.stackconnect.feature.googleplay.writes.nextTrack
import one.zerosixteen.stackconnect.feature.googleplay.writes.reviewItems
import one.zerosixteen.stackconnect.feature.googleplay.writes.trackChoices
import one.zerosixteen.stackconnect.feature.googleplay.writes.trackHint
import one.zerosixteen.stackconnect.feature.googleplay.writes.versionProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The forms and the checklist, before anything is sent. */
class ReleaseRulesTest {
    private fun release(
        code: String,
        status: GooglePlayReleaseStatus,
        fraction: Double? = null,
        notes: List<GooglePlayLocalizedTextModel> = emptyList(),
    ) = GooglePlayReleaseModel("$code.0 ($code)", status, listOf(code), fraction, notes)

    private val rollout = release("20", GooglePlayReleaseStatus.IN_PROGRESS, 0.2)
    private val live = release("10", GooglePlayReleaseStatus.COMPLETED, notes = listOf(GooglePlayLocalizedTextModel("en-US", "Hello")))
    private val production = GooglePlayTrackModel("production", listOf(rollout, live))

    @Test
    fun increasingStartsOnTheNextStep() {
        assertEquals(50, RolloutForm.of(rollout, isIncrease = true).percent)
        assertEquals(20, RolloutForm.of(rollout, isIncrease = false).percent)
        assertEquals(10, RolloutForm.of(release("1", GooglePlayReleaseStatus.DRAFT), isIncrease = false).percent)
        assertEquals(99, RolloutForm.of(release("1", GooglePlayReleaseStatus.IN_PROGRESS, 0.99), isIncrease = true).percent)
    }

    @Test
    fun aRolloutThatStaysTheSameIsNoChange() {
        assertNull(RolloutForm(percent = 20).change(rollout))
        assertEquals(GooglePlayReleaseChange.SetRollout(listOf("20"), 0.5), RolloutForm(percent = 50).change(rollout))
        assertEquals(GooglePlayReleaseChange.Complete(listOf("20")), RolloutForm(toEveryone = true).change(rollout))
    }

    @Test
    fun theRolloutOfANewReleaseFollowsTheTrack() {
        val form = NewReleaseForm("production", listOf("30"))
        assertEquals(GooglePlayNewReleaseStatus.InProgress(0.1), form.status)
        assertEquals(GooglePlayNewReleaseStatus.Completed, form.onTrack("internal").status)
        assertEquals(GooglePlayNewReleaseStatus.InProgress(0.1), form.copy(percent = 50).onTrack("beta").status)
        assertEquals(GooglePlayNewReleaseStatus.Draft, form.copy(isDraft = true).status)
        assertEquals(GooglePlayNewReleaseStatus.Completed, form.copy(percent = 100).status)
    }

    @Test
    fun aVersionCodeHasToBeHigherThanTheLiveOne() {
        assertNotNull(versionProblem(NewReleaseForm("production", listOf("15")), listOf(production)))
        assertNull(versionProblem(NewReleaseForm("production", listOf("21")), listOf(production)))
        // The release itself does not count, a draft is not live.
        assertNull(versionProblem(NewReleaseForm("production", listOf("20")), listOf(production)))
        val drafts = GooglePlayTrackModel("beta", listOf(release("40", GooglePlayReleaseStatus.DRAFT)))
        assertNull(versionProblem(NewReleaseForm("beta", listOf("30")), listOf(drafts)))
    }

    @Test
    fun theTracksToChooseFrom() {
        val tracks = listOf(production, GooglePlayTrackModel("qa"), GooglePlayTrackModel("Partners"))
        assertEquals(listOf("production", "beta", "alpha", "internal", "Partners", "qa"), trackChoices(tracks, source = null))
        assertEquals(listOf("production", "alpha", "internal"), trackChoices(listOf(production), source = "beta"))
        assertEquals(listOf("alpha", "beta", "production", "beta"), listOf("internal", "alpha", "beta", "qa").map(::nextTrack))
    }

    @Test
    fun aHintSaysWhatTheTrackHas() {
        assertEquals(UiText.of(Res.string.live_at, UiText.Plain("20.0"), percentText(0.2)), trackHint(production))
        assertEquals(UiText.of(Res.string.live_cee3, UiText.Plain("10.0")), trackHint(GooglePlayTrackModel("beta", listOf(live))))
        val withDraft = GooglePlayTrackModel("beta", listOf(live, release("30", GooglePlayReleaseStatus.DRAFT)))
        assertEquals(UiText.of(Res.string.draft_f409, UiText.Plain("30.0")), trackHint(withDraft))
        assertEquals(UiText.of(Res.string.no_releases), trackHint(null))
    }

    @Test
    fun theNotesStartFromTheLastRelease() {
        val notes = initialNotes(production, source = null, listOf("de-DE", "en-US"))
        assertEquals(listOf("de-DE" to "", "en-US" to "Hello"), notes.map { it.language to it.text })
        assertEquals(listOf(null, UiText.Plain("10.0")), notes.map { it.from })
        assertEquals(listOf("en-US"), initialNotes(null, null, emptyList()).map { it.language })
    }

    @Test
    fun theChecklistWarnsAndNeverHides() {
        val notes = listOf(GooglePlayLocalizedTextModel("en-US", "x".repeat(MAX_NOTES + 1)))
        val new = GooglePlayNewRelease(listOf("15"), null, notes, GooglePlayNewReleaseStatus.InProgress(0.1))
        val items = reviewItems(
            GooglePlayReleaseChange.Create(new),
            ReviewSubject("production", null, listOf(production), listOf("en-US", "de-DE")),
        )
        assertEquals(listOf(false, true, true, false, true), items.map { it.isWarning })
        assertEquals(UiText.Plain("15 ≤ 20"), items.last().value)

        val metadata = GooglePlayReleaseChange.UpdateMetadata(listOf("10"), GooglePlayReleaseMetadataUpdate(name = "New"))
        val saved = reviewItems(metadata, ReviewSubject("production", live, listOf(production), listOf("en-US")))
        assertEquals(listOf("10", "New", "1 / 1"), saved.map { (it.value as UiText.Plain).value })
        assertTrue(saved.none { it.isWarning })
    }

    @Test
    fun theFlagAndTheRulesDecideTheActions() {
        val editor = trackBlocks(listOf(production), emptyList(), ReleaseRights(canEdit = true)).single()
        assertEquals(
            listOf(GooglePlayReleaseAction.INCREASE_ROLLOUT, GooglePlayReleaseAction.HALT, GooglePlayReleaseAction.RELEASE_TO_ALL),
            editor.releases.first().actions,
        )
        assertFalse(editor.canAdd)
        assertTrue(trackBlocks(listOf(production), emptyList(), ReleaseRights()).single().releases.all { it.actions.isEmpty() })
    }

    @Test
    fun theBoardGoesFromInsideToEveryone() {
        val tracks = listOf("production", "beta", "alpha", "internal", "qa").map { GooglePlayTrackModel(it) }
        assertEquals(
            listOf("internal", "alpha", "qa", "beta", "production"),
            trackBlocks(tracks, emptyList(), ReleaseRights()).asBoard().map { it.track },
        )
    }

    @Test
    fun twoReleasesWithOneNameShowTheFullOne() {
        val summaries = listOf("11", "10").map {
            GooglePlayReleaseSummaryModel("beta", "1.0 ($it)", GooglePlayReleaseLifecycleState.Published, listOf(it))
        }
        assertEquals(
            listOf(UiText.Plain("1.0 (11)"), UiText.Plain("1.0 (10)")),
            appTracks(summaries, emptyList()).single().releases.map { it.title },
        )
        assertEquals(
            UiText.Plain("1.0"),
            appTracks(summaries.take(1), emptyList())
                .single()
                .releases
                .single()
                .title,
        )
    }
}
