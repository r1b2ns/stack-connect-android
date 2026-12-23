package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.now.NowCardContent.SignInRequired.Login
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import kotlin.time.Instant

/** The accounts of a person who has to sign in again. A key, a token and a shared file have another way back. */
internal object SignInCards {
    fun of(data: NowData): List<NowCard> = data.accounts.values.mapNotNull { account ->
        val login = account.login ?: return@mapNotNull null
        val issue = data.issues[account.id]
        if (!issue.needsSignIn) return@mapNotNull null
        val isMissing = issue == AccountIssue.MISSING_CREDENTIALS
        NowCard(
            id = "today.signIn.${account.id}.${if (isMissing) "missing" else "expired"}",
            section = NowSection.ATTENTION,
            priority = 95,
            // Nobody knows since when, so it is never new.
            date = Instant.DISTANT_PAST,
            source = NowSource(account.providerType, account.id),
            content = NowCardContent.SignInRequired(account.name, login, isMissing),
            destination = NowDestination.Reconnect(account.id),
            dedupeKey = "signIn.${account.id}",
        )
    }
}

internal val AccountIssue?.needsSignIn: Boolean
    get() = this == AccountIssue.SIGN_IN_EXPIRED || this == AccountIssue.MISSING_CREDENTIALS

internal val AccountModel.login: Login?
    get() = when {
        origin == AccountOrigin.IMPORTED -> null
        authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN -> Login.APPLE_ID
        authMethod == AccountAuthMethod.GOOGLE_SIGN_IN -> Login.GOOGLE
        else -> null
    }

/** An Apple ID or a Google login that has to sign in again. Keys and tokens are repaired from the list of accounts. */
fun AccountModel.needsSignIn(issue: AccountIssue?): Boolean = login != null && issue.needsSignIn
