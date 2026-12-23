package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseDraft
import one.zerosixteen.stackconnect.core.model.CodeReleaseLinkKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostReleases
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.releases.NewReleasePhase
import one.zerosixteen.stackconnect.feature.code.releases.NewReleaseViewModel
import one.zerosixteen.stackconnect.feature.code.releases.ReleaseStep
import one.zerosixteen.stackconnect.feature.code.releases.ReleaseViewModel
import one.zerosixteen.stackconnect.feature.code.releases.ReleasesViewModel
import one.zerosixteen.stackconnect.feature.code.releases.releaseLink
import one.zerosixteen.stackconnect.feature.code.review.notes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ReleasesTest {
    private val gitHubPath = "northwind-labs/trailhead-ios"
    private val gitLabPath = "northwind/mobile/trailhead-android"

    private fun Demo.list(target: RepositoryRef) = keep(ReleasesViewModel(target, koin.get(), koin.get(), tracker))

    private fun Demo.release(target: RepositoryRef, tag: String?, id: String? = null) =
        keep(ReleaseViewModel(target, tag, id, koin.get(), koin.get(), tracker))

    private fun Demo.wizard(target: RepositoryRef, tag: String? = null, hosts: CodeHosts = koin.get()) =
        keep(NewReleaseViewModel(target, tag, hosts, koin.get(), koin.get(), tracker))

    private suspend fun NewReleaseViewModel.ready() = state.until { it.tags.value != null && it.branch != null && it.newName.isNotEmpty() }

    private suspend fun NewReleaseViewModel.goTo(step: ReleaseStep) {
        while (state.value.step != step) {
            val before = state.value.step
            next()
            state.until { it.step != before }
        }
    }

    @Test
    fun aReleaseKeepsTheBadgeTheListGaveIt() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val releases = list(target)
            .state
            .until { it.list.items != null }
            .list.items
            .orEmpty()
        val latest = releases.single { it.isLatest }
        val model = release(target, latest.tagName, latest.id)
        assertNotNull(model.state.value.release.value, "the list already knew it")
        val state = model.state.until { !it.release.isLoading && it.notes != null }
        assertTrue(state.release.value?.isLatest == true)
        assertNull(state.release.problem)
    }

    @Test
    fun aLinkToAReleaseThatIsGoneSaysSo() = demoTest {
        val state = release(repository(GITLAB, gitLabPath), "v0.0.1").state.until { !it.release.isLoading }
        assertNull(state.release.value)
        assertNotNull(state.release.problem)
    }

    @Test
    fun aNewTagIsReleasedOnceEvenWhenTheAnswerIsLost() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val list = list(target)
        val before = list.state
            .until { it.list.items != null }
            .list.items
            .orEmpty()
        val connections = LostAnswers(koin.get(), releases = { real ->
            object : CodeHostReleases by real {
                override suspend fun create(repository: CodeRepository, draft: CodeReleaseDraft): Outcome<CodeRelease> {
                    real.create(repository, draft)
                    return lost
                }
            }
        })
        val model = wizard(target, hosts = CodeHosts(connections, koin.get(), koin.get()))
        val name = model.ready().newName
        // The title follows the tag, right after the state.
        withContext(Dispatchers.Default) { withTimeout(5.seconds) { while (model.title.text.toString() != name) delay(10.milliseconds) } }
        model.goTo(ReleaseStep.REVIEW)
        model.next()
        model.next()
        val phase = model.state.until { it.phase is NewReleasePhase.Published }.phase as NewReleasePhase.Published
        assertEquals(name, phase.release.tagName)
        val after = list.state
            .until {
                it.list.items
                    .orEmpty()
                    .size == before.size + 1
            }.list.items
            .orEmpty()
        assertEquals(name, after.single { it.isLatest }.tagName)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_RELEASE))
    }

    @Test
    fun aDraftIsNeverTheLatest() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val model = wizard(target)
        model.ready()
        model.goTo(ReleaseStep.OPTIONS)
        assertTrue(model.state.value.extras.isLatest)
        model.setDraft(true)
        assertFalse(model.state.value.extras.isLatest)
        model.goTo(ReleaseStep.REVIEW)
        model.next()
        val phase = model.state.until { it.phase is NewReleasePhase.Published }.phase as NewReleasePhase.Published
        assertTrue(phase.release.isDraft)
        val opened = release(target, phase.release.tagName, phase.release.id).state.until { !it.release.isLoading }
        assertNull(opened.release.problem, "a draft is found by its id")
    }

    @Test
    fun aTakenNameStaysOnTheFirstStep() = demoTest {
        val model = wizard(repository(GITHUB, gitHubPath))
        val taken = model
            .ready()
            .tags.value
            .orEmpty()
            .first()
            .name
        model.name.setTextAndPlaceCursorAtEnd(taken)
        model.next()
        val state = model.state.until { it.showsProblems }
        assertEquals(CodeTagNameIssue.EXISTS, state.nameIssue)
        assertEquals(ReleaseStep.TAG, state.step)
    }

    @Test
    fun generatedNotesCanBeTakenBack() = demoTest {
        val model = wizard(repository(GITLAB, gitLabPath))
        model.ready()
        model.goTo(ReleaseStep.NOTES)
        assertNotNull(model.state.value.previous, "compared with the version before")
        model.notes.setTextAndPlaceCursorAtEnd("Written by hand")
        model.generate()
        model.state.until { it.hasGenerated && !it.isGenerating }
        assertTrue(model.notes.text.startsWith("## Changes since"))
        assertNotNull(model.notices.first().onAction).invoke()
        assertEquals("Written by hand", model.notes.text.toString())
    }

    @Test
    fun aGitLabReleaseCanWaitForItsDate() = demoTest {
        val model = wizard(repository(GITLAB, gitLabPath))
        model.ready()
        model.state.until { it.extras.milestones.isNotEmpty() }
        model.goTo(ReleaseStep.OPTIONS)
        model.setScheduled(true)
        model.setDate(Clock.System.now() - 5.minutes)
        model.next()
        assertEquals(ReleaseStep.OPTIONS, model.state.value.step)
        assertTrue(model.state.value.extras.isDateInPast)
        model.setDate(Clock.System.now() + 2.days)
        model.toggleMilestone(
            model.state.value.extras.milestones
                .first(),
        )
        model.next()
        assertEquals(ReleaseStep.REVIEW, model.state.value.step)
        model.back()
        assertEquals(1, model.state.value.extras.chosenMilestones.size, "what was chosen stays")
    }

    @Test
    fun aTokenThatOnlyReadsPublishesNothing() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val model = wizard(repository(GITHUB, gitHubPath))
        model.ready()
        model.state.until { it.isReadOnly }
        model.goTo(ReleaseStep.REVIEW)
        model.next()
        assertEquals(NewReleasePhase.Editing, model.state.value.phase)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_RELEASE))
        useToken(GITHUB, "fake-token")
        model.state.until { !it.isReadOnly }
    }

    @Test
    fun aFileLinkNeedsHttps() {
        val kind = CodeReleaseLinkKind.PACKAGE
        assertNull(releaseLink("App", "https://", kind))
        assertNull(releaseLink("App", "http://files.example/app.apk", kind))
        assertEquals("app.apk", releaseLink(" ", " https://files.example/app.apk ", kind)?.name)
    }
}
