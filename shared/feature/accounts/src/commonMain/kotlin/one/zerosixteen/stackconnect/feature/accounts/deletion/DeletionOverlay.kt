package one.zerosixteen.stackconnect.feature.accounts.deletion

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.sync.deletion.Deletion
import one.zerosixteen.stackconnect.core.sync.deletion.DeletionRunner
import one.zerosixteen.stackconnect.feature.accounts.platform.KeepScreenOn
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions

/** Whatever screen asked for a deletion, this one covers the app until the user has seen how it ended. */
internal class DeletionOverlay(private val runner: DeletionRunner, private val restart: AppRestart) : AppOverlay {
    @Composable
    override fun Content(navigator: Navigator) {
        val deletion = runner.current.collectAsStateWithLifecycle().value ?: return
        val system = rememberSystemActions()
        val tracker = LocalAnalyticsTracker.current
        val scope = if (deletion is Deletion.One) "one" else "all"
        val provider = (deletion as? Deletion.One)?.account?.account?.providerType

        fun tap(button: AnalyticsButton) = tracker?.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.ACCOUNT_DELETION))

        if (deletion.outcome == null) KeepScreenOn()
        TrackedScreen(
            AnalyticsScreen.ACCOUNT_DELETION,
            buildMap {
                put(AnalyticsParameterKey.SCOPE, scope.analytics)
                provider?.let { put(AnalyticsParameterKey.KIND, it.raw.analytics) }
            },
        ) {
            DeletionScreen(
                deletion,
                DeletionActions(
                    onClose = {
                        tap(if (deletion.outcome?.isFailure == true) AnalyticsButton.CLOSE else AnalyticsButton.DONE)
                        runner.close()
                        // Also after a failed reset: part of what the screens show is gone.
                        if (deletion is Deletion.All) restart.restart()
                    },
                    onRetry = {
                        tap(AnalyticsButton.TRY_AGAIN)
                        runner.retry()
                    },
                    onOpen = { url ->
                        tap(AnalyticsButton.OPEN_WEBHOOK_SETTINGS)
                        system.openLink(url)
                    },
                ),
            )
        }
    }
}
