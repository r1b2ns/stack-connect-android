package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Immutable
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditHostCatalog
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.errors
import one.zerosixteen.stackconnect.core.resources.method
import one.zerosixteen.stackconnect.core.resources.on_device
import one.zerosixteen.stackconnect.core.resources.telemetry
import one.zerosixteen.stackconnect.core.resources.today
import org.jetbrains.compose.resources.StringResource
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.toJavaInstant

internal enum class AuditFilter(val title: StringResource?, val text: String = "") {
    ALL(Res.string.all),
    APPLE(null, "Apple"),
    GOOGLE(null, "Google"),
    TELEMETRY(Res.string.telemetry),
    ON_DEVICE(Res.string.on_device),
    ERRORS(Res.string.errors),
    ;

    fun matches(event: AuditEventSummary): Boolean = when (this) {
        ALL -> true
        APPLE -> event.category == AuditCategory.APPLE
        GOOGLE -> event.category == AuditCategory.GOOGLE
        TELEMETRY -> event.category == AuditCategory.TELEMETRY
        ON_DEVICE -> event.category == AuditCategory.LOCAL
        ERRORS -> !event.isSuccess
    }
}

/** @param query looks in the host, the path and the method */
internal fun List<AuditEventSummary>.matching(filter: AuditFilter, query: String): List<AuditEventSummary> =
    StackSearch.filter(filter(filter::matches), query) { listOf(it.host, it.path, it.method) }

@Immutable
internal data class AuditDay(val date: LocalDate, val events: List<AuditEventSummary>)

/** In the order of the events, which is newest first. */
internal fun List<AuditEventSummary>.byDay(zone: ZoneId): List<AuditDay> =
    groupBy {
        it.date
            .toJavaInstant()
            .atZone(zone)
            .toLocalDate()
    }.map { (date, events) -> AuditDay(date, events) }

@Immutable
internal data class AuditDestination(
    val host: String,
    val requests: Int,
    val category: AuditCategory,
    val purpose: StringResource,
    val sent: Long,
    val received: Long,
)

/** Everything the app reached, the busiest first. */
internal fun List<AuditEventSummary>.destinations(): List<AuditDestination> = filter { it.kind == AuditEventKind.HTTP }
    .groupBy { it.host }
    .map { (host, events) ->
        val last = events.first()
        AuditDestination(
            host,
            events.size,
            last.category,
            AuditHostCatalog.entry(host, last.path).purpose,
            events.sumOf { it.bytesSent },
            events.sumOf { it.bytesReceived },
        )
    }.sortedWith(compareByDescending<AuditDestination> { it.requests }.thenBy { it.host })

/** Of today, only what went on the network. */
@Immutable
internal data class AuditTotals(val requests: Int = 0, val sent: Long = 0, val received: Long = 0)

internal fun List<AuditEventSummary>.totals(today: LocalDate, zone: ZoneId): AuditTotals {
    val events = filter {
        it.kind == AuditEventKind.HTTP && it.date
            .toJavaInstant()
            .atZone(zone)
            .toLocalDate() == today
    }
    return AuditTotals(events.size, events.sumOf { it.bytesSent }, events.sumOf { it.bytesReceived })
}
