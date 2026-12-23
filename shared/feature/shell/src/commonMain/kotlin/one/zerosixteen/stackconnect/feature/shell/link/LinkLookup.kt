package one.zerosixteen.stackconnect.feature.shell.link

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot

/** What a link needs to know about the data on the device. Accounts come with their missing rules filled in. */
interface LinkLookup {
    suspend fun accounts(): List<AccountModel>

    suspend fun appStoreApps(accountId: String): List<AppModel>

    suspend fun hasGooglePlayApp(accountId: String, packageName: String): Boolean

    /** @param appId as in the link: the id in App Store Connect, or the package name. */
    suspend fun hasReview(accountId: String, appId: String, reviewId: String): Boolean

    suspend fun repositorySnapshot(accountId: String, repositoryId: String): CodeHostRepositorySnapshot?

    /** Whether the repository is in the list of the account, or has alerts turned on. */
    suspend fun knowsRepository(accountId: String, repositoryId: String): Boolean
}
