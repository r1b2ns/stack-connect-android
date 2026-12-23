package one.zerosixteen.stackconnect.android.inspector

/**
 * When StackAudit may run. Not in the demo, whose captures and tests must stay free of it, and not in tests: its events
 * and its sensors would leak from one into the next.
 */
object InspectorStartPolicy {
    fun shouldStart(isDebug: Boolean, isFakeData: Boolean, isTest: Boolean): Boolean = isDebug && !isFakeData && !isTest
}

/** JUnit is on the class path of tests only, on the computer and on a device. */
internal fun isTestProcess(): Boolean = try {
    Class.forName("org.junit.Test")
    true
} catch (_: ClassNotFoundException) {
    false
}
