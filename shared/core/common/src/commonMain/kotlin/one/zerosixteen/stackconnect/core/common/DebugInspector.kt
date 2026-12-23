package one.zerosixteen.stackconnect.core.common

/**
 * A look inside the running app for whoever develops it: requests, events, flags. Only debug builds of the Android app
 * have one, and only that module knows which library it is.
 */
interface DebugInspector {
    /** The name of the product, for the row that opens it. */
    val name: String

    val isRunning: Boolean

    /** Once per process, before the app reads its data. Does nothing where an inspector must not run. */
    fun start()

    /** `false` when it is not running, or while the app is locked. */
    fun open(): Boolean
}

/** Release builds, tests and the desktop. */
object NoDebugInspector : DebugInspector {
    override val name = ""
    override val isRunning = false

    override fun start() = Unit

    override fun open() = false
}
