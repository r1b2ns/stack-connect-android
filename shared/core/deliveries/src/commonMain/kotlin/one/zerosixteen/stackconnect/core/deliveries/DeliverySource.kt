package one.zerosixteen.stackconnect.core.deliveries

import kotlin.time.Instant

interface DeliverySource {
    /** The newest first. Stored data only, never the network. */
    suspend fun deliveries(now: Instant): List<Delivery>
}

/** Follows the builds that TestFlight still processes, while Now is open. */
interface DeliveryBuildPolling {
    /** Whether a build of the last hours still processes. */
    suspend fun processing(now: Instant): Boolean

    /** One request for each app. `true` when the stored data changed. It tells nobody that a delivery ended. */
    suspend fun poll(now: Instant): Boolean
}

/** Tells the user that deliveries ended while the app was not open. Bind one to have it. */
fun interface DeliveryNotifier {
    suspend fun notifyEnded(deliveries: List<Delivery>)
}
