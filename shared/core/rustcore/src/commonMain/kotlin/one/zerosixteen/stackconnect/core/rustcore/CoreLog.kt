package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.CoreLogger
import io.github.r1b2ns.stackcore.LogLevel
import io.github.r1b2ns.stackcore.setCoreLogger
import one.zerosixteen.stackconnect.core.common.StackLog

/** The core's lines in the app's log. The core redacts them before it calls this, on threads of its own. */
internal object StackCoreLogger : CoreLogger {
    override fun log(level: LogLevel, target: String, message: String) = StackLog.core(target, level.toAppLevel(), message)
}

internal fun LogLevel.toAppLevel(): StackLog.CoreLevel = when (this) {
    LogLevel.ERROR -> StackLog.CoreLevel.ERROR
    LogLevel.WARN -> StackLog.CoreLevel.WARN
    LogLevel.INFO -> StackLog.CoreLevel.INFO
    LogLevel.DEBUG -> StackLog.CoreLevel.DEBUG
}

/** Once per process, before any account connects. Loads the native library: call it off the main thread. */
fun installCoreLogger(isDebug: Boolean) = setCoreLogger(StackCoreLogger, if (isDebug) LogLevel.DEBUG else LogLevel.INFO)
