package one.zerosixteen.stackconnect.core.flags

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore

/** What the debug menu stored under `featureFlag.<name>`. */
class StoredFlagOverrides(private val preferences: PreferenceStore, scope: CoroutineScope) {
    val values: StateFlow<Map<FeatureFlag, Boolean>> =
        combine(FeatureFlag.entries.map { preferences.observe(PreferenceKeys.featureFlagOverride(it.key)) }) { stored ->
            FeatureFlag.entries
                .zip(stored)
                .mapNotNull { (flag, text) ->
                    when (text) {
                        ON -> flag to true
                        OFF -> flag to false
                        else -> null
                    }
                }.toMap()
        }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** `null` removes the override. */
    suspend fun set(flag: FeatureFlag, isEnabled: Boolean?) {
        val key = PreferenceKeys.featureFlagOverride(flag.key)
        when (isEnabled) {
            null -> preferences.remove(key)
            true -> preferences.set(key, ON)
            false -> preferences.set(key, OFF)
        }
    }

    suspend fun reset() = FeatureFlag.entries.forEach { set(it, null) }

    private companion object {
        const val ON = "on"
        const val OFF = "off"
    }
}
