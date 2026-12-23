package one.zerosixteen.stackconnect.core.common

import kotlinx.coroutines.flow.StateFlow

/** Whether the device has a validated connection. Changes to the outside world are refused without one. */
interface Connectivity {
    val isOnline: StateFlow<Boolean>
}

/** Throws [AppError.Offline] without a connection, before anything is sent. */
fun Connectivity.requireOnline() {
    if (!isOnline.value) throw AppError.Offline()
}
