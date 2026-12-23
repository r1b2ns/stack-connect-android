package one.zerosixteen.stackconnect.core.model

import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** A part of an account an export can restrict. */
enum class AccountRuleResource {
    APPS,
    VERSION,
    USERS,
    REVIEW,
    TEST_FLIGHT,
    ANALYTICS,
    PROVISIONING,
    ;

    companion object {
        /** In the order the export form shows them. */
        fun of(provider: ProviderType): List<AccountRuleResource> = when (provider) {
            ProviderType.APPLE -> listOf(APPS, VERSION, REVIEW, TEST_FLIGHT, ANALYTICS, USERS, PROVISIONING)
            ProviderType.GOOGLE_PLAY -> listOf(APPS, VERSION, REVIEW, USERS)
            else -> emptyList()
        }
    }
}

val allAccountPermissions: List<AccountPermission> = AccountPermission.entries - AccountPermission.UNKNOWN

/** What an account the user created can do. */
val AccountRules.Companion.full: AccountRules
    get() = AccountRuleResource.entries.fold(AccountRules()) { rules, resource -> rules.with(resource, allAccountPermissions) }

operator fun AccountRules.get(resource: AccountRuleResource): List<AccountPermission> = when (resource) {
    AccountRuleResource.APPS -> apps
    AccountRuleResource.VERSION -> version
    AccountRuleResource.USERS -> users
    AccountRuleResource.REVIEW -> review
    AccountRuleResource.TEST_FLIGHT -> testFlight
    AccountRuleResource.ANALYTICS -> analytics
    AccountRuleResource.PROVISIONING -> provisioning
}

fun AccountRules.with(resource: AccountRuleResource, permissions: List<AccountPermission>): AccountRules = when (resource) {
    AccountRuleResource.APPS -> copy(apps = permissions)
    AccountRuleResource.VERSION -> copy(version = permissions)
    AccountRuleResource.USERS -> copy(users = permissions)
    AccountRuleResource.REVIEW -> copy(review = permissions)
    AccountRuleResource.TEST_FLIGHT -> copy(testFlight = permissions)
    AccountRuleResource.ANALYTICS -> copy(analytics = permissions)
    AccountRuleResource.PROVISIONING -> copy(provisioning = permissions)
}

// A stronger permission includes the weaker ones.
fun AccountModel.canView(resource: AccountRuleResource): Boolean = rules[resource].any { it != AccountPermission.UNKNOWN }

fun AccountModel.canEdit(resource: AccountRuleResource): Boolean =
    rules[resource].any { it == AccountPermission.EDIT || it == AccountPermission.DELETE || it == AccountPermission.ADD }

fun AccountModel.canDelete(resource: AccountRuleResource): Boolean = AccountPermission.DELETE in rules[resource]

fun AccountModel.canAdd(resource: AccountRuleResource): Boolean = AccountPermission.ADD in rules[resource]

/** An export can be limited to some apps; without a list every app is allowed. */
fun AccountModel.allowsApp(bundleId: String): Boolean = appsBundles.isNullOrEmpty() || bundleId in appsBundles

fun AccountModel.isExpired(now: Instant): Boolean = expirationDate != null && now >= expirationDate

fun AccountModel.isExpiringSoon(now: Instant): Boolean =
    expirationDate != null && expirationDate > now && expirationDate <= now + 24.hours

val AccountModel.isAppleIdSession: Boolean
    get() = providerType == ProviderType.APPLE && authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN

/** Connected by a person who signs in, not by a key that belongs to a team. */
val AccountModel.isSignIn: Boolean
    get() = authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN || authMethod == AccountAuthMethod.GOOGLE_SIGN_IN

/** Accounts created before a resource existed get it in full; imported ones keep what their file allows. */
fun AccountModel.withMissingRules(): AccountModel = if (origin != AccountOrigin.CREATED) {
    this
} else {
    copy(
        rules = AccountRuleResource.entries.fold(rules) { rules, resource ->
            if (rules[resource].isEmpty()) rules.with(resource, allAccountPermissions) else rules
        },
    )
}

val AppleCredentials.isIndividualKey: Boolean get() = webSession == null && issuerId.isBlank()

/** The id the Rust core knows the account by: also how the network audit finds the account's name. */
val AppleCredentials.coreAccountId: String
    get() = webSession?.appleId ?: if (isIndividualKey) privateKeyId else issuerId
