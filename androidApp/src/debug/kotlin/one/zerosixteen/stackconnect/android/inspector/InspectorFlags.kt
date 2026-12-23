package one.zerosixteen.stackconnect.android.inspector

import io.github.r1b2ns.stackaudit.FlagProvider
import io.github.r1b2ns.stackaudit.FlagValue
import io.github.r1b2ns.stackaudit.StackAudit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.flags.DefaultFeatureFlags
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FlagOverrides
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.RemoteFlagSource

/**
 * Shows the flags in StackAudit and applies what is changed there, at once. The app reads its flags as one snapshot, so
 * all of them are handed over when they are resolved and not one by one when a screen asks.
 *
 * @param below the overrides of the launch and of the stored debug values. The viewer wins over them.
 */
class InspectorFlags(
    private val below: FlagOverrides,
    private val remote: RemoteFlagSource,
    private val scope: CoroutineScope,
    private val sessionDefaults: Map<FeatureFlag, Boolean>,
) : FlagOverrides {
    private val viewer = MutableStateFlow<Map<FeatureFlag, Boolean>>(emptyMap())

    override val values: StateFlow<Map<FeatureFlag, Boolean>> = combine(below.values, viewer) { others, chosen -> others + chosen }
        .stateIn(scope, SharingStarted.Eagerly, below.values.value)

    /** Call it after StackAudit has started: until then there is no viewer to change anything. */
    fun start() {
        viewer.value = StackAudit.flags.currentOverrides.value
            .byFlag()
        scope.launch { StackAudit.flags.currentOverrides.collect { viewer.value = it.byFlag() } }
        // What the app would have without the viewer.
        val resolved = DefaultFeatureFlags(isDebug = true, below, remote, scope, sessionDefaults)
        scope.launch { resolved.changes.collect(::show) }
    }

    private fun show(snapshot: FlagSnapshot) {
        val published = snapshot.flags.filterValues { it.source == FlagSource.REMOTE }.mapKeys { it.key.key }
        val flags = StackAudit.flags.wrap(FlagProvider { key -> published[key]?.let { FlagValue.Bool(it.isEnabled) } }, PROVIDER)
        snapshot.flags.forEach { (flag, value) ->
            val default = if (value.source == FlagSource.REMOTE) flag.debugDefault else value.isEnabled
            // The answer is not used: the same override reaches the app through `values`.
            val _ = flags.bool(flag.key, default)
        }
    }

    private fun Map<String, FlagValue>.byFlag(): Map<FeatureFlag, Boolean> = entries
        .mapNotNull { (key, value) ->
            FeatureFlag.fromKey(key)?.let { flag -> (value as? FlagValue.Bool)?.let { flag to it.value } }
        }.toMap()

    companion object {
        const val PROVIDER = "feature_flags"
    }
}
