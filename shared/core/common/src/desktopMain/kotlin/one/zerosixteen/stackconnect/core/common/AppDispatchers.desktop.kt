package one.zerosixteen.stackconnect.core.common

import kotlinx.coroutines.Dispatchers

actual fun platformDispatchers(): AppDispatchers =
    AppDispatchers(main = Dispatchers.Main, default = Dispatchers.Default, io = Dispatchers.IO)
