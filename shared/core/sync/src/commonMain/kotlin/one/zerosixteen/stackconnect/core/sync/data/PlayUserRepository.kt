package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUsersCache
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import kotlin.time.Clock

/** The people of a Play Console developer account. Changes are made through `PlayConnection`, then told here. */
class PlayUserRepository(private val caches: CacheStore, private val connections: AccountConnections, private val clock: Clock) {
    /** `null` until they are read once. */
    fun observe(accountId: String): Flow<GooglePlayUsersCache?> = caches.observe(CacheTypes.playUsers, CacheIds.playUsers(accountId))

    /** The stored people, or `null` when they were never read. */
    suspend fun find(accountId: String): List<GooglePlayUserModel>? =
        caches.find(CacheTypes.playUsers, CacheIds.playUsers(accountId))?.users

    suspend fun refresh(account: AccountModel): Outcome<Unit> = storageOutcome {
        val developerId = account.googlePlayDeveloperId ?: throw AppError.Validation("developerId")
        save(
            account.id,
            connections
                .play(account.id)
                .getOrThrow()
                .users(developerId)
                .getOrThrow(),
        )
    }

    suspend fun upsert(accountId: String, user: GooglePlayUserModel) = change(accountId) { users ->
        users.filterNot { it.matches(user.email) } + user
    }

    suspend fun remove(accountId: String, email: String) = change(accountId) { users -> users.filterNot { it.matches(email) } }

    /** The account now stands for another developer account. */
    suspend fun clear(accountId: String) = caches.delete(CacheTypes.playUsers, CacheIds.playUsers(accountId))

    private suspend fun change(accountId: String, change: (List<GooglePlayUserModel>) -> List<GooglePlayUserModel>) {
        val stored = caches.find(CacheTypes.playUsers, CacheIds.playUsers(accountId)) ?: return
        save(accountId, change(stored.users))
    }

    private suspend fun save(accountId: String, users: List<GooglePlayUserModel>) = saveUnlessGone {
        caches.save(CacheTypes.playUsers, CacheIds.playUsers(accountId), GooglePlayUsersCache(accountId, users, clock.now()), accountId)
    }
}
