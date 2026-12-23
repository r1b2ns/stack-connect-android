package one.zerosixteen.stackconnect.core.sync

/** Syncs while nobody looks. */
interface SyncScheduler {
    /** About every 30 minutes, when there is a connection. Safe to call at every start. */
    fun schedulePeriodic()

    /** Now: something outside the app says there is news. */
    fun requestNow()

    fun cancel()
}

/** The desktop app syncs only while it is open. */
object NoSyncScheduler : SyncScheduler {
    override fun schedulePeriodic() = Unit

    override fun requestNow() = Unit

    override fun cancel() = Unit
}
