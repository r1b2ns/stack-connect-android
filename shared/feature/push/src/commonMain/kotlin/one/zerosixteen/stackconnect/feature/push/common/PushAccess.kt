package one.zerosixteen.stackconnect.feature.push.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.entitlement.PushReportTrigger
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.push_isnt_configured_in_this_build_of
import kotlin.time.Instant

/** What stands in the way of alerts, as the screens of the providers say it. */
sealed interface PushStatus {
    /** Nothing, or nothing known yet. */
    data object Ready : PushStatus

    data object Activating : PushStatus

    data object NeedsSubscription : PushStatus

    /** Google Play waits for a payment, or the user paused it. */
    data class Suspended(val isPaused: Boolean) : PushStatus

    data class Unavailable(val text: UiText, val canRetry: Boolean) : PushStatus
}

/** Whether a screen of push opens or the pages that sell the subscription do. */
enum class GateDecision { OPEN, SELL }

/** The subscription and the push service as every screen of push sees them. */
class PushAccess(
    private val entitlements: PushEntitlements,
    private val relay: PushRelay,
    private val store: PushStore,
    private val preferences: PreferenceStore,
) {
    val entitlement: Flow<PushEntitlement> = entitlements.state
    val current: PushEntitlement get() = entitlements.state.value

    val status: Flow<PushStatus> = combine(entitlements.state, relay.isRegistered) { state, _ -> state.toStatus() }.distinctUntilChanged()

    /** A purchase waits for its payment. */
    val isPending: Flow<Boolean> = store.isPending

    /** The switches of the kinds of alerts are kept by the push service: without this device on it there are none. */
    val isRegistered: Flow<Boolean> = relay.isRegistered

    /** Alerts can be turned on. Off always can. */
    val canTurnOn: Flow<Boolean> = combine(entitlements.state, relay.isRegistered) { state, _ -> state.hasAccess }.distinctUntilChanged()

    /** When the subscription ended, until the user answered what happens to the webhooks. */
    val lapse: Flow<Instant?> = combine(entitlements.state, preferences.observe(PreferenceKeys.pushLapsePromptShownAt)) { state, answered ->
        (state as? PushEntitlement.Lapsed)?.at?.takeIf { it.epochSeconds != answered }
    }.distinctUntilChanged()

    val isConfigured: Boolean get() = relay.isConfigured

    suspend fun answerLapse(at: Instant) = preferences.set(PreferenceKeys.pushLapsePromptShownAt, at.epochSeconds)

    suspend fun refresh(): PushEntitlement = entitlements.refresh()

    suspend fun hasSubscription(): Boolean = refresh().hasAccess

    /** What Google Play says the user owns is told to the push service again. */
    suspend fun restore(): PushReport = entitlements.report(PushReportTrigger.STORE).also { val _ = refresh() }

    fun openManagement() = store.openManagement()

    /** Nothing has to be asked: there is a subscription, or no push service at all. */
    val isOpenNow: Boolean get() = !isConfigured || entitlements.state.value.hasAccess

    /**
     * Without a subscription only the pages that sell it open. A subscription that waits for a payment, one that ended with a
     * question to answer, and a push service that says nothing open the screen, which tells it.
     */
    suspend fun gate(): GateDecision {
        val known = entitlements.state.value
        val state = if (known.hasAccess) known else refresh()
        val isOpen = when (state) {
            is PushEntitlement.Lapsed -> lapse.first() != null
            PushEntitlement.None -> false
            else -> true
        }
        return if (isOpen) GateDecision.OPEN else GateDecision.SELL
    }
}

private fun PushEntitlement.toStatus(): PushStatus = when (this) {
    is PushEntitlement.Active, PushEntitlement.Loading -> PushStatus.Ready
    PushEntitlement.Activating -> PushStatus.Activating
    is PushEntitlement.Suspended -> PushStatus.Suspended(isPaused)
    is PushEntitlement.Lapsed, PushEntitlement.None -> PushStatus.NeedsSubscription
    is PushEntitlement.Unreadable -> PushStatus.Unavailable(PushFailure.of(error).text, canRetry = true)
    PushEntitlement.NotConfigured -> PushStatus.Unavailable(UiText.of(Res.string.push_isnt_configured_in_this_build_of), canRetry = false)
}
