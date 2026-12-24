package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.model.grantFor
import one.zerosixteen.stackconnect.core.model.isAdmin
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUserInvite
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Instant

/**
 * Changes the people of a Play Console developer account: Google first, then what is stored. What the account may do is
 * checked again right before each call, one change at a time.
 *
 * When the answer of a change gets lost the people are read again: the change is either found there or the result is
 * `RESULT_UNKNOWN`. Nothing is sent a second time.
 */
class PlayUserWriter(
    private val connections: AccountConnections,
    private val repository: PlayUserRepository,
    private val caller: PlayAccountCaller,
) {
    private val locks = WriteLocks()

    suspend fun invite(account: AccountModel, invite: PlayUserInvite): Outcome<GooglePlayUserModel> = change(account) {
        val isAllowed = access.canInvite &&
            (invite.accountPermissions.isEmpty() || access.canInviteWithAccountPermissions) &&
            invite.grants.all { access.allowsApp(it.packageName) }
        require(isAllowed)
        send(invite)
    }

    suspend fun update(
        account: AccountModel,
        user: GooglePlayUserModel,
        accountPermissions: List<String>,
        expiration: Instant?,
    ): Outcome<GooglePlayUserModel> = change(account) {
        val asked = user.copy(developerAccountPermissions = accountPermissions, expirationTime = expiration)
        require(access.refusalToEdit(user) == null)
        if (accountPermissions.toSet() != user.developerAccountPermissions.toSet()) {
            require(access.refusalToEditAccountPermissions(user) == null)
        }
        if (user.isAdmin && !asked.isAdmin) require(access.refusalToRemoveAdmin(user) == null)
        val answer = connection.updateUser(developerId, user.email, accountPermissions, expiration)
        val updated = answer.orFound { users ->
            users.firstOrNull { it.matches(user.email) }?.takeIf {
                it.developerAccountPermissions.toSet() == accountPermissions.toSet() && it.expirationTime == expiration
            }
        }
        updated.also { repository.upsert(account.id, it) }
    }

    /** Also cancels an invitation. A second tap on a row that is still leaving the screen finds nobody to remove. */
    suspend fun remove(account: AccountModel, user: GooglePlayUserModel): Outcome<Unit> = change(account) {
        require(access.refusalToRemove(user) == null)
        val stored = repository.find(account.id)
        if (stored == null || stored.any { it.matches(user.email) }) delete(user)
    }

    /** @param inviteError why the invitation could not be sent after the expired one was removed. */
    data class Resent(val inviteError: AppError? = null)

    /**
     * Google cannot send an invitation again: the expired one is removed and the same is made anew. When that was just done,
     * the valid invitation stays.
     */
    suspend fun resend(account: AccountModel, user: GooglePlayUserModel): Outcome<Resent> = change(account) {
        require(access.refusalToResend(user) == null)
        val stored = repository.find(account.id)?.firstOrNull { it.matches(user.email) }
        if (stored != null && stored.accessState != user.accessState) return@change Resent()
        delete(user)
        // Its end date passed, or it would not have expired: Google refuses one in the past.
        val invite = PlayUserInvite(user.email, user.developerAccountPermissions, user.grants)
        when (val answer = storageOutcome { send(invite) }) {
            is Outcome.Success -> Resent()
            is Outcome.Failure -> Resent(answer.error)
        }
    }

    suspend fun setGrant(account: AccountModel, user: GooglePlayUserModel, grant: GooglePlayGrantModel): Outcome<GooglePlayUserModel> =
        change(account) {
            require(access.refusalToGrant(user, grant.packageName) == null)
            val saved = connection.setGrant(developerId, user.email, grant).orFound { users ->
                users
                    .firstOrNull { it.matches(user.email) }
                    ?.grantFor(grant.packageName)
                    ?.takeIf { it.appLevelPermissions.toSet() == grant.appLevelPermissions.toSet() }
            }
            user.withGrants { grants -> grants.filterNot { it.packageName == grant.packageName } + saved }
        }

    suspend fun deleteGrant(account: AccountModel, user: GooglePlayUserModel, packageName: String): Outcome<GooglePlayUserModel> =
        change(account) {
            require(access.refusalToGrant(user, packageName) == null)
            connection.deleteGrant(developerId, user.email, packageName).orFound { users ->
                users.firstOrNull { it.matches(user.email) }?.takeIf { it.grantFor(packageName) == null }?.let { }
            }
            user.withGrants { grants -> grants.filterNot { it.packageName == packageName } }
        }

    private suspend fun <T> change(account: AccountModel, block: suspend Change.() -> T): Outcome<T> = storageOutcome {
        locks.withLock(account.id) {
            val developerId = account.googlePlayDeveloperId ?: throw AppError.Validation("developerId")
            Change(account, developerId, caller.usersAccess(account), connections.play(account.id).getOrThrow()).block()
        }
    }

    private inner class Change(
        private val account: AccountModel,
        val developerId: String,
        val access: PlayUsersAccess,
        val connection: PlayConnection,
    ) {
        /** The texts come from [PlayUsersAccess], which the screens ask before they offer a change. */
        fun require(isAllowed: Boolean) {
            if (!isAllowed) throw AppError.Refused(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT)
        }

        suspend fun send(invite: PlayUserInvite): GooglePlayUserModel = connection
            .inviteUser(developerId, invite)
            .orFound { users -> users.firstOrNull { it.matches(invite.email) } }
            .also { repository.upsert(account.id, it) }

        suspend fun delete(user: GooglePlayUserModel) {
            connection.deleteUser(developerId, user.email).orFound { users -> Unit.takeIf { users.none { it.matches(user.email) } } }
            repository.remove(account.id, user.email)
        }

        suspend fun GooglePlayUserModel.withGrants(change: (List<GooglePlayGrantModel>) -> List<GooglePlayGrantModel>) =
            copy(grants = change(grants)).also { repository.upsert(account.id, it) }

        /** The answer, or what [find] sees at Google when it got lost. */
        suspend fun <T> Outcome<T>.orFound(find: (List<GooglePlayUserModel>) -> T?): T = when (this) {
            is Outcome.Success -> {
                value
            }

            is Outcome.Failure -> {
                if (!error.mayHaveBeenMade) throw error
                connection.users(developerId).getOrNull()?.let(find)
                    ?: throw AppError.Refused(AppError.Refused.Reason.RESULT_UNKNOWN)
            }
        }
    }
}
