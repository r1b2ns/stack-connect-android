package one.zerosixteen.stackconnect.feature.firebase.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.providers.errors.withoutSecrets
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn
import one.zerosixteen.stackconnect.core.providers.google.GoogleSensitiveAccess
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.analytics_needs_a_firebase_account
import one.zerosixteen.stackconnect.core.resources.firebase_access_remote_config_message
import one.zerosixteen.stackconnect.core.resources.google_didnt_grant_the_permission_its
import one.zerosixteen.stackconnect.core.resources.remote_config_api_disabled_message
import one.zerosixteen.stackconnect.core.resources.remote_config_needs_a_firebase_account
import one.zerosixteen.stackconnect.core.resources.remote_config_rate_limited_message
import one.zerosixteen.stackconnect.core.resources.the_fcm_data_api_is_not_enabled_for_this
import one.zerosixteen.stackconnect.core.resources.the_google_analytics_data_api_is_not
import one.zerosixteen.stackconnect.core.resources.the_google_sign_in_for_expired_or_was_803f
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_access_to
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_access_to_cloud
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_access_to_the
import one.zerosixteen.stackconnect.core.resources.this_feature_is_temporarily_unavailable
import one.zerosixteen.stackconnect.core.resources.your_google_sign_in_expired_or_was_16fd
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** @param login `null` for a service account */
data class SignInVersion(val key: Int, val login: Int?, val isExpired: Boolean)

/** How a Firebase account signs in, what is wrong with it, and what a refusal of Google means for it. */
class FirebaseAccess(
    private val accounts: AccountRepository,
    private val secrets: SecretStore,
    private val preferences: PreferenceStore,
    private val flags: FeatureFlags,
    private val signIn: GoogleAccountSignIn,
    private val clock: Clock,
) {
    /** The banner over the screens of the account. */
    fun observeIssues(accountId: String): Flow<List<AccountIssue>> = combine(
        accounts.observe(accountId),
        secrets.versions(SecretKeys.credentials(accountId)),
        preferences.observe(PreferenceKeys.expiredGoogleLoginIds),
    ) { account, _, expired -> account?.let { AccountIssue.of(it, session(it, expired), clock.now()) }.orEmpty() }.distinctUntilChanged()

    private suspend fun session(account: AccountModel, expired: Set<String>): AccountIssue.Session =
        when (val stored = accounts.credentials<FirebaseCredentials>(account.id)) {
            is SecretRead.Found -> {
                val login = stored.value.googleLoginId
                when {
                    login == null -> AccountIssue.Session.VALID
                    login in expired -> AccountIssue.Session.EXPIRED
                    secrets.read(SecretKeys.googleLogin(login)) is SecretRead.Missing -> AccountIssue.Session.MISSING
                    else -> AccountIssue.Session.VALID
                }
            }

            is SecretRead.Missing -> {
                AccountIssue.Session.MISSING
            }

            // The device may be locked: that says nothing about the account.
            is SecretRead.Unreadable -> {
                if (stored.reason == SecretRead.Reason.LOCKED) AccountIssue.Session.VALID else AccountIssue.Session.MISSING
            }
        }

    /** How the account signs in now. It says something new when it signed in again or got another key. */
    fun observeSignIn(accountId: String): Flow<SignInVersion> = combine(
        secrets.versions(SecretKeys.credentials(accountId)),
        secrets.versions(SecretKeys.googleLogin("")),
        preferences.observe(PreferenceKeys.expiredGoogleLoginIds),
    ) { keys, logins, expired ->
        val login = (accounts.credentials<FirebaseCredentials>(accountId) as? SecretRead.Found)?.value?.googleLoginId
        SignInVersion(keys.values.sum(), login?.let { logins[SecretKeys.googleLogin(it)] }, isExpired = login != null && login in expired)
    }.distinctUntilChanged()

    /** @param loginId `null` for a service account. */
    private class Caller(val email: String?, val loginId: String?)

    private suspend fun caller(accountId: String): Caller {
        val credentials = (accounts.credentials<FirebaseCredentials>(accountId) as? SecretRead.Found)?.value
        val login = credentials?.googleLoginId ?: return Caller(
            credentials?.serviceAccountJson?.let(ServiceAccountFile::parse)?.clientEmail,
            loginId = null,
        )
        val grant = secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(login)) as? SecretRead.Found
        return Caller(grant?.value?.email, login)
    }

    /** @param projectId the project that was asked, where the access is given. */
    suspend fun explain(accountId: String, error: AppError, area: FirebaseArea, projectId: String? = null): FirebaseFailure {
        val caller = caller(accountId)
        return when {
            error is AppError.Refused -> {
                refusal(error, caller, area)
            }

            error is AppError.Forbidden && projectId != null -> {
                missingRole(error, caller, area, projectId)
            }

            error is AppError.RateLimited && area == FirebaseArea.REMOTE_CONFIG -> {
                other(error, UiText.of(Res.string.remote_config_rate_limited_message))
            }

            else -> {
                other(error)
            }
        }
    }

    private fun refusal(error: AppError.Refused, caller: Caller, area: FirebaseArea): FirebaseFailure = when (error.reason) {
        Reason.GOOGLE_SESSION_EXPIRED -> FirebaseFailure.SignIn(
            caller.email?.let { UiText.of(Res.string.the_google_sign_in_for_expired_or_was_803f, it) }
                ?: UiText.of(Res.string.your_google_sign_in_expired_or_was_16fd),
        )

        Reason.SCOPE_MISSING -> when {
            caller.loginId == null -> other(error)
            area != FirebaseArea.REMOTE_CONFIG && area != FirebaseArea.ANALYTICS -> FirebaseFailure.SignIn(error.text.title)
            flags.isEnabled(FeatureFlag.GOOGLE_SENSITIVE_SCOPES) -> FirebaseFailure.Grant(area, caller.email)
            else -> FirebaseFailure.KeyRequired(keyRequired(area), caller.email)
        }

        // The API of a Google login belongs to the project of the app: the user cannot turn it on.
        Reason.API_DISABLED -> if (caller.loginId != null) {
            other(error, UiText.of(Res.string.this_feature_is_temporarily_unavailable))
        } else {
            FirebaseFailure.Refused(
                disabledText(area) ?: error.text.title,
                error.errorCategory,
                link = error.link?.takeIf { it.startsWith("https://") }?.let(ConsoleLink::enableApi),
            )
        }

        Reason.MISSING_CREDENTIALS -> FirebaseFailure.Other(error.text.title, error.errorCategory, isDisconnected = true)

        else -> other(error)
    }

    private fun keyRequired(area: FirebaseArea): UiText = UiText.of(
        if (area == FirebaseArea.REMOTE_CONFIG) {
            Res.string.remote_config_needs_a_firebase_account
        } else {
            Res.string.analytics_needs_a_firebase_account
        },
    )

    private fun disabledText(area: FirebaseArea): UiText? = when (area) {
        FirebaseArea.PROJECTS -> null
        FirebaseArea.REMOTE_CONFIG -> UiText.of(Res.string.remote_config_api_disabled_message)
        FirebaseArea.MESSAGING -> UiText.of(Res.string.the_fcm_data_api_is_not_enabled_for_this)
        FirebaseArea.ANALYTICS -> UiText.of(Res.string.the_google_analytics_data_api_is_not)
    }

    private fun missingRole(error: AppError.Forbidden, caller: Caller, area: FirebaseArea, projectId: String): FirebaseFailure {
        val (message, kind) = when (area) {
            FirebaseArea.PROJECTS -> return other(error)
            FirebaseArea.REMOTE_CONFIG -> Res.string.firebase_access_remote_config_message to AccessRequest.Kind.REMOTE_CONFIG
            FirebaseArea.MESSAGING -> Res.string.this_account_doesnt_have_access_to_cloud to AccessRequest.Kind.MESSAGING
            FirebaseArea.ANALYTICS -> Res.string.this_account_doesnt_have_access_to to AccessRequest.Kind.ANALYTICS
        }
        return FirebaseFailure.Refused(
            UiText.of(message),
            error.errorCategory,
            link = ConsoleLink.iam(projectId),
            email = caller.email,
            request = AccessRequest(kind, projectId, caller.email),
        )
    }

    /** The project lets the account in, the Google Analytics property linked to it does not. */
    suspend fun missingProperty(accountId: String, error: AppError.Forbidden, projectId: String): FirebaseFailure {
        val email = caller(accountId).email
        return FirebaseFailure.Refused(
            UiText.of(Res.string.this_account_doesnt_have_access_to_the),
            error.errorCategory,
            link = ConsoleLink.googleAnalytics,
            email = email,
            request = AccessRequest(AccessRequest.Kind.ANALYTICS_PROPERTY, projectId, email),
        )
    }

    private fun other(error: AppError, message: UiText? = null): FirebaseFailure.Other {
        val words = error.text
        return FirebaseFailure.Other(message ?: words.title, error.errorCategory, words.detail?.let(::withoutSecrets))
    }

    /** What Google would answer in [area] when the login never allowed it: known without asking. */
    suspend fun missingAccess(accountId: String, area: FirebaseArea): AppError? {
        val access = area.sensitiveAccess ?: return null
        val login = (accounts.credentials<FirebaseCredentials>(accountId) as? SecretRead.Found)?.value?.googleLoginId ?: return null
        return if (signIn.hasAccess(login, access)) null else AppError.Refused(Reason.SCOPE_MISSING, requiredScope = access.scope)
    }

    /** Asks Google for what is missing in [area]. */
    suspend fun grant(accountId: String, area: FirebaseArea): GrantResult {
        val caller = caller(accountId)
        val access = area.sensitiveAccess ?: return GrantResult.Refused(null)
        return when (val result = signIn.requestAccess(caller.loginId ?: return GrantResult.Refused(null), access)) {
            is GoogleSignInResult.SignedIn -> {
                if (result.login.missingFeatures.isEmpty()) {
                    GrantResult.Granted
                } else {
                    GrantResult.Refused(UiText.of(Res.string.google_didnt_grant_the_permission_its), AnalyticsErrorCategory.SCOPE_DENIED)
                }
            }

            GoogleSignInResult.Cancelled -> {
                GrantResult.Refused(null)
            }

            is GoogleSignInResult.Failed -> {
                val refusal = (result.error as? AppError.Refused)?.let { refusal(it, caller, area) }
                if (refusal is FirebaseFailure.SignIn) {
                    GrantResult.SignInNeeded(refusal)
                } else {
                    GrantResult.Refused(result.message, result.error.errorCategory)
                }
            }
        }
    }

    private val FirebaseArea.sensitiveAccess: GoogleSensitiveAccess?
        get() = when (this) {
            FirebaseArea.REMOTE_CONFIG -> GoogleSensitiveAccess.REMOTE_CONFIG
            FirebaseArea.ANALYTICS -> GoogleSensitiveAccess.ANALYTICS
            FirebaseArea.PROJECTS, FirebaseArea.MESSAGING -> null
        }
}

sealed interface GrantResult {
    data object Granted : GrantResult

    /** @param message `null` when the user closed the page: there is nothing to say. */
    data class Refused(val message: UiText?, val category: AnalyticsErrorCategory? = null) : GrantResult

    /** The login ended meanwhile: only signing in again helps. */
    data class SignInNeeded(val failure: FirebaseFailure.SignIn) : GrantResult
}
