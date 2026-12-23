package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow

/** What matters more shows first. Above all of them are the app lock and the screen of a deletion. */
enum class NoticeLevel { REQUIRED, ONBOARDING, WHATS_NEW, ANNOUNCEMENT, REVIEW, SUPPORT }

enum class NoticeTrigger {
    /** Whenever it is due. */
    ANY_TIME,

    /** From the start of the process until the app first leaves the screen. */
    COLD_START,

    /** From a sync that went well until the app next leaves the screen. */
    AFTER_SYNC,
}

/**
 * Something the app shows on its own, over any screen. Bind it in the Koin module of the feature. The notice center shows
 * one at a time, never over an open dialog or sheet, and decides how many fit in one launch.
 */
interface LaunchNotice {
    val id: String
    val level: NoticeLevel
    val trigger: NoticeTrigger

    /** A value each time [isDue] may answer something else. */
    val changes: Flow<Unit>

    suspend fun isDue(): Boolean

    /** @param onEnd call it once, after the window has closed: the next notice may then show. */
    @Composable
    fun Content(navigator: Navigator, onEnd: () -> Unit)
}
