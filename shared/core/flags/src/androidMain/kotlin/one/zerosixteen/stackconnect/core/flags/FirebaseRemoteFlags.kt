package one.zerosixteen.stackconnect.core.flags

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.common.StackLog

/** Remote Config. Configuration, not tracking: it runs even when the user turned analytics off. */
internal class FirebaseRemoteFlags(private val config: FirebaseRemoteConfig, isDebug: Boolean) : RemoteFlagSource {
    private val log = StackLog.tag("Flags")
    private val published = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val values: StateFlow<Map<String, Boolean>> = published

    init {
        config.setConfigSettingsAsync(
            remoteConfigSettings { minimumFetchIntervalInSeconds = if (isDebug) 0 else RELEASE_INTERVAL_SECONDS },
        )
    }

    override fun start() {
        config.activate().addOnCompleteListener {
            publish()
            refresh()
        }
        config.addOnConfigUpdateListener(
            object : ConfigUpdateListener {
                override fun onUpdate(configUpdate: ConfigUpdate) {
                    config.activate().addOnCompleteListener { publish() }
                }

                override fun onError(error: FirebaseRemoteConfigException) = log.w { "Live updates stopped: ${error.code}" }
            },
        )
    }

    override fun refresh() {
        config.fetchAndActivate().addOnCompleteListener { task ->
            if (!task.isSuccessful) log.w { "Fetch failed: ${task.exception?.javaClass?.simpleName}" }
            publish()
        }
    }

    private fun publish() {
        published.value = FeatureFlag.entries
            .mapNotNull { flag ->
                val value = config.getValue(flag.remoteKey)
                if (value.source != FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) return@mapNotNull null
                // A parameter that is not a Boolean counts as not published.
                runCatching { value.asBoolean() }.getOrNull()?.let { flag.remoteKey to it }
            }.toMap()
    }

    private companion object {
        const val RELEASE_INTERVAL_SECONDS = 3_600L
    }
}

/** `null` when this build has no Firebase configuration. */
fun createFirebaseRemoteFlags(context: Context, isDebug: Boolean): RemoteFlagSource? {
    if (FirebaseApp.getApps(context).isEmpty()) return null
    return FirebaseRemoteFlags(FirebaseRemoteConfig.getInstance(), isDebug)
}
