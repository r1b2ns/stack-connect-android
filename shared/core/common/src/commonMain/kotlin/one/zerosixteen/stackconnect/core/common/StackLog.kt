package one.zerosixteen.stackconnect.core.common

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity

/**
 * The app's log. One tag per module (`Sync`, `PushRelay`), `core.<target>` for lines of the Rust core.
 *
 * Never log tokens, keys, bodies, full URLs of code hosts, the relay address or account names.
 */
object StackLog {
    fun tag(name: String): Logger = Logger.withTag(name)

    /** A line the Rust core reports, already redacted by it. */
    fun core(target: String, level: CoreLevel, message: String) {
        val logger = tag("core.$target")
        when (level) {
            CoreLevel.ERROR -> logger.e { message }
            CoreLevel.WARN -> logger.w { message }
            CoreLevel.INFO -> logger.i { message }
            CoreLevel.DEBUG -> logger.d { message }
        }
    }

    /** Called once at start: everything in debug builds, `Info` and above in release. */
    fun configure(isDebug: Boolean) = Logger.setMinSeverity(if (isDebug) Severity.Verbose else Severity.Info)

    enum class CoreLevel { ERROR, WARN, INFO, DEBUG }
}
