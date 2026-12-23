package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** The concrete service of an account. Raw values are persisted and must never change. */
@Serializable(with = ProviderType.Serializer::class)
enum class ProviderType(override val raw: String) : RawValued {
    APPLE("apple"),
    FIREBASE("firebase"),
    GOOGLE_PLAY("googlePlay"),
    GITHUB("github"),
    GITLAB("gitlab"),
    AZURE_DEV_OPS("azureDevOps"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<ProviderType>("ProviderType", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): ProviderType = Serializer.fromRaw(raw)
    }
}

@Serializable
data class AccountModel(
    val id: String,
    val name: String,
    val providerType: ProviderType,
    val createdAt: Instant,
    val rules: AccountRules = AccountRules(),
    val origin: AccountOrigin = AccountOrigin.CREATED,
    /**
     * Optional App Store Connect role/label for this account. Lets the same team (same issuerID) be registered
     * multiple times with different API key roles.
     */
    val role: AccountRole = AccountRole.UNSPECIFIED,
    /** Optional expiration set on the export. When reached, the account must be removed. */
    val expirationDate: Instant? = null,
    /**
     * True when ASC calls for this account started failing with a 403 "pending agreements" error (Paid Apps /
     * Program License Agreement).
     */
    val hasPendingAgreements: Boolean = false,
    /**
     * Timestamp of the first time pending agreements were detected. Kept stable across re-detections so the
     * banner can show a consistent "since" date.
     */
    val pendingAgreementsDetectedAt: Instant? = null,
    /** Per-app export scope. null or empty ⇒ no restriction (all apps visible — legacy/created accounts). */
    val appsBundles: List<String>? = null,
    /**
     * Google Play only: the numeric Play Console developer account ID the Users tab needs
     * (`developers/{id}/users`).
     */
    val googlePlayDeveloperId: String? = null,
    /**
     * `GOOGLE_SIGN_IN` for accounts added with "Sign in with Google"; every account stored before that existed
     * decodes as `KEY_FILE`.
     */
    val authMethod: AccountAuthMethod = AccountAuthMethod.KEY_FILE,
)

/**
 * How the account authenticates. Not secret (the credentials themselves stay in secure storage): it lets the
 * lists and the export know an account signed in with Google without reading secure storage.
 */
@Serializable(with = AccountAuthMethod.Serializer::class)
enum class AccountAuthMethod(override val raw: String) : RawValued {
    KEY_FILE("keyFile"),
    GOOGLE_SIGN_IN("googleSignIn"),
    APPLE_ID_SIGN_IN("appleIdSignIn"),
    ACCESS_TOKEN("accessToken"),
    ;

    internal object Serializer : RawEnumSerializer<AccountAuthMethod>("AccountAuthMethod", entries, KEY_FILE)

    companion object {
        fun fromRaw(raw: String?): AccountAuthMethod = Serializer.fromRaw(raw)
    }
}

@Serializable(with = AccountOrigin.Serializer::class)
enum class AccountOrigin(override val raw: String) : RawValued {
    CREATED("created"),
    IMPORTED("imported"),
    ;

    internal object Serializer : RawEnumSerializer<AccountOrigin>("AccountOrigin", entries, CREATED)

    companion object {
        fun fromRaw(raw: String?): AccountOrigin = Serializer.fromRaw(raw)
    }
}

@Serializable(with = AccountPermission.Serializer::class)
enum class AccountPermission(override val raw: String) : RawValued {
    VIEW("view"),
    EDIT("edit"),
    DELETE("delete"),
    ADD("add"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<AccountPermission>("AccountPermission", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): AccountPermission = Serializer.fromRaw(raw)
    }
}

/**
 * App Store Connect role associated with the API key backing this account. `UNSPECIFIED` is the default/none
 * case for accounts created before roles existed or when the user chooses not to set one.
 */
@Serializable(with = AccountRole.Serializer::class)
enum class AccountRole(override val raw: String) : RawValued {
    UNSPECIFIED("unspecified"),
    ADMIN("admin"),
    APP_MANAGER("appManager"),
    DEVELOPER("developer"),
    MARKETING("marketing"),
    SALES("sales"),
    FINANCE("finance"),
    CUSTOMER_SUPPORT("customerSupport"),
    ;

    internal object Serializer : RawEnumSerializer<AccountRole>("AccountRole", entries, UNSPECIFIED)

    companion object {
        fun fromRaw(raw: String?): AccountRole = Serializer.fromRaw(raw)
    }
}

@Serializable
data class AccountRules(
    val apps: List<AccountPermission> = emptyList(),
    val version: List<AccountPermission> = emptyList(),
    val users: List<AccountPermission> = emptyList(),
    val review: List<AccountPermission> = emptyList(),
    val testFlight: List<AccountPermission> = emptyList(),
    val analytics: List<AccountPermission> = emptyList(),
    val provisioning: List<AccountPermission> = emptyList(),
) {
    companion object
}

@Serializable
data class SyncMetadata(
    val accountId: String,
    val lastSyncedAt: Instant,
    val lastError: String? = null,
    val appsSynced: Int,
)

/**
 * A reusable, user-authored reply message for customer reviews, in any store the account belongs to (App Store
 * Connect, Google Play). Templates are entirely local: they are persisted through the database and never sent to
 * or read from a store's API.
 */
@Serializable
data class ReplyTemplateModel(
    val id: String,
    val accountId: String,
    val title: String,
    val body: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** The code host behind a provider, `null` for the stores and Firebase. */
val ProviderType.codeHost: CodeHostKind?
    get() = when (this) {
        ProviderType.GITHUB -> CodeHostKind.GITHUB
        ProviderType.GITLAB -> CodeHostKind.GITLAB
        ProviderType.AZURE_DEV_OPS -> CodeHostKind.AZURE_DEV_OPS
        else -> null
    }
