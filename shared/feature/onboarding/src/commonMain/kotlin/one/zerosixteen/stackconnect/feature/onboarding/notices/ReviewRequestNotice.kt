package one.zerosixteen.stackconnect.feature.onboarding.notices

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.files.rememberReviewRequest
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.navigation.isReviewLaunch
import kotlin.time.Duration.Companion.seconds

/**
 * Asks for a review in the store after a sync that went well, every few launches. The support sheets ask too, so while they
 * are on this does not. It has no screen of its own, and by the rules of the store no question comes before its dialog.
 */
internal class ReviewRequestNotice(
    private val launches: LaunchHistory,
    private val flags: FeatureFlags,
    private val options: NoticeOptions,
    private val analytics: AnalyticsTracker,
) : LaunchNotice {
    override val id = "reviewRequest"
    override val level = NoticeLevel.REVIEW
    override val trigger = NoticeTrigger.AFTER_SYNC
    override val changes: Flow<Unit> = emptyFlow()

    override suspend fun isDue(): Boolean =
        !options.isDemo && !flags.isEnabled(FeatureFlag.SUPPORT_SHEETS) && isReviewLaunch(launches.current().count)

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val ask = rememberReviewRequest()
        LaunchedEffect(Unit) {
            if (ask != null) {
                onAsk()
                ask(onEnd)
                // The store may never answer, and other notices wait.
                delay(PATIENCE)
            }
            onEnd()
        }
    }

    internal fun onAsk() =
        analytics.track(AnalyticsEvent.action(AnalyticsAction.REVIEW_PROMPT_REQUESTED, result = null, screen = AnalyticsScreen.HOME))

    private companion object {
        val PATIENCE = 60.seconds
    }
}
