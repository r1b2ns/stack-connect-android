package one.zerosixteen.stackconnect.core.providers

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.model.isExpiringSoon
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accounts_added_with_email_and_password
import one.zerosixteen.stackconnect.core.resources.analytics_needs_an_app_store_connect_api
import one.zerosixteen.stackconnect.core.resources.renaming_or_deleting_an_identifier_needs
import kotlin.time.Instant

/** What a service has, whatever the permissions of the account. */
enum class ServiceCapability {
    APPS,
    RELEASES,
    BUILDS,
    TESTERS,
    LISTINGS,
    REVIEWS,
    TEAM,
    SIGNING,
    ANALYTICS,
    PROJECTS,
    FLAGS,
    AUDIENCES,
    METRICS,
    MESSAGING,
    REPOSITORIES,
    PIPELINES,
    PULL_REQUESTS,
    TAGS,
    COMMITS,
}

/** The groups of the account list. */
enum class ServiceCategory { STORES, GROWTH, CODE }

val ProviderType.category: ServiceCategory?
    get() = when (this) {
        ProviderType.APPLE, ProviderType.GOOGLE_PLAY -> ServiceCategory.STORES
        ProviderType.FIREBASE -> ServiceCategory.GROWTH
        ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> ServiceCategory.CODE
        ProviderType.UNKNOWN -> null
    }

val ProviderType.capabilities: Set<ServiceCapability>
    get() = when (this) {
        ProviderType.APPLE -> play + setOf(ServiceCapability.SIGNING, ServiceCapability.ANALYTICS)

        ProviderType.GOOGLE_PLAY -> play

        ProviderType.FIREBASE -> setOf(
            ServiceCapability.PROJECTS,
            ServiceCapability.FLAGS,
            ServiceCapability.AUDIENCES,
            ServiceCapability.METRICS,
            ServiceCapability.MESSAGING,
        )

        ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> setOf(
            ServiceCapability.REPOSITORIES,
            ServiceCapability.PIPELINES,
            ServiceCapability.PULL_REQUESTS,
            ServiceCapability.TAGS,
            ServiceCapability.COMMITS,
        )

        ProviderType.UNKNOWN -> emptySet()
    }

private val play = setOf(
    ServiceCapability.APPS,
    ServiceCapability.RELEASES,
    ServiceCapability.BUILDS,
    ServiceCapability.TESTERS,
    ServiceCapability.LISTINGS,
    ServiceCapability.REVIEWS,
    ServiceCapability.TEAM,
)

/** What does not work with every way of signing in. Screens ask for the feature, never for the way. */
enum class AccountFeature {
    ANALYTICS_REPORTS,

    /** Rename or delete a bundle identifier. */
    IDENTIFIER_CHANGES,
    EXPORT,
    ;

    /** Why the account cannot do it, to show below the disabled entry; `null` when it can. */
    fun denial(account: AccountModel): UiText? = when {
        !account.isAppleIdSession -> null
        this == ANALYTICS_REPORTS -> UiText.of(Res.string.analytics_needs_an_app_store_connect_api)
        this == IDENTIFIER_CHANGES -> UiText.of(Res.string.renaming_or_deleting_an_identifier_needs)
        else -> UiText.of(Res.string.accounts_added_with_email_and_password)
    }
}

/** Only keys can be shared, and only by who created the account. */
val AccountModel.canBeExported: Boolean
    get() = origin == AccountOrigin.CREATED && authMethod == AccountAuthMethod.KEY_FILE &&
        (providerType == ProviderType.APPLE || providerType == ProviderType.GOOGLE_PLAY)

/** What is wrong with an account, the most serious first. One account can have several. */
enum class AccountIssue(val isDisconnected: Boolean) {
    /** The end date of an imported account passed. */
    SHARE_EXPIRED(isDisconnected = true),

    /** An Apple ID or Google login that has to sign in again. */
    SIGN_IN_EXPIRED(isDisconnected = true),

    /** The same, while the saved password is tried. */
    RECONNECTING(isDisconnected = true),
    MISSING_CREDENTIALS(isDisconnected = true),
    PENDING_AGREEMENTS(isDisconnected = false),
    SHARE_EXPIRES_SOON(isDisconnected = false),
    ;

    companion object {
        /** All of them, the most serious first; empty for an account that works. */
        fun of(account: AccountModel, session: Session, now: Instant): List<AccountIssue> = entries.filter { issue ->
            when (issue) {
                SHARE_EXPIRED -> account.isExpired(now)
                SIGN_IN_EXPIRED -> session == Session.EXPIRED
                RECONNECTING -> session == Session.RECONNECTING
                MISSING_CREDENTIALS -> session == Session.MISSING
                PENDING_AGREEMENTS -> account.hasPendingAgreements
                SHARE_EXPIRES_SOON -> !account.isExpired(now) && account.isExpiringSoon(now)
            }
        }
    }

    /** The state of what the account signs in with. */
    enum class Session { VALID, EXPIRED, RECONNECTING, MISSING }
}

/** The account cannot be used until the user does something: retrying does not help. */
val AppError.needsReconnection: Boolean
    get() = this is AppError.Refused &&
        reason in setOf(Reason.APPLE_SESSION_EXPIRED, Reason.GOOGLE_SESSION_EXPIRED, Reason.MISSING_CREDENTIALS)
