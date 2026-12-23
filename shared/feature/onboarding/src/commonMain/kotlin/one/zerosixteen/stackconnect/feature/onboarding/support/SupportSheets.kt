package one.zerosixteen.stackconnect.feature.onboarding.support

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.feature.onboarding.notices.LaunchHistory
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeOptions
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Instant

/** @param timesShown how often this kind was asked, this time included */
data class SupportRequest(
    val kind: SupportKind,
    val timesShown: Int,
    val shownCount: Int,
    val launchCount: Int,
    val isForced: Boolean = false,
)

/** Asks for support, rarely: one sheet in a launch at most, and none in the demo. */
class SupportSheets(
    private val preferences: PreferenceStore,
    private val flags: FeatureFlags,
    private val launches: LaunchHistory,
    private val offers: List<SupportOffer>,
    private val options: NoticeOptions,
    private val clock: Clock,
    private val analytics: AnalyticsTracker,
) {
    @Volatile
    private var hasShown = false
    private val writes = Mutex()

    val changes: Flow<Unit> = flags.changes
        .map { it.isEnabled(FeatureFlag.SUPPORT_SHEETS) }
        .distinctUntilChanged()
        .map { }

    /** What to ask for now, `null` for nothing. */
    suspend fun next(): SupportKind? {
        if (hasShown) return null
        options.forcedSupportSheet?.let { return it }
        val launch = launches.current()
        if (options.isDemo || !flags.isEnabled(FeatureFlag.SUPPORT_SHEETS)) return null
        val history = read().takeIf { SupportSchedule.isOpen(it, launch, clock.now()) }
        return history?.waiting?.firstOrNull { kind -> kind.offer == null || offer(kind)?.isEligible() == true }
    }

    fun offer(kind: SupportKind): SupportOffer? = kind.offer?.let { wanted -> offers.firstOrNull { it.kind == wanted } }

    suspend fun markShown(kind: SupportKind): SupportRequest {
        hasShown = true
        val isForced = options.forcedSupportSheet != null
        if (isForced) return SupportRequest(kind, timesShown = 1, shownCount = 1, launchCount = 1, isForced)
        val launch = launches.current()
        val history = change { it.shown(kind, launch, clock.now()) }
        return SupportRequest(kind, history.shownByKind[kind] ?: 1, history.shownCount, launch.count)
    }

    /** @param isDone the user did it, so it is never asked again */
    suspend fun onAnswer(kind: SupportKind, isDone: Boolean) {
        if (options.forcedSupportSheet != null) return
        change { history -> (if (isDone) history.retire(kind) else history).copy(unanswered = null) }
    }

    /** Counts the launch, and tells of the sheet the app was closed over in an earlier one. */
    suspend fun onLaunch() {
        launches.current()
        val kind = read().unanswered?.takeUnless { hasShown } ?: return
        change { it.copy(unanswered = null) }
        val details = mapOf(AnalyticsParameterKey.KIND to kind.raw.analytics)
        analytics.track(AnalyticsEvent.action(AnalyticsAction.SUPPORT_SHEET_ABANDONED, result = null, screen = null, details = details))
    }

    private suspend fun change(change: (SupportHistory) -> SupportHistory): SupportHistory = writes.withLock {
        change(read()).also { write(it) }
    }

    private suspend fun read() = SupportHistory(
        queue = preferences.get(PreferenceKeys.supportSheetsQueue).split(SEPARATOR).mapNotNull(SupportKind::fromRaw),
        retired = preferences.get(PreferenceKeys.supportSheetsRetired).mapNotNullTo(mutableSetOf(), SupportKind::fromRaw),
        shownCount = preferences.get(PreferenceKeys.supportSheetsShownCount),
        lastShownLaunch = preferences.get(PreferenceKeys.supportSheetsLastShownLaunch),
        lastShownAt = preferences.get(PreferenceKeys.supportSheetsLastShownAt).takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
        shownByKind = readCounts(preferences.get(PreferenceKeys.supportSheetsShownByKind)),
        unanswered = SupportKind.fromRaw(preferences.get(PreferenceKeys.supportSheetsUnansweredKind)),
    )

    private suspend fun write(history: SupportHistory) {
        preferences.set(PreferenceKeys.supportSheetsQueue, history.queue.joinToString(SEPARATOR) { it.raw })
        preferences.set(PreferenceKeys.supportSheetsRetired, history.retired.mapTo(mutableSetOf()) { it.raw })
        preferences.set(PreferenceKeys.supportSheetsShownCount, history.shownCount)
        preferences.set(PreferenceKeys.supportSheetsLastShownLaunch, history.lastShownLaunch)
        preferences.set(PreferenceKeys.supportSheetsLastShownAt, history.lastShownAt?.toEpochMilliseconds() ?: 0L)
        preferences.set(
            PreferenceKeys.supportSheetsShownByKind,
            history.shownByKind.entries.joinToString(SEPARATOR) { (kind, count) -> "${kind.raw}$COUNT_MARK$count" },
        )
        preferences.set(PreferenceKeys.supportSheetsUnansweredKind, history.unanswered?.raw.orEmpty())
    }

    private fun readCounts(text: String): Map<SupportKind, Int> = text
        .split(SEPARATOR)
        .mapNotNull { entry ->
            val kind = SupportKind.fromRaw(entry.substringBefore(COUNT_MARK)) ?: return@mapNotNull null
            entry.substringAfter(COUNT_MARK).toIntOrNull()?.let { kind to it }
        }.toMap()

    private companion object {
        const val SEPARATOR = ","
        const val COUNT_MARK = "="
    }
}
