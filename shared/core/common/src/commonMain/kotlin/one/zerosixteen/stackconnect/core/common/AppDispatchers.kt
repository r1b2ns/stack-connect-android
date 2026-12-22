package one.zerosixteen.stackconnect.core.common

import kotlinx.coroutines.CoroutineDispatcher

/** Injected instead of the `Dispatchers` object, so tests control time and threads. */
data class AppDispatchers(
    val main: CoroutineDispatcher,
    val default: CoroutineDispatcher,
    val io: CoroutineDispatcher,
)

expect fun platformDispatchers(): AppDispatchers
