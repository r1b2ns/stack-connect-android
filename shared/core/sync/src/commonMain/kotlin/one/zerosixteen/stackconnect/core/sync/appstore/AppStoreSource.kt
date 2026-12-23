package one.zerosixteen.stackconnect.core.sync.appstore

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection

/** The certificates and profiles of a team. */
interface SigningSource {
    suspend fun certificates(): Outcome<List<CertificateModel>>

    suspend fun profiles(): Outcome<List<ProvisioningProfileModel>>
}

/** All a sync asks App Store Connect. */
interface AppStoreSource : SigningSource {
    suspend fun validate(): Outcome<Unit>

    suspend fun apps(accountId: String): Outcome<List<AppModel>>

    suspend fun iconUrl(appId: String): Outcome<String?>

    suspend fun versions(appId: String): Outcome<List<AppStoreVersionModel>>

    suspend fun builds(appId: String): Outcome<List<BuildModel>>

    suspend fun phasedRelease(versionId: String): Outcome<PhasedReleaseModel?>

    suspend fun newestReviews(appId: String, limit: Int): Outcome<List<CustomerReviewModel>>
}

fun interface AppStoreSources {
    suspend fun of(accountId: String): Outcome<AppStoreSource>
}

class ConnectedAppStoreSources(private val connections: AccountConnections) : AppStoreSources {
    override suspend fun of(accountId: String): Outcome<AppStoreSource> = connections.appStore(accountId).map(::ConnectionSource)

    private class ConnectionSource(private val connection: AppStoreConnection) : AppStoreSource {
        override suspend fun validate() = connection.validate()

        override suspend fun apps(accountId: String) = connection.apps(accountId)

        override suspend fun iconUrl(appId: String) = connection.iconUrl(appId)

        override suspend fun versions(appId: String) = connection.versions(appId, limit = 20)

        override suspend fun builds(appId: String) = connection.builds(appId, limit = 50)

        override suspend fun phasedRelease(versionId: String) = connection.phasedRelease(versionId)

        override suspend fun newestReviews(appId: String, limit: Int) = connection.customerReviews(appId, limit = limit).map { it.items }

        override suspend fun certificates() = connection.certificates()

        override suspend fun profiles() = connection.profiles()
    }
}
