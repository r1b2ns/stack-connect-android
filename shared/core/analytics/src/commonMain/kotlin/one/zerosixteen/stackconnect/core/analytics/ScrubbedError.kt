package one.zerosixteen.stackconnect.core.analytics

/** Stands for an error whose message must not leave the device. Its own message is the type of that error. */
internal class ScrubbedError(type: String?, cause: Throwable?) : Exception(type, cause)

/** The message can hold names or URLs: only the types, of the causes too, and where they happened are kept. */
internal fun Throwable.scrubbed(): Throwable = scrubbed(depth = 0)

/** Causes can refer to each other. Crashlytics reads no more than this either. */
private const val MAX_CAUSES = 8

private fun Throwable.scrubbed(depth: Int): Throwable =
    ScrubbedError(this::class.simpleName, cause?.takeIf { depth < MAX_CAUSES }?.scrubbed(depth + 1)).withStackTraceOf(this)

internal expect fun Throwable.withStackTraceOf(other: Throwable): Throwable

/**
 * Crashlytics sends the message of a crash as it is. This stands before it: the crash goes on without its message, with
 * its type and its stack trace. Call it once Firebase has started, so that its handler is the one that comes next. The
 * log of the device still has the message: Android writes it before it asks any handler.
 */
fun scrubCrashes() {
    val next = Thread.getDefaultUncaughtExceptionHandler() ?: return
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        // A crash that cannot be cleaned, such as without memory, is still a crash to know about: without its message.
        next.uncaughtException(thread, runCatching { error.scrubbed() }.getOrElse { ScrubbedError(null, cause = null) })
    }
}
