package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import one.zerosixteen.stackconnect.core.model.PushAlertCategory

enum class RelayEvent {
    /** The device got a new identity: its subscription has to be reported. */
    REGISTERED,

    /** The owner is another one: every hook has to be made again. */
    HOOKS_LOST,
}

/**
 * The push service: it receives the webhooks and sends the messages. It never gets a token, a password or a key of an
 * account. Every call throws a [RelayError] when it fails, and [RelayError.NotConfigured] in a build without its address.
 */
interface PushRelay : RelayHooks {
    val isConfigured: Boolean

    val isRegistered: Flow<Boolean>

    val events: SharedFlow<RelayEvent>

    /** `null` before the device registers. */
    suspend fun identity(): RelayIdentity?

    /** The identity of this device, registering it when it has none. */
    suspend fun ensureRegistered(alertToken: String? = null): RelayIdentity

    suspend fun status(): RelayDeviceStatus

    /** Sends the FCM token when the push service has another one; `null` makes it forget the token. */
    suspend fun updateAlertToken(token: String?)

    /** Removes this device and everything it turned on. */
    suspend fun deleteDevice()

    /** Every category, the ones never set with their default. */
    suspend fun alertPreferences(): Map<PushAlertCategory, Boolean>

    suspend fun updateAlertPreferences(changes: Map<PushAlertCategory, Boolean>): Map<PushAlertCategory, Boolean>

    /** The device can move to the owner of the subscription: [RelayEvent.HOOKS_LOST] then follows. */
    suspend fun reportPurchases(purchases: List<RelayPurchase>): RelayEntitlementReport

    /** [RelayError.NotFound] when the push service does not follow the run. */
    suspend fun reportRunJobs(jobs: RelayRunJobs)
}

/** What delivers events to the push service. */
interface RelayHooks {
    suspend fun createHook(request: RelayHookRequest): RelayHook

    suspend fun hooks(): List<RelayHookSummary>

    suspend fun deleteHook(id: String)

    /** Every hook of every kind. The device stays registered. */
    suspend fun deleteAllHooks()

    /** One hook for the pipelines of an Azure DevOps project. */
    suspend fun createAzureProjectHook(projectId: String): RelayHook

    suspend fun azureProjectHooks(): List<RelayAzureProjectHookSummary>

    suspend fun deleteAzureProjectHook(id: String)

    suspend fun createAppStoreHook(): RelayHook

    suspend fun appStoreHooks(): List<RelayAppStoreHookSummary>

    suspend fun deleteAppStoreHook(id: String)

    /** For the App Store Server Notifications of one app. */
    suspend fun createRevenueHook(): RelayRevenueHook

    suspend fun revenueHooks(): List<RelayRevenueHook>

    /** Of both stores. */
    suspend fun deleteRevenueHook(id: String)

    /** One for each Google Play account; asking again keeps it and replaces its apps. */
    suspend fun registerPlayHook(request: RelayPlayHookRequest): RelayPlayHook

    suspend fun updatePlayHook(id: String, changes: RelayPlayHookChanges): RelayPlayHook

    suspend fun playHook(id: String): RelayPlayHook
}
