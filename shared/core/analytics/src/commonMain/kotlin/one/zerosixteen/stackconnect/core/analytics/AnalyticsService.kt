package one.zerosixteen.stackconnect.core.analytics

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

/**
 * The single gate between the app and [sender]: applies the user's opt-out, adds the standard parameters and
 * holds screen views until the app is on screen, so a background start sends none.
 *
 * Everything goes through one queue, so callers never wait, the order is kept and an event sent before the
 * opt-out was read is decided by it.
 */
class AnalyticsService(
    private val sender: AnalyticsSender,
    private val preferences: PreferenceStore,
    scope: CoroutineScope,
    appInfo: AppInfo,
    isAppActive: Flow<Boolean>,
) : AnalyticsTracker, UserPropertySetter, CrashReporter {
    private val standard = mapOf(
        AnalyticsParameterKey.APP_VERSION to appInfo.versionName.analytics,
        AnalyticsParameterKey.BUILD_NUMBER to appInfo.versionCode.toString().analytics,
        AnalyticsParameterKey.PLATFORM to "android".analytics,
        AnalyticsParameterKey.OS_VERSION to appInfo.osVersion.analytics,
    )
    private val queue = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private var isEnabled: Boolean? = null
    private var isActive = false
    private val heldScreenViews = ArrayDeque<AnalyticsEvent>()
    private val userProperties = mutableMapOf<AnalyticsUserProperty, String>()

    init {
        inOrder { sender.setCollectionEnabled(enabled()) }
        scope.launch { for (step in queue) step() }
        scope.launch { isAppActive.distinctUntilChanged().collect { active -> inOrder { onActiveChanged(active) } } }
    }

    override fun track(event: AnalyticsEvent) = inOrder {
        when {
            !enabled() -> Unit
            event.name == AnalyticsEvent.SCREEN_VIEW && !isActive -> hold(event)
            else -> send(event)
        }
    }

    override fun setUserProperties(properties: Map<AnalyticsUserProperty, String>) = inOrder {
        val changed = properties.filter { (property, value) -> userProperties[property] != value }
        // Remembered while off, for when the user turns analytics on again.
        userProperties += properties
        if (enabled()) send(changed)
    }

    override fun recordNonFatal(error: Throwable, category: AnalyticsErrorCategory) = inOrder {
        if (category != AnalyticsErrorCategory.SERVER && category != AnalyticsErrorCategory.UNKNOWN) return@inOrder
        if (enabled()) sender.recordNonFatal(error::class.simpleName ?: "Unknown", scrubbed(error), category)
    }

    /** The switch in Settings. Returns when the setting is stored. */
    suspend fun setEnabled(isOn: Boolean) {
        val done = CompletableDeferred<Unit>()
        inOrder {
            apply(isOn)
            done.complete(Unit)
        }
        done.await()
    }

    private suspend fun apply(isOn: Boolean) {
        if (isOn == enabled()) return
        if (isOn) {
            sender.setCollectionEnabled(true)
            send(userProperties)
            send(AnalyticsEvent.analyticsEnabled)
        } else {
            heldScreenViews.clear()
            send(AnalyticsEvent.analyticsDisabled)
            sender.setCollectionEnabled(false)
        }
        isEnabled = isOn
        preferences.set(PreferenceKeys.analyticsEnabled, isOn)
    }

    private fun inOrder(block: suspend () -> Unit) {
        queue.trySend(block)
    }

    private suspend fun enabled(): Boolean =
        isEnabled ?: preferences.get(PreferenceKeys.analyticsEnabled).also { isEnabled = it }

    private suspend fun onActiveChanged(active: Boolean) {
        isActive = active
        if (!active) return
        val held = heldScreenViews.toList()
        heldScreenViews.clear()
        if (enabled()) held.forEach(::send)
    }

    private fun hold(event: AnalyticsEvent) {
        if (heldScreenViews.size == MAX_HELD) heldScreenViews.removeFirst()
        heldScreenViews.addLast(event)
    }

    private fun send(event: AnalyticsEvent) {
        val name = AnalyticsPayload.eventName(event.name) ?: return
        sender.send(name, AnalyticsPayload.parameters(event.parameters + standard))
    }

    private fun send(properties: Map<AnalyticsUserProperty, String>) = properties.entries
        .sortedBy {
            it.key.value
        }.forEach { (key, value) ->
            AnalyticsPayload.userProperty(key.value, value)?.let { sender.setUserProperty(it.first, it.second) }
        }

    /** The message can hold names or URLs: only the type and where it happened are kept. */
    private fun scrubbed(error: Throwable): Throwable = ScrubbedError(error::class.simpleName).withStackTraceOf(error)

    private companion object {
        const val MAX_HELD = 20
    }
}

internal class ScrubbedError(type: String?) : Exception(type)

internal expect fun Throwable.withStackTraceOf(other: Throwable): Throwable
