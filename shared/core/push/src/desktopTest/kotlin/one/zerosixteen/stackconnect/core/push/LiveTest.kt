package one.zerosixteen.stackconnect.core.push

import kotlinx.serialization.json.jsonObject
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.live.LiveIcon
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import one.zerosixteen.stackconnect.core.push.live.LiveTone
import one.zerosixteen.stackconnect.core.push.live.RunJobsReporter
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import one.zerosixteen.stackconnect.core.resources.resolve
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val KEY = "a|github:octo-org/demo|1"

/** The example of the README of the push service, with the values a test changes. */
private fun run(
    seq: Long,
    event: String = "update",
    attempt: Int = 1,
    phase: String = "running",
    dismiss: Boolean = false,
    staleAt: Long = 1798001200,
) = StackJson
    .parseToJsonElement(
        """{
  "event": "$event", "key": "$KEY", "seq": $seq, "attempt": $attempt, "staleAt": $staleAt ${if (dismiss) ", \"dismiss\": true" else ""},
  "attributes": {"runKey": "$KEY", "accountId": "a", "repositoryId": "github:octo-org/demo", "runId": "1", "host": "github",
    "repositoryName": "octo-org/demo", "repositoryShortName": "demo", "workflowName": "Release", "title": "Release #808",
    "runNumber": "#808", "ref": "main", "triggerLine": "push by avery on main"},
  "state": {"phase": "$phase", "startedAt": 1797999900, "expectedEndAt": 1798000500, "updatedAt": 1798000000,
    "completedFraction": 0.5, "stepIndex": 2, "stepCount": 4, "currentStep": "Test", "currentStage": "Test",
    "stagesLabel": "Test, job 2 of 4", "approvalJobId": "9", "finishedAt": 1798000082,
    "stages": [{"title": "Build", "tone": "done", "isHighlighted": false, "isActive": false},
               {"title": "Test", "tone": "running", "isHighlighted": true, "isActive": true}]}
}""",
    ).jsonObject

class LiveTest {
    private suspend fun PushDemo.send(
        seq: Long,
        event: String = "update",
        attempt: Int = 1,
        phase: String = "running",
        dismiss: Boolean = false,
    ) =
        koin.get<LiveNotifications>().onMessage("ci_run", run(seq, event, attempt, phase, dismiss))

    @Test
    fun theExampleOfThePushServiceIsDrawn() = pushTest {
        send(10)
        val shown = notifier.live.single()
        assertEquals(KEY, shown.key)
        assertEquals("Release #808", shown.title.resolve())
        assertEquals("Running · Test", shown.status.resolve())
        assertEquals("Test, step 2 of 2", shown.details.first().resolve())
        assertEquals(listOf(LiveTone.DONE, LiveTone.RUNNING), shown.segments.map { it.tone })
        assertEquals(0.75, shown.progress)
        assertNotNull(shown.since)
        assertEquals("stackconnect://run/a/github%3Aocto%2Dorg%2Fdemo/1", shown.link, "left out of the message: made from the ids")
        assertEquals(1798001200, notifier.staleAt[KEY]?.epochSeconds)
        assertNull(shown.approval)
    }

    @Test
    fun aMessageThatIsLateIsDropped() = pushTest {
        send(10)
        send(9)
        send(10)
        assertEquals(1, notifier.live.size)
        send(11)
        assertEquals(2, notifier.live.size)
    }

    @Test
    fun aRunStartedAgainShowsAgain() = pushTest {
        send(10)
        koin.get<LiveNotifications>().onDismissed(KEY)
        send(11)
        assertEquals(1, notifier.live.size, "the user took it away")
        send(3, attempt = 2)
        assertEquals(2, notifier.live.size)
        send(12, attempt = 1)
        assertEquals(2, notifier.live.size, "a message of the attempt before")
    }

    @Test
    fun theEndStaysUntilItIsTakenAway() = pushTest {
        send(10)
        send(11, event = "end", phase = "failed")
        val ended = notifier.live.last()
        assertTrue(ended.isFinal)
        assertEquals(LiveIcon.FAILED, ended.icon)
        assertEquals("Failed", ended.status.resolve().substringBefore(" ·"))
        assertEquals(1.0, ended.progress)
        assertTrue(koin.get<LiveNotifications>().followedRuns().isEmpty())
    }

    @Test
    fun anEndThatDismissesTakesItAway() = pushTest {
        send(10)
        send(11, event = "end", phase = "succeeded", dismiss = true)
        assertEquals(1, notifier.live.size)
        assertEquals(listOf(KEY), notifier.canceled)
    }

    @Test
    fun theEndOfWhatNeverShowedIsNoNews() = pushTest {
        send(10, event = "end", phase = "succeeded")
        assertTrue(notifier.live.isEmpty())
    }

    @Test
    fun withoutNewsItSaysToOpenTheApp() = pushTest {
        val live = koin.get<LiveNotifications>()
        live.onMessage("ci_run", run(10, staleAt = 1))
        live.onStale(KEY)
        assertEquals(
            "Open the app to refresh",
            notifier.live
                .last()
                .status
                .resolve(),
        )
        // Not stale yet: its time moved on.
        live.onMessage("ci_run", run(11, staleAt = 99_999_999_999))
        val count = notifier.live.size
        live.onStale(KEY)
        assertEquals(count, notifier.live.size)
    }

    @Test
    fun anApprovalShowsItsButtonsUntilAnAnswerIsSent() = pushTest {
        send(10, phase = "waitingForApproval")
        assertEquals(
            "1",
            notifier.live
                .last()
                .approval
                ?.runId,
        )
        val live = koin.get<LiveNotifications>()
        live.onSubmitting(KEY, CodeDeploymentDecision.APPROVED)
        assertNull(notifier.live.last().approval)
        assertEquals(
            "Approving…",
            notifier.live
                .last()
                .status
                .resolve(),
        )
        live.onNotSubmitted(KEY)
        assertNotNull(notifier.live.last().approval)
    }

    @Test
    fun aReviewIsFollowedToTheStore() = pushTest {
        koin.get<AppStorePush>().enable(account(APP_STORE), PushHookApp("6479201102", "Ledger"))
        messages.of("app_review").forEach { koin.get<PushInbox>().receive(it) }
        assertEquals(4, notifier.live.size)
        assertTrue(
            notifier.live.all { "Ledger" in it.title.resolve() },
            notifier.live
                .first()
                .title
                .resolve(),
        )
        assertEquals(listOf(false, false, false, true), notifier.live.map { it.isFinal })
        assertEquals(1.0, notifier.live.last().progress)
        assertTrue(notifier.live.zipWithNext().all { (a, b) -> (a.progress ?: 0.0) < (b.progress ?: 0.0) })
    }

    @Test
    fun theJobsOfAFollowedRunReachThePushServiceOnce() = pushTest {
        val jobs =
            listOf(CodePipelineJob(id = "9", runId = "1", name = "Test", state = CodePipelineState.RUNNING, rawStatus = "in_progress"))
        val pipeline = CodePipelineRun(id = "1", state = CodePipelineState.RUNNING, rawStatus = "in_progress")
        val reporter = koin.get<RunJobsReporter>()
        reporter.report(KEY, pipeline, jobs)
        assertTrue(relay.paths.none { "jobs" in it }, "nobody follows it")
        send(10)
        repeat(2) { reporter.report(KEY, pipeline, jobs) }
        val sent = relay.requests
            .single { "jobs" in it.path }
            .body!!
            .decodeToString()
        assertTrue(""""state":"running"""" in sent && """"name":"Test"""" in sent, sent)
    }

    @Test
    fun anAccountThatGoesTakesItsNotificationsAlong() = pushTest {
        send(10)
        koin.get<LiveNotifications>().endAll("other")
        assertTrue(notifier.canceled.isEmpty())
        koin.get<LiveNotifications>().endAll("a")
        assertEquals(listOf(KEY), notifier.canceled)
    }
}
