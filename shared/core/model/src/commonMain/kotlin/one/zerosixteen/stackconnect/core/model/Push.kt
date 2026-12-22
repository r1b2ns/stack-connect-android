package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Which runs of a repository start a Live Activity. */
@Serializable(with = CIPushScope.Serializer::class)
enum class CIPushScope(override val raw: String) : RawValued {
    MINE("mine"),
    ALL("all"),
    ;

    internal object Serializer : RawEnumSerializer<CIPushScope>("CIPushScope", entries, MINE)

    companion object {
        fun fromRaw(raw: String?): CIPushScope = Serializer.fromRaw(raw)
    }
}

/** A repository whose CI runs follow on the lock screen: its webhook exists on the host and on the relay. */
@Serializable
data class CIPushSubscription(
    val accountId: String,
    val host: CodeHostKind,
    /** `CodeRepository.id` ("github:owner/name"). */
    val repositoryId: String,
    /** `CodeRepository.fullPath`. */
    val repositoryName: String,
    val scope: CIPushScope,
    /** The relay's hook id. */
    val hookId: String,
    /** The webhook's delivery URL (found again on the host by it). */
    val hookUrl: String,
    val enabledAt: Instant,
    val externalId: String? = null,
    /**
     * Azure DevOps: the project GUID, what the Approvals API of a Live Activity's Approve / Reject goes to. null
     * for the other hosts.
     */
    val externalProjectId: String? = null,
    /**
     * Azure DevOps: when it was turned on, the user couldn't delete service hook subscriptions in the project
     * ("Delete subscriptions").
     */
    val missingDeletePermission: Boolean? = null,
)

/**
 * The relay's Azure DevOps project hook of one project, as last created or found again (`POST /v1/azure-project-
 * hooks`). Its URL is how the project's pipeline subscriptions are found on Azure DevOps once the relay forgot
 * the hook (a re-registration): never …
 */
@Serializable
data class AzureProjectHookRecord(
    /** The project GUID, lowercased. */
    val projectId: String,
    val hookId: String,
    val url: String,
    /**
     * URLs of earlier project hooks of this project (before a re-registration) whose subscriptions may still be
     * on Azure DevOps.
     */
    val previousUrls: List<String> = emptyList(),
)

/**
 * Which failed deliveries were already resent, and when each hook was last checked. Its type name is the
 * SwiftData row's type key: never rename it once shipped.
 */
@Serializable
data class AppStoreDeliveryRecoveryRecord(
    val lastCheckedAt: Map<String, Instant> = emptyMap(),
    val resent: Map<String, List<String>> = emptyMap(),
)

/** Which alert a relay hook sends. */
@Serializable(with = PushHookKind.Serializer::class)
enum class PushHookKind(override val raw: String) : RawValued {
    APP_STORE("appstore"),
    APP_STORE_REVENUE("revenue"),
    GOOGLE_PLAY_REVENUE("playRevenue"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<PushHookKind>("PushHookKind", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): PushHookKind = Serializer.fromRaw(raw)
    }
}

/**
 * A hook of the push relay and what it stands for, so a notification can name the account and the apps. Holds
 * the three hook files of iOS (`PushAlerts/<kind>-hooks.json`).
 */
@Serializable
data class PushHook(
    val hookId: String,
    val kind: PushHookKind,
    val accountId: String,
    /** One app for the App Store kinds, every followed app for Google Play revenue. */
    val apps: List<PushHookApp> = emptyList(),
    /** Delivery address given to the provider; `null` for Google Play (Pub/Sub). */
    val url: String? = null,
    val enabledAt: Instant,
    /** Google Play revenue: the Cloud project and Pub/Sub subscription that deliver the events. */
    val projectId: String? = null,
    val subscriptionId: String? = null,
    val categories: Map<String, Boolean> = emptyMap(),
    val testReceived: Boolean = false,
    val lastTestAt: Instant? = null,
)

@Serializable
data class PushHookApp(
    /** App Store Connect app id or package name. */
    val appId: String,
    val name: String,
)
