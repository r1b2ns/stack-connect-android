package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.UserInvite
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import one.zerosixteen.stackconnect.core.sync.appstore.require

/** The people of an App Store Connect team and the invitations that wait. Never stored: they are personal data. */
class AppStoreUserRepository(private val connections: AccountConnections) {
    private val locks = WriteLocks()
    private val answers = LastAnswers<List<UserModel>>()

    fun observe(accountId: String): Flow<List<UserModel>?> = answers.observe(accountId)

    suspend fun refresh(accountId: String): Outcome<Unit> = outcomeOf {
        answers.save(accountId, connection(accountId).users().getOrThrow())
    }

    /** An invitation that a lost answer had already sent is found again instead of being sent twice. */
    suspend fun invite(account: AccountModel, invite: UserInvite): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.USERS)
        locks.withLock(account.id, invite.email.lowercase()) {
            val connection = connection(account.id)
            connection.inviteUser(invite).errorOrNull()?.let { error ->
                val isSent = error.isAmbiguous &&
                    connection
                        .users()
                        .getOrNull()
                        .orEmpty()
                        .any { it.email.equals(invite.email, ignoreCase = true) }
                if (!isSent) throw error
            }
        }
    }

    suspend fun update(
        account: AccountModel,
        user: UserModel,
        roles: List<String>,
        allAppsVisible: Boolean,
        provisioningAllowed: Boolean,
    ): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.USERS)
        locks.withLock(account.id, user.id) {
            connection(account.id).updateUser(user.id, roles, allAppsVisible, provisioningAllowed).getOrThrow()
        }
        answers.change(account.id) { users ->
            users.map {
                if (it.id != user.id) {
                    it
                } else {
                    it.copy(roles = roles, allAppsVisible = allAppsVisible, provisioningAllowed = provisioningAllowed)
                }
            }
        }
    }

    /** Removes the person, or cancels the invitation. Somebody who is already gone counts as removed. */
    suspend fun remove(account: AccountModel, user: UserModel): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.USERS)
        locks.withLock(account.id, user.id) {
            connection(account.id)
                .deleteUser(user.id, user.isPending)
                .errorOrNull()
                ?.takeIf { it !is AppError.NotFound }
                ?.let { throw it }
        }
        answers.change(account.id) { users -> users.filter { it.id != user.id } }
    }

    /** Every app of the team, also those this copy of the account may not open. */
    suspend fun apps(accountId: String): Outcome<List<AppModel>> = outcomeOf {
        connection(accountId).apps(accountId).getOrThrow()
    }

    suspend fun visibleApps(accountId: String, userId: String): Outcome<Set<String>> = outcomeOf {
        connection(accountId).userVisibleApps(userId).getOrThrow().toSet()
    }

    /** Replaces all of them. */
    suspend fun updateVisibleApps(account: AccountModel, userId: String, appIds: Set<String>): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.USERS)
        locks.withLock(account.id, userId) {
            connection(account.id).updateUserVisibleApps(userId, appIds.toList()).getOrThrow()
        }
    }

    private suspend fun connection(accountId: String): AppStoreConnection = connections.appStore(accountId).getOrThrow()
}
