package one.zerosixteen.stackconnect.android

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import one.zerosixteen.stackconnect.core.common.Connectivity

/** Follows the default network. Online means Android has checked that it reaches the internet. */
class AndroidConnectivity(context: Context) : Connectivity {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    override val isOnline = MutableStateFlow(manager.getNetworkCapabilities(manager.activeNetwork).isValidated)

    init {
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    isOnline.value = capabilities.isValidated
                }

                override fun onLost(network: Network) {
                    isOnline.value = false
                }
            },
        )
    }

    private val NetworkCapabilities?.isValidated: Boolean
        get() = this?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}
