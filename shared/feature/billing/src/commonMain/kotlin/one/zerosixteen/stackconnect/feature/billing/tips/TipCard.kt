package one.zerosixteen.stackconnect.feature.billing.tips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.billing.TipJar
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NowBanner
import one.zerosixteen.stackconnect.core.navigation.TipJarRoute
import one.zerosixteen.stackconnect.core.navigation.isReviewLaunch
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.enjoying_stackconnect
import one.zerosixteen.stackconnect.core.resources.its_free_and_open_source_if_it_saves_you
import one.zerosixteen.stackconnect.core.resources.tip_card_support
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.feature.billing.common.isKnownToBeAbsent
import org.jetbrains.compose.resources.stringResource

/** @param isForced shows the card at once, for a look at it in a debug build */
class TipCardOptions(val isForced: Boolean = false)

/**
 * The card on top of Now that asks for a tip: once the app proved useful, and never again after an answer. The support sheets
 * ask too, so while they are on this card does not.
 */
internal class TipCard(
    jar: TipJar,
    sync: Flow<SyncState>,
    entitlement: Flow<PushEntitlement>,
    flags: FeatureFlags,
    private val preferences: PreferenceStore,
    private val analytics: AnalyticsTracker,
    private val options: TipCardOptions,
) : NowBanner {
    override val id = "tipCard"
    private val isClosed = MutableStateFlow(false)
    private var isReported = false
    private var hasSynced = false

    private val isEarned: Flow<Boolean> = combine(
        preferences.observe(PreferenceKeys.reviewPromptLaunchCount),
        preferences.observe(PreferenceKeys.tipJarHasRetiredCard),
        jar.hasTipped,
        sync.map { state ->
            hasSynced = hasSynced || state.hasEndedWell
            hasSynced
        },
    ) { launches, isRetired, hasTipped, hasSynced ->
        launches >= MIN_LAUNCHES && !isReviewLaunch(launches) &&
            !isRetired && !hasTipped && hasSynced
    }

    private val isWelcome: Flow<Boolean> = combine(entitlement, flags.changes) { push, values ->
        push.isKnownToBeAbsent && !values.isEnabled(FeatureFlag.SUPPORT_SHEETS)
    }

    override val isShown: Flow<Boolean> = combine(jar.isOpen, isEarned, isWelcome, isClosed) { isOpen, isEarned, isWelcome, isClosed ->
        isOpen && !isClosed && (options.isForced || (isEarned && isWelcome))
    }.distinctUntilChanged()

    @Composable
    override fun Content(navigator: Navigator, modifier: Modifier) {
        val scope = rememberCoroutineScope()
        LaunchedEffect(Unit) { onShown() }
        TipCardView(
            onSupport = {
                tap(AnalyticsButton.OPEN_TIP_CARD)
                navigator.open(TipJarRoute)
                val _ = scope.launch { retire() }
            },
            onDismiss = { val _ = scope.launch { dismiss() } },
            modifier,
        )
    }

    /** Once for each start of the app, however often Now is opened. */
    internal fun onShown() {
        if (isReported) return
        isReported = true
        analytics.track(AnalyticsEvent.action(AnalyticsAction.TIP_CARD_SHOWN, result = null, screen = AnalyticsScreen.HOME))
    }

    internal suspend fun dismiss() {
        tap(AnalyticsButton.DISMISS_TIP_CARD)
        retire()
    }

    /** Any answer is one, also a look at the tips. The card leaves the screen while this is saved. */
    internal suspend fun retire() = withContext(NonCancellable) {
        // Remembered first: the card, and the scope of the tap with it, go when it closes.
        if (!options.isForced) preferences.set(PreferenceKeys.tipJarHasRetiredCard, true)
        isClosed.value = true
    }

    private fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.HOME))

    /** The state of a run that has just begun has no failure either. A later run that fails does not take the card away. */
    private val SyncState.hasEndedWell: Boolean
        get() = !isSyncing && lastRun?.run { mode == SyncMode.FULL && accountCount > 0 && hasSucceeded } == true

    private companion object {
        const val MIN_LAUNCHES = 10
    }
}

@Composable
internal fun TipCardView(onSupport: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) = StackMessageCard(
    stringResource(Res.string.its_free_and_open_source_if_it_saves_you),
    modifier,
    title = stringResource(Res.string.enjoying_stackconnect),
    icon = StackIcons.FavoriteFilled,
    onDismiss = onDismiss,
) {
    StackButton(stringResource(Res.string.tip_card_support), onSupport, emphasis = ButtonEmphasis.TONAL)
}

@StackScreenPreview
@Composable
private fun TipCardPreview() = PreviewTheme { TipCardView({}, {}) }
