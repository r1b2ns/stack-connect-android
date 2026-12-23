package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AppleIdSignIn
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.NetworkAuditSink
import io.github.r1b2ns.stackcore.StackException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretProtection
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/** The password of an Apple ID, kept only if the user asked for it and readable only while the device is unlocked. */
class ApplePasswordStore(private val secrets: SecretStore) {
    suspend fun read(appleId: String): String? =
        (secrets.read(SecretKeys.applePassword(appleId)) as? SecretRead.Found)?.value?.ifEmpty { null }

    suspend fun has(appleId: String): Boolean = SecretKeys.applePassword(appleId) in secrets.keys(SecretKeys.applePassword(appleId))

    suspend fun save(appleId: String, password: String) {
        if (password.isNotEmpty()) secrets.write(SecretKeys.applePassword(appleId), password, SecretProtection.WHEN_UNLOCKED)
    }

    suspend fun delete(appleId: String) = secrets.delete(SecretKeys.applePassword(appleId))
}

/** Starts a sign-in with an Apple ID, from its earlier session when there is one: Apple then asks for fewer codes. */
fun interface AppleSignInFactory {
    fun create(savedSession: ByteArray?): AppleIdSignInInterface
}

class CoreAppleSignInFactory(private val audit: () -> NetworkAuditSink?) : AppleSignInFactory {
    override fun create(savedSession: ByteArray?): AppleIdSignInInterface =
        if (savedSession == null) AppleIdSignIn(audit()) else AppleIdSignIn.withSavedSession(savedSession, audit())
}

/** Signs an Apple ID in and keeps its session: what the sign-in screen and the automatic sign-in share. */
class AppleSessionRenewal(
    private val sessions: AppleSessionStore,
    val passwords: ApplePasswordStore,
    private val status: AppleSessionStatus,
    private val signIns: AppleSignInFactory,
) {
    suspend fun begin(reusingSessionOf: String?): AppleIdSignInInterface = signIns.create(reusingSessionOf?.let { sessions.read(it) })

    /** Saves the session of a finished sign-in. A password that is not to be kept is also removed if it was. */
    suspend fun store(signIn: AppleIdSignInInterface, appleId: String, password: String?, savesPassword: Boolean) {
        sessions.write(appleId, signIn.finish())
        when {
            !savesPassword -> passwords.delete(appleId)
            password != null -> passwords.save(appleId, password)
        }
        status.markValid(appleId)
    }

    enum class Failure { WRONG_PASSWORD, TRANSIENT, OTHER }

    companion object {
        private const val TOO_MANY_REQUESTS = 429
        private val serverErrors = 500..599

        fun failureOf(error: Throwable): Failure = when (error) {
            is StackException.InvalidCredentials -> Failure.WRONG_PASSWORD
            is StackException.Network, is AppError.Offline, is AppError.Network -> Failure.TRANSIENT
            is StackException.Http -> if (error.status.toInt().isTransient) Failure.TRANSIENT else Failure.OTHER
            else -> Failure.OTHER
        }

        private val Int.isTransient: Boolean get() = this == TOO_MANY_REQUESTS || this in serverErrors
    }
}

/** Which accounts share the session of an Apple ID. One person can be in many teams. */
class AppleSessionReferences(
    private val secrets: SecretStore,
    private val sessions: AppleSessionStore,
    private val passwords: ApplePasswordStore,
    private val status: AppleSessionStatus,
) {
    suspend fun appleId(accountId: String): String? =
        (secrets.readObject<AppleCredentials>(SecretKeys.credentials(accountId)) as? SecretRead.Found)?.value?.webSession?.appleId

    /** Which of [accountIds] use this Apple ID. */
    suspend fun accountsUsing(appleId: String, accountIds: List<String>): List<String> {
        val id = normalizeAppleId(appleId)
        return accountIds.filter { appleId(it) == id }
    }

    /** The one Apple ID an account without its reference can belong to, if there is just one. */
    suspend fun suggested(accountId: String, accountIds: List<String>): String? {
        val candidates = accountIds.filter { it != accountId }.mapNotNullTo(mutableSetOf()) { appleId(it) } + status.currentlyExpired()
        return candidates.filter(String::isNotEmpty).singleOrNull()
    }

    /** Forgets the session and the password once the last account that used them is gone. */
    suspend fun releaseIfUnused(appleId: String, remainingAccountIds: List<String>) {
        if (accountsUsing(appleId, remainingAccountIds).isNotEmpty()) return
        sessions.delete(appleId)
        passwords.delete(appleId)
        status.markValid(appleId)
    }
}

private val rankedRoles = listOf(
    "ACCOUNT_HOLDER" to AccountRole.ADMIN,
    "ADMIN" to AccountRole.ADMIN,
    "APP_MANAGER" to AccountRole.APP_MANAGER,
    "DEVELOPER" to AccountRole.DEVELOPER,
    "MARKETING" to AccountRole.MARKETING,
    "FINANCE" to AccountRole.FINANCE,
    "SALES" to AccountRole.SALES,
    "CUSTOMER_SUPPORT" to AccountRole.CUSTOMER_SUPPORT,
)

/** The strongest of the roles App Store Connect gives a person. */
fun AccountRole.Companion.strongestOf(roles: List<String>): AccountRole {
    val upper = roles.map(String::uppercase)
    return rankedRoles.firstOrNull { (role, _) -> role in upper }?.second ?: AccountRole.UNSPECIFIED
}

/** The role of the signed-in person in this team. Unspecified when they may not read the team. */
suspend fun AppStoreTeam.roleOf(appleId: String): AccountRole {
    val id = normalizeAppleId(appleId)
    val me = users().getOrNull().orEmpty().firstOrNull { it.email?.let(::normalizeAppleId) == id }
    return AccountRole.strongestOf(me?.roles.orEmpty())
}
