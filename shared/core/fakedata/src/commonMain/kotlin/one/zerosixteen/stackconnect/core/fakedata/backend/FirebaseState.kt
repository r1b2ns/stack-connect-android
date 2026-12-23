package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.GoogleApiException
import io.github.r1b2ns.stackcore.GoogleRefusal
import io.github.r1b2ns.stackcore.GoogleRefusalReason
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseApp
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseProject
import one.zerosixteen.stackconnect.core.fakedata.FirebaseCatalog

/** A version of the history. Without a [template], Google no longer keeps its content. */
internal class FakeConfigVersion(val info: RemoteConfigVersionInfo, val template: RemoteConfigTemplateInfo?)

internal class FirebaseProjectState(var project: FakeFirebaseProject, var versions: List<FakeConfigVersion>)

/** The projects of one Google account. */
internal class FirebaseState(
    val clock: FakeClock,
    val projects: List<FirebaseProjectState>,
    /** Google refuses the link to Analytics, as it does to a service account without the role. */
    val deniesAnalytics: Boolean,
) {
    fun state(id: String) = projects.firstOrNull { it.project.projectId == id } ?: throw refusal(NOT_FOUND, "Project $id not found")

    fun project(id: String) = state(id).project

    fun appOf(projectId: String, appId: String): FakeFirebaseApp =
        project(projectId).apps.firstOrNull { it.appId == appId } ?: throw refusal(NOT_FOUND, "App $appId not found")

    private companion object {
        val NOT_FOUND = GoogleRefusalReason.NOT_FOUND
    }
}

internal fun firebaseState(clock: FakeClock, deniesAnalytics: Boolean) = FirebaseState(
    clock = clock,
    projects = FirebaseCatalog.projects.map { project ->
        val history = if (project == FirebaseCatalog.trailhead) trailheadHistory(clock) else mosaicHistory(clock)
        FirebaseProjectState(project, history)
    },
    deniesAnalytics = deniesAnalytics,
)

/** How Google words a refusal. */
internal fun refusal(reason: GoogleRefusalReason, message: String): GoogleApiException {
    val (status, name) = when (reason) {
        GoogleRefusalReason.NOT_FOUND -> 404 to "NOT_FOUND"
        GoogleRefusalReason.PERMISSION_DENIED -> 403 to "PERMISSION_DENIED"
        GoogleRefusalReason.CONFLICT -> 409 to "ABORTED"
        else -> 400 to "INVALID_ARGUMENT"
    }
    return GoogleApiException.Refused(
        GoogleRefusal(
            reason = reason,
            status = status.toUShort(),
            message = "$message (fake data)",
            googleStatus = name,
            googleReason = null,
            activationUrl = null,
            requiredScope = "https://www.googleapis.com/auth/firebase",
            request = "fake data",
            retryAfterSecs = null,
        ),
    )
}
