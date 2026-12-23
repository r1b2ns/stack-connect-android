package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.AnalyticsVersionStabilityRow
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeAnalytics
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeTester
import one.zerosixteen.stackconnect.core.fakedata.backend.feedbackTester
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.FirebaseNumbers
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.FirebaseProjectStatus
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow

// What Now has read before the demo starts, besides the sync.

/** The newest ones of the account, so that a tap finds them. */
internal fun demoFeedback(appName: String, build: BuildModel, clock: FakeClock): List<BetaFeedbackModel> {
    fun feedback(kind: BetaFeedbackKind, id: String, comment: String, hoursAgo: Double, tester: FakeTester) = BetaFeedbackModel(
        id = "$id-${slug(appName)}-0",
        kind = kind,
        createdDate = clock.hoursAgo(hoursAgo),
        comment = comment,
        testerFirstName = tester.first,
        testerLastName = tester.last,
        appPlatform = build.platform,
        buildNumber = build.version,
    )
    return listOf(
        feedback(BetaFeedbackKind.CRASH, "crash", "App closed as soon as I opened the map offline.", 1.5, feedbackTester(0, appName)),
        feedback(BetaFeedbackKind.SCREENSHOT, "screenshot", "The button text is cut off in German.", 3.0, feedbackTester(2, appName)),
    )
}

internal fun demoFirebaseNumbers(accountId: String, project: FakeFirebaseProject, clock: FakeClock): FirebaseNumbers {
    val analytics = FakeAnalytics(project, clock)
    val users = analytics.activeUsers(FirebaseMetrics.DAYS)
    val realtime = analytics.realtime()
    val versions = analytics.versionStability()
    return FirebaseNumbers(
        accountId = accountId,
        projectId = project.projectId,
        metrics = FirebaseMetrics(
            updatedAt = clock.now,
            realtimeTotal = realtime.totalUsers,
            realtimePerMinute = realtime.usersPerMinute.reversed(),
            daily = users.latest?.daily,
            weekly = users.latest?.weekly,
            monthly = users.latest?.monthly,
            dailySeries = users.days.map { it.daily },
            crashFreeRate = analytics.crashFreeRate(),
        ),
        versionStability = FirebaseVersionStability(
            fetchedAt = clock.now,
            windowStart = clock.daysAgo(7.0),
            current = versions.current.map { it.model() },
            previous = versions.previous.map { it.model() },
        ),
    )
}

private fun AnalyticsVersionStabilityRow.model() = FirebaseVersionStabilityRow(appVersion, platform, activeUsers, crashFreeRate)

internal fun FakeFirebaseProject.model() =
    FirebaseProjectModel(projectId, displayName, FirebaseProjectStatus.ACTIVE, projectNumber, locationId, "$projectId.appspot.example")

internal fun FakeFirebaseApp.model() = FirebaseAppModel(appId, FirebaseAppPlatform.valueOf(platform.name), displayName, identifier)
