package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.today
import one.zerosixteen.stackconnect.core.resources.yesterday
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.common.asDayTitle
import one.zerosixteen.stackconnect.feature.code.common.day
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import kotlin.time.Duration.Companion.days

/** Commits of one day, in the order of the history. [day] is `null` for what comes before any commit with a date. */
@Immutable
data class CommitDay(val id: Int, val day: LocalDate?, val commits: List<CommitRow>)

/**
 * The history in days. The order is kept: an older commit between newer ones starts a day of its own, and one without a date
 * joins the day before it.
 */
internal fun List<CommitRow>.byDay(): List<CommitDay> {
    val days = mutableListOf<CommitDay>()
    for (commit in this) {
        val day = commit.date?.day()
        val last = days.lastOrNull()
        if (last != null && (day == null || day == last.day)) {
            days[days.lastIndex] = last.copy(commits = last.commits + commit)
        } else {
            days += CommitDay(days.size, day, listOf(commit))
        }
    }
    return days
}

@Composable
internal fun dayTitle(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> stringResource(Res.string.today)
    today.minusDays(1) -> stringResource(Res.string.yesterday)
    else -> day.asDayTitle(today)
}
