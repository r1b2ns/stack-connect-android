package one.zerosixteen.stackconnect.feature.onboarding.support

import one.zerosixteen.stackconnect.core.navigation.SupportOfferKind
import one.zerosixteen.stackconnect.feature.onboarding.notices.Launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** One way to support the project. [raw] is stored and goes to analytics: never rename it. */
enum class SupportKind(val raw: String, val offer: SupportOfferKind? = null) {
    // The order of the first round: what costs nothing comes first.
    OPEN_SOURCE("openSource"),
    GITHUB_STAR("gitHubStar"),
    STORE_RATING("appStoreRating"),
    PUSH_PLAN("pushPlan", SupportOfferKind.PUSH_PLAN),
    TIP_JAR("tipJar", SupportOfferKind.TIP_JAR),
    ;

    companion object {
        fun fromRaw(raw: String): SupportKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * What the app remembers about the sheets it showed.
 *
 * @param queue the order of the next ones
 * @param retired never asked again: the user did it
 * @param unanswered shown, and the app ended before an answer
 */
data class SupportHistory(
    val queue: List<SupportKind> = SupportKind.entries,
    val retired: Set<SupportKind> = emptySet(),
    val shownCount: Int = 0,
    val lastShownLaunch: Int = 0,
    val lastShownAt: Instant? = null,
    val shownByKind: Map<SupportKind, Int> = emptyMap(),
    val unanswered: SupportKind? = null,
) {
    /** The next ones, in order. A kind a later version added goes last. */
    val waiting: List<SupportKind> get() = (queue + (SupportKind.entries - queue.toSet())).distinct() - retired

    /** Showing it already counts as "Not now": if the app is closed over it, it does not come back next time. */
    fun shown(kind: SupportKind, launch: Launch, now: Instant): SupportHistory = copy(
        queue = waiting - kind + kind,
        shownCount = shownCount + 1,
        lastShownLaunch = launch.count,
        lastShownAt = now,
        shownByKind = shownByKind + (kind to (shownByKind[kind] ?: 0) + 1),
        unanswered = kind,
    )

    fun retire(kind: SupportKind): SupportHistory = copy(queue = queue - kind, retired = retired + kind)
}

/** When the next sheet may show: later and later, however often the user says no. */
object SupportSchedule {
    fun isOpen(history: SupportHistory, launch: Launch, now: Instant): Boolean {
        val lastShownAt = history.lastShownAt
        if (history.shownCount == 0 || lastShownAt == null) return launch.count >= FIRST.launches && now - launch.firstSeenAt >= FIRST.time
        val pause = PAUSES[(history.shownCount - 1).coerceAtMost(PAUSES.lastIndex)]
        return launch.count - history.lastShownLaunch >= pause.launches && now - lastShownAt >= pause.time
    }

    private data class Pause(val launches: Int, val time: Duration)

    private val FIRST = Pause(5, 3.days)
    private val PAUSES = listOf(Pause(3, 3.days), Pause(4, 7.days), Pause(6, 14.days), Pause(10, 30.days), Pause(16, 60.days))
}
