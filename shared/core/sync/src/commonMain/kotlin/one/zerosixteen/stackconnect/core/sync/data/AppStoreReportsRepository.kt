package one.zerosixteen.stackconnect.core.sync.data

import io.github.r1b2ns.stackcore.AnalyticsReport
import io.github.r1b2ns.stackcore.AnalyticsReportInstance
import io.github.r1b2ns.stackcore.AnalyticsReportRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.require
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant

/** What there is of a report. */
sealed interface ReportAnswer {
    /** Nobody asked Apple to make the reports of this app. */
    data object NotEnabled : ReportAnswer

    /** Apple has not made it yet. @param requestedAt when it was asked for from this device. */
    data class Waiting(val requestedAt: Instant?) : ReportAnswer

    /**
     * @param series `null` when the report has no numbers. @param isStopped nobody read the reports for long, so Apple makes no
     * new ones. @param savedAt set when this is an older copy, because the report could not be loaded.
     */
    data class Loaded(val series: ReportSeries?, val isStopped: Boolean, val savedAt: Instant? = null) : ReportAnswer
}

/** Downloads the analytics reports of Apple and reads them from their files. */
class AppStoreReportsRepository(
    private val connections: AccountConnections,
    private val store: AnalyticsReportStore,
    private val preferences: PreferenceStore,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    private val locks = WriteLocks()

    /** The latest one. Without an answer it is the last one that was saved, if there is any. */
    suspend fun load(accountId: String, key: AnalyticsReportKey, granularity: ReportGranularity, appName: String): Outcome<ReportAnswer> {
        val outcome = outcomeOf { read(accountId, key, granularity, appName) }
        if (outcome is Outcome.Success) return outcome
        val saved = store.reports(key, granularity).firstOrNull() ?: return outcome
        return outcomeOf { ReportAnswer.Loaded(series(saved.file), isStopped = false, saved.savedAt) }
    }

    private suspend fun read(accountId: String, key: AnalyticsReportKey, granularity: ReportGranularity, appName: String): ReportAnswer {
        val connection = connections.appStore(accountId).getOrThrow()
        val requests = all { connection.reportRequests(key.appId, pageToken = it) }
        val request = requests.firstOrNull { it.isRunning } ?: requests.firstOrNull { it.accessType == ONGOING } ?: requests.firstOrNull()
            ?: return ReportAnswer.NotEnabled
        val waiting = ReportAnswer.Waiting(requestedAt(key.appId))
        val report = all { connection.reports(request.id, key.category, it) }.named(key.name) ?: return waiting
        val latest = all { connection.reportInstances(report.id, granularity.name, it) }
            .maxByOrNull { it.processingDate.orEmpty() }
            ?: return waiting
        val name = "$appName-${latest.fileMark}"
        // Two screens can want the same one.
        val file = locks.withLock(key.appId, key.name, granularity.name) {
            store.find(key, granularity, name) ?: connection.download(latest, key, granularity, name)
        }
        return ReportAnswer.Loaded(series(file), isStopped = request.stoppedDueToInactivity == true)
    }

    /** Large reports come in several pieces. Each one goes to the file before the next is read. */
    private suspend fun AppStoreConnection.download(
        instance: AnalyticsReportInstance,
        key: AnalyticsReportKey,
        granularity: ReportGranularity,
        name: String,
    ): File {
        val segments = all { reportSegments(instance.id, it) }
        if (segments.isEmpty()) throw AppError.NotFound()
        return store.save(key, granularity, name) { out ->
            segments.forEachIndexed { index, segment ->
                val data = downloadSegment(segment.url, MAX_BYTES).getOrThrow()
                if (index == 0) Csv.write(data.headers, out)
                data.rows.forEach { Csv.write(it, out) }
            }
        }
    }

    private suspend fun series(file: File): ReportSeries? = withContext(dispatcher) {
        try {
            ReportTable.read(file)
        } catch (error: IOException) {
            throw AppError.Storage(error)
        }
    }

    /** Asks Apple to make every report of the app from now on. Also when it stopped because nobody read them. */
    suspend fun enable(account: AccountModel, appId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.ANALYTICS)
        locks.withLock(account.id, appId) {
            val connection = connections.appStore(account.id).getOrThrow()
            val _ = connection.createReportRequest(appId, ONGOING).recover {
                connection
                    .reportRequests(appId)
                    .getOrNull()
                    ?.items
                    ?.firstOrNull { it.isRunning }
            }
            preferences.set(PreferenceKeys.analyticsRequestedAt(appId), clock.now().toEpochMilliseconds())
        }
    }

    private suspend fun requestedAt(appId: String): Instant? =
        preferences.get(PreferenceKeys.analyticsRequestedAt(appId)).takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds)

    private suspend fun <T> all(page: suspend (token: String?) -> Outcome<Page<T>>): List<T> {
        val items = mutableListOf<T>()
        var token: String? = null
        // An answer that always has a next page must not keep this going forever.
        repeat(MAX_PAGES) {
            val answer = page(token).getOrThrow()
            items += answer.items
            token = answer.nextPageToken ?: return items
        }
        return items
    }

    private val AnalyticsReportRequest.isRunning: Boolean get() = accessType == ONGOING && stoppedDueToInactivity != true

    private val AnalyticsReportInstance.fileMark: String get() = processingDate?.filter(Char::isDigit)?.ifEmpty { null } ?: id

    /** Apple changes details of the names, such as "Standard" at the end. */
    private fun List<AnalyticsReport>.named(name: String): AnalyticsReport? {
        val wanted = name.normalized()
        return firstOrNull { it.name.orEmpty().normalized() == wanted } ?: firstOrNull {
            val other = it.name.orEmpty().normalized()
            other.isNotEmpty() && (wanted in other || other in wanted)
        }
    }

    private fun String.normalized(): String = lowercase().filter(Char::isLetterOrDigit)

    private companion object {
        const val ONGOING = "ONGOING"
        const val MAX_BYTES = 50_000_000L
        const val MAX_PAGES = 20
    }
}
