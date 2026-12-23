package one.zerosixteen.stackconnect.core.now.data

import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import kotlin.math.roundToInt
import kotlin.time.Instant

/** The questions Now asks besides the sync. They only read. */
interface ServiceSnapshotSource {
    suspend fun testFlight(accountId: String, appId: String): Outcome<TestFlightSummary>

    /** Of the last week. It never asks Apple to make reports. */
    suspend fun downloads(accountId: String, appId: String): Outcome<AppStoreDownloadsResult>

    suspend fun remoteConfig(accountId: String, projectId: String): Outcome<RemoteConfigSummary>
}

class ConnectedServiceSnapshotSource(private val connections: AccountConnections) : ServiceSnapshotSource {
    override suspend fun testFlight(accountId: String, appId: String) = outcomeOf {
        val connection = connections.appStore(accountId).getOrThrow()
        coroutineScope {
            // An extra: without it the rest is still there.
            val feedback = BetaFeedbackKind.entries.map { kind -> async { connection.feedback(kind, appId, FEEDBACK).getOrNull() } }
            val builds = connection.builds(appId, BUILDS).getOrThrow()
            val groups = connection.betaGroups(appId).getOrThrow()
            val counts = groups.mapAtMost(COUNTS_AT_ONCE) { it.testerCount ?: connection.testerCount(it.id).getOrNull() }.filterNotNull()
            TestFlightSummary(
                latestBuild = builds.maxByOrNull { it.uploadedDate ?: Instant.DISTANT_PAST },
                groupCount = groups.size,
                externalGroupCount = groups.count { !it.isInternalGroup },
                testerCount = if (counts.isEmpty()) null else counts.sum(),
                latestFeedback = merged(feedback.mapNotNull { it.await() }),
            )
        }
    }

    /** `null` when neither kind could be read. */
    private fun merged(feedback: List<List<BetaFeedbackModel>>): List<BetaFeedbackModel>? = if (feedback.isEmpty()) {
        null
    } else {
        feedback.flatten().sortedByDescending { it.createdDate ?: Instant.DISTANT_PAST }.map { it.stored() }
    }

    /** Only what the widget shows: the address of the tester and those of the screenshots are never kept. */
    private fun BetaFeedbackModel.stored() = BetaFeedbackModel(
        id = id,
        kind = kind,
        createdDate = createdDate,
        comment = comment,
        testerFirstName = testerFirstName,
        testerLastName = testerLastName,
        devicePlatform = devicePlatform,
        appPlatform = appPlatform,
        buildNumber = buildNumber,
    )

    override suspend fun downloads(accountId: String, appId: String) = outcomeOf {
        connections.appStore(accountId).getOrThrow().downloads(appId)
    }

    private suspend fun AppStoreConnection.downloads(appId: String): AppStoreDownloadsResult {
        val requests = reportRequests(appId).getOrThrow().items
        val ongoing = requests.filter { it.accessType == "ONGOING" }
        val request = ongoing.firstOrNull { it.stoppedDueToInactivity != true } ?: ongoing.firstOrNull() ?: requests.firstOrNull()
            ?: return AppStoreDownloadsResult.ReportsNotEnabled
        val instance = reports(request.id, category = "COMMERCE")
            .getOrThrow()
            .items
            .firstOrNull { it.name.orEmpty().normalized() == REPORT.normalized() }
            ?.let { reportInstances(it.id, granularity = "WEEKLY").getOrThrow().items }
            ?.maxByOrNull { it.processingDate.orEmpty() } ?: return AppStoreDownloadsResult.AwaitingData
        val segment = reportSegments(instance.id).getOrThrow().items.firstOrNull() ?: return AppStoreDownloadsResult.AwaitingData
        val data = downloadSegment(segment.url, MAX_BYTES).getOrThrow()
        return AppStoreDownloadsResult.Units(firstTimeDownloads(data.headers, data.rows), instance.processingDate)
    }

    private fun String.normalized() = lowercase().filter(Char::isLetterOrDigit)

    override suspend fun remoteConfig(accountId: String, projectId: String) = outcomeOf {
        val template = connections
            .firebase(accountId)
            .getOrThrow()
            .template(projectId)
            .getOrThrow()
            .template
        RemoteConfigSummary(
            versionNumber = template.version?.number,
            updateTime = template.version?.updateTime?.let(Instant::parseOrNull),
            updatedBy = when (val author = template.version?.author) {
                is RemoteConfigAuthor.Person -> author.name ?: author.email
                is RemoteConfigAuthor.ServiceAccount -> author.email
                null -> null
            },
            parameterCount = template.parameters.size,
            conditionCount = template.conditions.size,
        )
    }

    companion object {
        private const val BUILDS = 5
        private const val FEEDBACK = 5
        private const val COUNTS_AT_ONCE = 4
        private const val REPORT = "App Store Downloads"
        private const val MAX_BYTES = 50_000_000L

        internal fun firstTimeDownloads(headers: List<String>, rows: List<List<String>>): Int {
            val names = headers.map { it.trim().lowercase() }
            val count = names.indexOfFirst { it == "counts" || it == "count" }
            val type = names.indexOf("download type")
            return rows
                .filter { type < 0 || it.getOrNull(type)?.trim()?.startsWith("first", ignoreCase = true) == true }
                .sumOf {
                    it
                        .getOrNull(count)
                        ?.replace(",", "")
                        ?.trim()
                        ?.toDoubleOrNull() ?: 0.0
                }.roundToInt()
        }
    }
}
