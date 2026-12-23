package one.zerosixteen.stackconnect.feature.googleplay

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.halt_rollout_5f5e
import one.zerosixteen.stackconnect.core.resources.rollout_set_to
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.writes.MAX_NOTES
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWriteViewModel
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteRequest
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteStep
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteTask
import one.zerosixteen.stackconnect.feature.googleplay.writes.question
import one.zerosixteen.stackconnect.feature.googleplay.writes.versionProblem
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A change goes to Google once, after the user confirmed it, and only while it is allowed. */
class ReleaseWritesTest {
    private val sent = CopyOnWriteArrayList<GooglePlayReleaseChange>()

    /** Counts what is sent. With [isLost] the answer never comes and the change is not found afterwards. */
    private fun Demo.count(isLost: Boolean = false) = answer { real ->
        object : PlayConnection by real {
            override suspend fun applyReleaseChange(
                packageName: String,
                track: String,
                change: GooglePlayReleaseChange,
                options: GooglePlayCommitOptions,
            ): Outcome<GooglePlayTrackModel> {
                sent += change
                return if (isLost) Outcome.Failure(AppError.Network()) else real.applyReleaseChange(packageName, track, change, options)
            }
        }
    }

    private suspend fun Demo.tracks(): List<GooglePlayTrackModel> {
        val apps = koin.get<PlayAppRepository>()
        val account = koin.get<AccountRepository>().find(NORTHWIND)
        account?.let { apps.refreshTracks(it, TRAILHEAD).getOrThrow() }
        return apps
            .observeTracks(NORTHWIND, TRAILHEAD)
            .first()
            ?.tracks
            .orEmpty()
    }

    private suspend fun Demo.open(request: WriteRequest, saved: String? = null): ReleaseWriteViewModel {
        val _ = tracks()
        val model = keep(ReleaseWriteViewModel(WriteTask(NORTHWIND, TRAILHEAD, request, saved), koin.get(), tracker))
        val _ = model.state.until { it.isReady }
        return model
    }

    @Test
    fun aRolloutGrowsOnceAlsoWhenPublishIsTappedTwice() = demoTest {
        count()
        val model = open(WriteRequest.Rollout("production", listOf("4210"), isIncrease = true))
        assertEquals(50, model.state.value.rollout.percent)
        model.reviewRollout()
        assertEquals(WriteStep.CHECKLIST, model.state.value.step)
        assertTrue(sent.isEmpty())
        model.publish()
        model.publish()
        val done = model.state.until { it.done != null }
        assertEquals(UiText.of(Res.string.rollout_set_to, percentText(0.5)), done.done)
        model.publish()
        assertEquals(1, sent.size)
        val release = tracks().first { it.track == "production" }.releases.first { it.versionCodes == listOf("4210") }
        assertEquals(0.5, release.userFraction)
    }

    @Test
    fun theSamePercentageIsRefusedInTheForm() = demoTest {
        val model = open(WriteRequest.Rollout("production", listOf("4210")))
        model.reviewRollout()
        assertTrue(model.state.value.isUnchanged)
        assertEquals(WriteStep.FORM, model.state.value.step)
    }

    @Test
    fun haltingIsAskedFirst() = demoTest {
        count()
        val model = open(WriteRequest.Halt("production", listOf("4210")))
        assertEquals(UiText.of(Res.string.halt_rollout_5f5e), model.state.value.question)
        assertTrue(sent.isEmpty())
        model.publish()
        val _ = model.state.until { it.done != null }
        val release = tracks().first { it.track == "production" }.releases.first { it.versionCodes == listOf("4210") }
        assertEquals(GooglePlayReleaseStatus.HALTED, release.status)
    }

    @Test
    fun aLostAnswerIsNotAFailureAndIsNeverSentAgain() = demoTest {
        count(isLost = true)
        val model = open(WriteRequest.SetRollout("production", listOf("4210"), percent = 50))
        model.publish()
        val state = model.state.until { it.failure != null }
        assertTrue(state.failure?.isUncertain == true)
        model.publish()
        assertFalse(model.back())
        assertEquals(1, sent.size)
    }

    @Test
    fun theFlagIsReadAgainRightBeforeItIsSent() = demoTest {
        count()
        val model = open(WriteRequest.SetRollout("production", listOf("4210"), percent = 50))
        flags.allowReleases(false)
        model.publish()
        val state = model.state.until { it.failure != null }
        assertFalse(state.failure?.isUncertain == true)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun aNewReleaseNeedsABundleThatIsHigherThanTheLiveOne() = demoTest {
        count()
        val model = open(WriteRequest.NewRelease("internal"))
        model.reviewForm()
        assertTrue(model.state.value.isBundleMissing)
        model.openBundles()
        val bundles = model.state
            .until { it.bundles.bundles != null }
            .bundles.bundles
            .orEmpty()
        assertEquals(bundles.sortedByDescending { it.versionCodeValue }, bundles)
        model.pickBundle(bundles.last())
        model.reviewForm()
        assertEquals(WriteStep.FORM, model.state.value.step)
        assertTrue(model.state.value.versionProblem != null)

        model.pickBundle(bundles.first())
        model.setForm(
            model.state.value.form
                .copy(isDraft = true),
        )
        val note = model.state.value.notes
            .first()
        note.state.setTextAndPlaceCursorAtEnd("x".repeat(MAX_NOTES + 1))
        model.reviewForm()
        assertEquals(WriteStep.FORM, model.state.value.step)
        note.state.setTextAndPlaceCursorAtEnd("Offline maps")
        model.reviewForm()
        assertEquals(WriteStep.CHECKLIST, model.state.value.step)
        model.publish()
        val _ = model.state.until { it.done != null }
        val created = tracks().first { it.track == "internal" }.releases.first { it.versionCodes == listOf(bundles.first().versionCode) }
        assertEquals(GooglePlayReleaseStatus.DRAFT, created.status)
        assertTrue(created.releaseNotes.any { it.text == "Offline maps" })
    }

    @Test
    fun aPromotionGoesToTheNextTrackAndKeepsWhatWasTyped() = demoTest {
        val model = open(WriteRequest.Promote("internal", listOf("4303")))
        val state = model.state.value
        assertEquals("alpha", state.form.track)
        assertTrue(state.tracks.none { it.track == "internal" })
        assertFalse(model.hasChanges())
        val note = state.notes.first()
        note.state.setTextAndPlaceCursorAtEnd("Written here")
        assertTrue(model.hasChanges())
        model.selectTrack("beta")
        assertEquals(
            "Written here",
            model.state.value.notes
                .first()
                .text,
        )
    }

    @Test
    fun aFormComesBackAfterTheSystemClosedTheApp() = demoTest {
        val first = open(WriteRequest.NewRelease())
        assertEquals(null, first.save())
        first.name.setTextAndPlaceCursorAtEnd("Summer")
        first.selectTrack("beta")
        first.state.value.notes
            .first()
            .state
            .setTextAndPlaceCursorAtEnd("Typed for an hour")
        val again = open(WriteRequest.NewRelease(), first.save())
        assertEquals("Summer", again.name.text.toString())
        assertEquals("beta", again.state.value.form.track)
        assertEquals(
            "Typed for an hour",
            again.state.value.notes
                .first()
                .text,
        )
        assertTrue(again.hasChanges())
    }
}
