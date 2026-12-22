package one.zerosixteen.stackconnect.core.flags

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Read a flag through its policy ([AccountPolicies] and others) when it has one. */
interface FeatureFlags {
    /** The resolved values. A ViewModel combines this into its state; a composable never reads a flag. */
    val changes: StateFlow<FlagSnapshot>

    fun isEnabled(flag: FeatureFlag): Boolean = changes.value.isEnabled(flag)
}

data class ResolvedFlag(val isEnabled: Boolean, val source: FlagSource)

/** First match wins, in this order. */
enum class FlagSource { OVERRIDE, REMOTE, SESSION, DEFAULT }

data class FlagSnapshot(val flags: Map<FeatureFlag, ResolvedFlag>) {
    fun isEnabled(flag: FeatureFlag): Boolean = flags.getValue(flag).isEnabled
}

/** Values published in the remote configuration, by [FeatureFlag.remoteKey]. Holds only what is really published. */
interface RemoteFlagSource {
    val values: StateFlow<Map<String, Boolean>>

    /** Applies the values of an earlier launch, then fetches, then keeps listening. */
    fun start()

    /** Asks again, for each return to the foreground. */
    fun refresh()
}

/** Builds without Firebase, the fake data mode, tests and desktop: every flag has its default. */
object NoRemoteFlags : RemoteFlagSource {
    override val values: StateFlow<Map<String, Boolean>> = MutableStateFlow(emptyMap())

    override fun start() = Unit

    override fun refresh() = Unit
}

/** Overrides for this process or for good. Release builds have none. */
interface FlagOverrides {
    val values: StateFlow<Map<FeatureFlag, Boolean>>
}

object NoFlagOverrides : FlagOverrides {
    override val values: StateFlow<Map<FeatureFlag, Boolean>> = MutableStateFlow(emptyMap())
}

class DefaultFeatureFlags(
    private val isDebug: Boolean,
    overrides: FlagOverrides,
    remote: RemoteFlagSource,
    scope: CoroutineScope,
    /** Values of a mode of the app, like the fake data mode. */
    private val sessionDefaults: Map<FeatureFlag, Boolean> = emptyMap(),
) : FeatureFlags {
    override val changes: StateFlow<FlagSnapshot> = combine(overrides.values, remote.values, ::resolve)
        .stateIn(scope, SharingStarted.Eagerly, resolve(overrides.values.value, remote.values.value))

    private fun resolve(overrides: Map<FeatureFlag, Boolean>, remote: Map<String, Boolean>) = FlagSnapshot(
        FeatureFlag.entries.associateWith { flag ->
            val override = overrides[flag].takeIf { isDebug }
            val published = remote[flag.remoteKey]
            val session = sessionDefaults[flag]
            when {
                override != null -> ResolvedFlag(override, FlagSource.OVERRIDE)
                published != null -> ResolvedFlag(published, FlagSource.REMOTE)
                session != null -> ResolvedFlag(session, FlagSource.SESSION)
                else -> ResolvedFlag(if (isDebug) flag.debugDefault else flag.releaseDefault, FlagSource.DEFAULT)
            }
        },
    )
}

/** Overrides of one launch (intent extras), on top of the ones the debug menu stored. */
class DebugFlagOverrides(stored: StateFlow<Map<FeatureFlag, Boolean>>, scope: CoroutineScope) : FlagOverrides {
    private val launch = MutableStateFlow<Map<FeatureFlag, Boolean>>(emptyMap())

    override val values: StateFlow<Map<FeatureFlag, Boolean>> = combine(stored, launch) { kept, now -> kept + now }
        .stateIn(scope, SharingStarted.Eagerly, stored.value)

    fun setForThisLaunch(flags: Map<FeatureFlag, Boolean>) = launch.update { it + flags }
}
