package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.CIPushScope

/** Debug builds are a sandbox: they register without a proof from Google Play. */
@Serializable
enum class RelayEnvironment {
    @SerialName("sandbox")
    SANDBOX,

    @SerialName("production")
    PRODUCTION,
    ;

    val raw: String get() = name.lowercase()
}

/** This device on the push service. Kept with the secrets: [deviceSecret] signs in every other call. */
@Serializable
data class RelayIdentity(
    /** Also what a purchase of StackConnect Push carries as its obfuscated account id. */
    val ownerId: String,
    val deviceId: String,
    val deviceSecret: String,
    val environment: RelayEnvironment,
    /** The Keystore key the push service accepted for this device; `null` without one. */
    val keyAlias: String? = null,
) {
    override fun toString(): String = "RelayIdentity($environment, hasKey=${keyAlias != null})"
}

@Serializable
data class RelayDeviceStatus(
    val ownerId: String,
    val deviceId: String,
    val environment: RelayEnvironment,
    /** The owner has access to push now. */
    val canPush: Boolean,
    val hasAlertToken: Boolean = false,
    val attested: Boolean = false,
    /** Calls that change something are refused until the device proves itself. */
    val needsAttestation: Boolean = false,
    val entitlement: RelayEntitlement? = null,
)

/** The subscription as the push service last saw it. Dates are unix seconds. */
@Serializable
data class RelayEntitlement(
    val status: String,
    val productId: String? = null,
    val expiresAt: Double? = null,
    val graceUntil: Double? = null,
    val autoRenew: Boolean? = null,
    val lapsedAt: Double? = null,
    /** The store that sold it: `appStore` or `googlePlay`. */
    val store: String? = null,
) {
    val givesAccess: Boolean get() = status == ACTIVE || status == GRACE

    /** It ended, and the push service wrote down when. */
    val hasLapsed: Boolean get() = lapsedAt != null && !givesAccess

    companion object {
        const val ACTIVE = "active"
        const val GRACE = "grace"
        const val PENDING = "pending"
        const val BILLING_RETRY = "billing_retry"
        const val PAUSED = "paused"
        const val EXPIRED = "expired"
        const val REVOKED = "revoked"
    }
}

/** One purchase of Google Play. `toString` hides the token. */
@Serializable
data class RelayPurchase(val productId: String, val purchaseToken: String) {
    override fun toString(): String = "RelayPurchase($productId)"
}

@Serializable
data class RelayEntitlementReport(
    val ownerId: String,
    val canPush: Boolean,
    val entitlement: RelayEntitlement? = null,
    /** `false`: Google Play was not told yet that the purchase was delivered, so report it again on the next launch. */
    val acknowledged: Boolean? = null,
)

@Serializable
data class RelayHookRequest(
    /** `CodeHostKind.raw`. */
    val host: String,
    val accountId: String,
    val repositoryId: String,
    val repositoryName: String,
    val scope: CIPushScope,
    /** The names the person has on the host, in lowercase. */
    val actorLogins: List<String>,
    /** GitLab and Azure DevOps name people by id in what they deliver. */
    val actorIds: List<String>? = null,
    val externalRepositoryId: String? = null,
    val externalProjectId: String? = null,
    val defaultBranch: String? = null,
) {
    override fun toString(): String = "RelayHookRequest($host, $scope)"
}

/** What a webhook has to carry. A repeat for the same repository answers the same one. `toString` hides the secret. */
@Serializable
data class RelayHook(val hookId: String, val url: String, val secret: String, val isNew: Boolean = false) {
    override fun toString(): String = "RelayHook(isNew=$isNew)"
}

@Serializable
data class RelayHookSummary(
    val hookId: String,
    val host: String,
    val repositoryId: String,
    val url: String,
    val accountId: String? = null,
)

@Serializable
data class RelayAzureProjectHookSummary(val hookId: String, val url: String, val externalProjectId: String)

@Serializable
data class RelayAppStoreHookSummary(val hookId: String, val url: String)

@Serializable
data class RelayRevenueHook(val hookId: String, val url: String) {
    override fun toString(): String = "RelayRevenueHook"
}

@Serializable
data class RelayPlayHookApp(val packageName: String, val appId: String? = null)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RelayPlayHookRequest(
    val accountId: String,
    val apps: List<RelayPlayHookApp>,
    val categories: Map<String, Boolean>? = null,
    @EncodeDefault val store: String = "googlePlay",
)

@Serializable
data class RelayPlayHookChanges(val apps: List<RelayPlayHookApp>? = null, val categories: Map<String, Boolean>? = null)

/** [url] carries a secret: it goes to Pub/Sub once and is then dropped. */
@Serializable
data class RelayPlayHook(
    val hookId: String,
    val url: String? = null,
    val apps: List<RelayPlayHookApp> = emptyList(),
    val categories: Map<String, Boolean> = emptyMap(),
    val testReceived: Boolean = false,
    /** Unix seconds, by the clock of the push service. */
    val lastTestAt: Double? = null,
    val isNew: Boolean = false,
) {
    override fun toString(): String = "RelayPlayHook(testReceived=$testReceived, isNew=$isNew)"
}

/** Every job of a GitHub run as this device read it, so the live notification knows the ones whose events it missed. */
@Serializable
data class RelayRunJobs(val runKey: String, val attempt: Int, val jobs: List<Job>) {
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    data class Job(
        val id: String,
        val name: String,
        val state: String,
        /** Unix seconds; sent as `null` before the job started. */
        @EncodeDefault val startedAt: Long? = null,
    )

    companion object {
        const val MAX_JOBS = 100
        const val MAX_NAME = 256
        const val MAX_ID = 64
        const val MAX_ATTEMPT = 10_000
    }
}
