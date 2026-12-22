package one.zerosixteen.stackconnect.core.analytics

internal actual fun Throwable.withStackTraceOf(other: Throwable): Throwable = apply { stackTrace = other.stackTrace }
