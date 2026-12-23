package one.zerosixteen.stackconnect.feature.shell.link

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.withMissingRules

class DatabaseLinkLookup(private val database: StackDatabase, private val cache: CacheStore) : LinkLookup {
    override suspend fun accounts(): List<AccountModel> = database.accountDao().all().map { it.toModel().withMissingRules() }

    override suspend fun appStoreApps(accountId: String): List<AppModel> = database.appStoreDao().apps(accountId).map { app ->
        val annotation = database.recordAnnotationDao().find(RecordStorageKey.STORE_APP, "$accountId.${app.appId}")
        app.toModel().copy(isArchived = annotation?.isArchived == true)
    }

    override suspend fun hasGooglePlayApp(accountId: String, packageName: String): Boolean =
        database.playAppDao().apps(accountId).any { it.packageName == packageName }

    override suspend fun hasReview(accountId: String, appId: String, reviewId: String): Boolean =
        database
            .customerReviewDao()
            .observe(accountId, appId)
            .first()
            .any { it.reviewId == reviewId }

    override suspend fun repositorySnapshot(accountId: String, repositoryId: String): CodeHostRepositorySnapshot? =
        cache.find(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(accountId, repositoryId))

    override suspend fun knowsRepository(accountId: String, repositoryId: String): Boolean =
        database
            .codeRepositoryDao()
            .observe(accountId)
            .first()
            .any { it.toModel().id.equals(repositoryId, ignoreCase = true) } ||
            database.pushDao().observeSubscriptions().first().any {
                val subscription = it.toModel()
                subscription.accountId == accountId &&
                    subscription.repositoryId.equals(repositoryId, ignoreCase = true) &&
                    !subscription.externalId.isNullOrEmpty()
            }
}
