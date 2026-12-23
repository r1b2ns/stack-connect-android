package one.zerosixteen.stackconnect.core.push.entitlement

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement.End
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayEntitlement
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayEvent
import one.zerosixteen.stackconnect.core.push.trackReportFailure
import kotlin.time.Clock
import kotlin.time.Instant

class RelayPushEntitlements(
    private val relay: PushRelay,
    private val store: PushStore,
    private val preferences: PreferenceStore,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
    private val clock: Clock,
) : PushEntitlements {
    private val log = StackLog.tag("PushEntitlement")
    private val reporting = Mutex()
    private var isRegistering = false
    private val current = MutableStateFlow(if (relay.isConfigured) PushEntitlement.Loading else PushEntitlement.NotConfigured)

    override val state: StateFlow<PushEntitlement> = current.asStateFlow()

    /** What the push service answered last. */
    @Serializable
    private data class Known(val canPush: Boolean, val entitlement: RelayEntitlement? = null)

    /** Once for each process. */
    fun start() {
        if (!relay.isConfigured) return
        scope.launch {
            relay.events.filter { it == RelayEvent.REGISTERED && !isRegistering }.collect {
                scope.launch { val _ = report(PushReportTrigger.REGISTRATION) }
            }
        }
        scope.launch { store.changes.collect { val _ = report(PushReportTrigger.STORE_CHANGE) } }
        scope.launch {
            if (preferences.get(PreferenceKeys.pushEntitlementReportPending)) {
                val _ = report(PushReportTrigger.LAUNCH)
            } else {
                val _ = refresh()
            }
        }
    }

    override suspend fun refresh(): PushEntitlement {
        if (!relay.isConfigured) return PushEntitlement.NotConfigured
        val result = try {
            if (relay.identity() == null) {
                if (store.subscriptions().isNullOrEmpty()) PushEntitlement.None else PushEntitlement.Activating
            } else {
                val status = relay.status()
                val known = Known(status.canPush, status.entitlement)
                remember(known)
                known.toState()
            }
        } catch (error: RelayError) {
            log.w { "Not read: ${error.category}" }
            fromMemory() ?: PushEntitlement.Unreadable(error)
        }
        // Bought, and the push service does not say so: it is told now.
        val isUnknown = result == PushEntitlement.None || result is PushEntitlement.Lapsed || result == PushEntitlement.Activating
        if (isUnknown && !store.subscriptions().isNullOrEmpty()) {
            current.value = PushEntitlement.Activating
            val _ = report(PushReportTrigger.ACTIVATION)
            return current.value
        }
        current.value = result
        return result
    }

    override suspend fun accountId(): String? {
        if (!relay.isConfigured) return null
        return try {
            relay.ensureRegistered().ownerId
        } catch (error: RelayError) {
            log.e { "No account id for the purchase: ${error.category}" }
            null
        }
    }

    override suspend fun report(trigger: PushReportTrigger): PushReport = reporting.withLock {
        if (!relay.isConfigured) return@withLock PushReport.Skipped
        try {
            if (relay.identity() == null) {
                if (!trigger.registersDevice) return@withLock PushReport.Skipped
                isRegistering = true
                try {
                    val _ = relay.ensureRegistered()
                } finally {
                    isRegistering = false
                }
            }
            val purchases = store.subscriptions()?.map { it.purchase } ?: return@withLock unreadableStore()
            val answer = relay.reportPurchases(purchases)
            // Google Play refunds what nobody confirms: until the push service did, it is told again on each launch.
            preferences.set(PreferenceKeys.pushEntitlementReportPending, answer.acknowledged == false)
            val known = Known(answer.canPush, answer.entitlement)
            remember(known)
            val state = known.toState()
            current.value = if (!state.hasAccess && purchases.isNotEmpty() && state == PushEntitlement.None) {
                PushEntitlement.Activating
            } else {
                state
            }
            PushReport.Reported(answer.canPush)
        } catch (error: RelayError) {
            log.e { "Report failed ($trigger): ${error.category}" }
            if (error.canWorkLater) {
                preferences.set(PreferenceKeys.pushEntitlementReportPending, true)
            }
            analytics.trackReportFailure(error)
            if (current.value == PushEntitlement.Loading) current.value = fromMemory() ?: PushEntitlement.Unreadable(error)
            PushReport.Failed(error)
        }
    }

    /** The identity can be readable after the phone is unlocked. */
    private val RelayError.canWorkLater: Boolean get() = isRetryable || this is RelayError.NotRegistered

    private suspend fun unreadableStore(): PushReport {
        preferences.set(PreferenceKeys.pushEntitlementReportPending, true)
        return PushReport.Failed(RelayError.Network())
    }

    private suspend fun remember(known: Known) = preferences.set(PreferenceKeys.pushEntitlementLast, StackJson.encodeToString(known))

    /** Without an answer the last one counts, until the date it gave. */
    private suspend fun fromMemory(): PushEntitlement? {
        val text = preferences.get(PreferenceKeys.pushEntitlementLast)
        val known = try {
            if (text.isEmpty()) return null else StackJson.decodeFromString<Known>(text)
        } catch (_: SerializationException) {
            return null
        }
        val end = known.entitlement?.let { it.graceUntil ?: it.expiresAt }?.let(::instant)
        return if (known.canPush && end != null && end < clock.now()) null else known.toState()
    }

    private fun Known.toState(): PushEntitlement {
        val plan = PushPlan.of(entitlement?.productId)
        val status = entitlement?.status
        val lapsedAt = entitlement?.lapsedAt
        return when {
            canPush -> PushEntitlement.Active(plan, entitlement?.end())
            status == RelayEntitlement.BILLING_RETRY -> PushEntitlement.Suspended(plan, isPaused = false)
            status == RelayEntitlement.PAUSED -> PushEntitlement.Suspended(plan, isPaused = true)
            status == RelayEntitlement.PENDING -> PushEntitlement.None
            lapsedAt != null -> PushEntitlement.Lapsed(instant(lapsedAt))
            else -> PushEntitlement.None
        }
    }

    private fun RelayEntitlement.end(): End? {
        val expiry = expiresAt?.let(::instant)
        return when {
            status == RelayEntitlement.GRACE -> (graceUntil?.let(::instant) ?: expiry)?.let { End.Grace(it) }
            expiry == null -> null
            autoRenew == false -> End.Expires(expiry)
            else -> End.Renews(expiry)
        }
    }

    private fun instant(seconds: Double) = Instant.fromEpochMilliseconds((seconds * 1000).toLong())
}
