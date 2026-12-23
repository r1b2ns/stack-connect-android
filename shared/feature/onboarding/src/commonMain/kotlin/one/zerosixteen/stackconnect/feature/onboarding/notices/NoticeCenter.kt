package one.zerosixteen.stackconnect.feature.onboarding.notices

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheets
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** What decides when a notice may show. Follows the process, not one activity. */
class NoticeSignals(
    val isAppActive: Flow<Boolean>,
    val isLocked: Flow<Boolean>,
    /** Dialogs, sheets and covers on screen, those of the notices included. */
    val openWindows: StateFlow<Int>,
    /** A value each time a sync that the user could see ended well. */
    val successfulSyncs: Flow<Unit>,
)

/**
 * Decides which notice shows, when, and how many fit in one launch of the process: one at a time, what matters more
 * first, and never two promotions. It holds no screen: [NoticeHost] draws [current].
 */
class NoticeCenter(notices: List<LaunchNotice>, private val signals: NoticeSignals, private val scope: CoroutineScope) {
    private val log = StackLog.tag("Notices")

    // The order of registration decides between two of the same level.
    private val notices = notices.sortedBy { it.level }
    private val shown = MutableStateFlow<LaunchNotice?>(null)
    private val conditions = MutableStateFlow(Conditions())
    private val isStarted = AtomicBoolean()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    /** The notice on screen. */
    val current: StateFlow<LaunchNotice?> = shown.asStateFlow()

    /** @param shownLevels what already showed since the process started */
    private data class Conditions(
        val isActive: Boolean = false,
        val isLocked: Boolean = true,
        val coldStart: ColdStart = ColdStart.EXPECTED,
        val hasSynced: Boolean = false,
        val shownLevels: Set<NoticeLevel> = emptySet(),
        val hasJustEnded: Boolean = false,
    )

    private enum class ColdStart { EXPECTED, RUNNING, OVER }

    /** Only the first call does something. */
    fun start() {
        if (!isStarted.compareAndSet(false, true)) return
        scope.launch {
            signals.isAppActive.steady().collect { isActive ->
                change {
                    copy(
                        isActive = isActive,
                        coldStart = when {
                            isActive && coldStart == ColdStart.EXPECTED -> ColdStart.RUNNING
                            !isActive && coldStart == ColdStart.RUNNING -> ColdStart.OVER
                            else -> coldStart
                        },
                        hasSynced = hasSynced && isActive,
                    )
                }
            }
        }
        scope.launch { signals.isLocked.collect { change { copy(isLocked = it) } } }
        scope.launch { signals.successfulSyncs.collect { change { copy(hasSynced = isActive) } } }
        notices.forEach { notice -> scope.launch { notice.changes.collect { wake.trySend(Unit) } } }
        scope.launch { wake.receiveAsFlow().collect { showNext() } }
    }

    /** The window of [notice] has closed. */
    fun onEnd(notice: LaunchNotice) {
        if (!shown.compareAndSet(notice, null)) return
        change { copy(hasJustEnded = true) }
    }

    private suspend fun showNext() {
        while (canShow()) {
            if (conditions.value.hasJustEnded) {
                delay(PAUSE_BETWEEN)
                conditions.update { it.copy(hasJustEnded = false) }
            }
            val notice = notices.firstOrNull { isAllowed(it) && it.isDue() } ?: return
            // Reading that took time: something else may have taken the screen.
            if (!canShow()) return
            if (signals.openWindows.value > 0) {
                signals.openWindows.first { it == 0 }
                delay(PAUSE_AFTER_WINDOW)
                continue
            }
            log.i { "Shows ${notice.id}" }
            conditions.update { it.copy(shownLevels = it.shownLevels + notice.level) }
            shown.value = notice
        }
    }

    private fun canShow(): Boolean = conditions.value.run { isActive && !isLocked } && shown.value == null

    private fun isAllowed(notice: LaunchNotice): Boolean = conditions.value.run {
        val isInTime = when (notice.trigger) {
            NoticeTrigger.ANY_TIME -> true
            NoticeTrigger.COLD_START -> coldStart == ColdStart.RUNNING
            NoticeTrigger.AFTER_SYNC -> hasSynced
        }
        isInTime && shownLevels.none { it in excludedBy(notice.level) }
    }

    private fun change(change: Conditions.() -> Conditions) {
        conditions.update(change)
        wake.trySend(Unit)
    }

    internal companion object {
        val PAUSE_BETWEEN = 800.milliseconds
        val PAUSE_AFTER_WINDOW = 1.seconds

        /** The levels that leave no room for [level] in the same launch. */
        fun excludedBy(level: NoticeLevel): Set<NoticeLevel> = when (level) {
            NoticeLevel.REQUIRED, NoticeLevel.ONBOARDING -> emptySet()
            NoticeLevel.WHATS_NEW -> setOf(NoticeLevel.ONBOARDING)
            NoticeLevel.ANNOUNCEMENT -> setOf(NoticeLevel.ONBOARDING, NoticeLevel.WHATS_NEW)
            NoticeLevel.REVIEW, NoticeLevel.SUPPORT -> NoticeLevel.entries.toSet() - NoticeLevel.REQUIRED
        }
    }
}

/** Turning the device takes the app off the screen for a moment. That is not leaving it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Boolean>.steady(): Flow<Boolean> = distinctUntilChanged()
    .mapLatest { isActive ->
        if (!isActive) delay(LEAVING_TIME)
        isActive
    }.distinctUntilChanged()

private val LEAVING_TIME = 700.milliseconds

/** A sync ended well: one of the background does not count, the user was not there. */
internal fun Flow<SyncState>.successfulEnds(): Flow<Unit> = map { it.isSyncing to it.lastRun }
    .distinctUntilChanged()
    .scan(null as Pair<Boolean, SyncState.LastRun?>? to false) { (before, _), now ->
        now to (before?.first == true && !now.first && now.second?.hasPleased == true)
    }.filter { it.second }
    .map { }

private val SyncState.LastRun.hasPleased: Boolean get() = mode == SyncMode.FULL && accountCount > 0 && hasSucceeded

/** Draws the notice of the [center] over any screen. The first time it shows is the first time the user sees the app. */
internal class NoticeHost(private val center: NoticeCenter, private val sheets: SupportSheets) : AppOverlay {
    @Composable
    override fun Content(navigator: Navigator) {
        LaunchedEffect(center) {
            sheets.onLaunch()
            center.start()
        }
        val notice = center.current.collectAsStateWithLifecycle().value ?: return
        key(notice.id) { notice.Content(navigator, onEnd = { center.onEnd(notice) }) }
    }
}
