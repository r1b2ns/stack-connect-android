package one.zerosixteen.stackconnect.feature.now

import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineRunSegment
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowMetric
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.NowSection
import one.zerosixteen.stackconnect.core.now.NowSource
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.feature.now.common.expiryText
import one.zerosixteen.stackconnect.feature.now.common.look
import one.zerosixteen.stackconnect.feature.now.common.percent
import one.zerosixteen.stackconnect.feature.now.common.requestNumber
import one.zerosixteen.stackconnect.feature.now.common.runLook
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What cards say, in English. */
class LooksTest {
    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun UiText?.read(): String? = this?.let { runBlocking { it.resolve() } }

    private fun look(content: NowCardContent, namesAppleId: Boolean = true, crashSpikeVersion: String? = null) = NowCard(
        id = "1",
        section = NowSection.ATTENTION,
        priority = 0,
        date = Instant.fromEpochSeconds(0),
        source = NowSource(ProviderType.APPLE, "a"),
        content = content,
        destination = NowDestination.AllApps,
        crashSpikeVersion = crashSpikeVersion,
    ).look(namesAppleId)

    @Test
    fun aShareJustUnderOneNeverReadsWhole() {
        assertEquals("99.9%", percent(0.99996))
        assertEquals("100%", percent(1.0))
        assertEquals("98.7%", percent(0.987))
    }

    @Test
    fun expiriesCountByTheCalendar() {
        assertEquals("Expires today", expiryText(isExpired = false, daysLeft = 0).read())
        assertEquals("Expires in 1 day", expiryText(isExpired = false, daysLeft = 1).read())
        assertEquals("Expired today", expiryText(isExpired = true, daysLeft = 0).read())
        assertEquals("Expired 3 days ago", expiryText(isExpired = true, daysLeft = -3).read())
    }

    @Test
    fun aBuildSaysWhereItIs() {
        val build = NowCardContent.TestFlightBuild(
            "Trailhead",
            null,
            NowPlatform.IOS,
            "2.4",
            "118",
            NowCardContent.TestFlightBuild.State.FAILED,
        )
        val look = look(build)
        assertEquals("Trailhead 2.4", look?.title.read())
        assertTrue("118" in look?.status.read().orEmpty())
        assertEquals(StatusTone.ERROR, look?.tone)
        assertEquals(PlatformGlyph.APPLE, look?.platform)
    }

    @Test
    fun theAppleIdIsOnlyNamedWhileItsSignInIsOn() {
        val signIn = NowCardContent.SignInRequired("Northwind", NowCardContent.SignInRequired.Login.APPLE_ID, isMissing = false)
        assertTrue("Apple ID" in look(signIn, namesAppleId = true)?.status.read().orEmpty())
        assertFalse("Apple ID" in look(signIn, namesAppleId = false)?.status.read().orEmpty())
    }

    /** The stages after the first wait for it: that is not for an approval. */
    @Test
    fun aRunSaysWhatItWaitsFor() {
        val repository = CodeRepository(
            CodeHostKind.GITLAB,
            "1",
            "contoso/trailhead",
            "trailhead",
            visibility = CodeRepositoryVisibility.PRIVATE,
        )

        fun run(vararg states: CodePipelineJobDisplayState) = NowCardContent
            .PipelineRun(
                CodePipelineRun(
                    "7",
                    state = CodePipelineState.QUEUED,
                    rawStatus = "queued",
                    branch = "main",
                    author = "avery",
                    trigger = CodePipelineTrigger.PUSH,
                ),
                repository,
                "a",
                CodePipelineRunProgress(
                    "7",
                    states.mapIndexed { index, state -> CodePipelineRunSegment("Stage ${index + 1}", state) },
                    isStages = true,
                    fetchedAt = Instant.fromEpochSeconds(0),
                ),
            ).runLook()
        val queued = run(CodePipelineJobDisplayState.QUEUED, CodePipelineJobDisplayState.WAITING)
        assertEquals(RunState.QUEUED to "Queued", queued.state to queued.stateText.read())
        assertEquals("Stage 1, stage 1 of 2", queued.progress.read())
        assertEquals("push by avery on main", queued.trigger.read())
        val held = run(CodePipelineJobDisplayState.SUCCEEDED, CodePipelineJobDisplayState.MANUAL, CodePipelineJobDisplayState.WAITING)
        assertEquals(RunState.MANUAL to "Waiting for approval", held.state to held.stateText.read())
        assertEquals("Stage 2", held.current)
        val running = run(CodePipelineJobDisplayState.RUNNING, CodePipelineJobDisplayState.MANUAL)
        assertEquals(RunState.RUNNING to "Running", running.state to running.stateText.read())
    }

    @Test
    fun requestsAreWrittenAsTheirHostDoes() {
        assertEquals("#12", CodeHostKind.GITHUB.requestNumber(12))
        assertEquals("!12", CodeHostKind.GITLAB.requestNumber(12))
    }

    @Test
    fun aNumberIsNotAnEvent() {
        assertNull(look(NowCardContent.Metric(NowMetric(NowMetric.Kind.DOWNLOADS, 12.0))))
    }
}
