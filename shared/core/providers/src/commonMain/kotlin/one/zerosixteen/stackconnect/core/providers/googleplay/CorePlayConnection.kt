package one.zerosixteen.stackconnect.core.providers.googleplay

import io.github.r1b2ns.stackcore.PlayGrantInfo
import io.github.r1b2ns.stackcore.Provider
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.GooglePlayBundleModel
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.providers.CoreSession
import one.zerosixteen.stackconnect.core.providers.appstore.NEWEST_REVIEWS_FIRST
import one.zerosixteen.stackconnect.core.providers.appstore.toModel
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginTokens
import one.zerosixteen.stackconnect.core.providers.toCoreDate
import kotlin.time.Instant

/** Google Play over the Rust core, with a service account or with a Google login ([login]). */
@Suppress("TooManyFunctions")
internal class CorePlayConnection(private val session: CoreSession<Provider>, private val login: GoogleLoginTokens?) : PlayConnection {
    private suspend fun <C : AutoCloseable, T> call(capability: Provider.() -> C?, call: suspend (C) -> T): Outcome<T> =
        signedIn {
            session.write { provider ->
                (provider.capability() ?: throw AppError.Unsupported("This account does not offer it")).use { call(it) }
            }
        }

    private suspend fun <T> signedIn(call: suspend () -> Outcome<T>): Outcome<T> = login?.signedIn(call) ?: call()

    override suspend fun validate() = signedIn { session.write { it.validate() } }

    override suspend fun apps() = signedIn { session.write { provider -> provider.fetchApps().map { it.toPlayApp() } } }

    override suspend fun iconUrl(packageName: String) = call(Provider::appIcons) { icons ->
        // It goes straight to an image view: only a remote https address.
        icons.fetchIconUrl(packageName)?.takeIf { it.startsWith("https://", ignoreCase = true) }
    }

    override suspend fun details(packageName: String) = call(Provider::appDetails) { it.fetchAppDetails(packageName).toModel() }

    override suspend fun listings(packageName: String) = call(Provider::storeListings) { listings ->
        listings.fetchStoreListings(packageName).map { it.toModel() }
    }

    override suspend fun tracks(packageName: String) = call(Provider::tracks) { tracks ->
        tracks.fetchTracks(packageName).map { it.toModel() }
    }

    override suspend fun bundles(packageName: String) = call(Provider::tracks) { tracks ->
        tracks.fetchBundles(packageName).map { GooglePlayBundleModel(it.versionCode, it.sha256) }
    }

    override suspend fun releaseSummaries(packageName: String, track: String): Outcome<List<GooglePlayReleaseSummaryModel>> {
        val answer = call(Provider::tracks) { tracks -> tracks.fetchReleaseSummaries(packageName, track).map { it.toModel() } }
        return if (answer.isEmptyBody) Outcome.Success(emptyList()) else answer
    }

    override suspend fun applyReleaseChange(
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
        options: GooglePlayCommitOptions,
    ) = call(Provider::tracks) { it.applyReleaseChange(packageName, track, change.toCore(), options.toCore()).toModel() }

    override suspend fun reviews(packageName: String, rating: Int?, limit: Int, pageToken: String?) = call(Provider::reviews) { reviews ->
        val page = reviews.fetchCustomerReviewsPage(
            appId = packageName,
            sort = NEWEST_REVIEWS_FIRST,
            filterRating = listOfNotNull(rating?.toString()),
            limit = limit.coerceIn(1, MAX_REVIEWS).toUInt(),
            pageToken = pageToken,
        )
        Page(page.reviews.map { it.toModel(packageName) }, page.nextToken)
    }

    override suspend fun replyToReview(reviewId: String, body: String) =
        call(Provider::reviews) { it.replyToReview(reviewId, body).toModel() }

    override suspend fun users(developerId: String) = call(Provider::playUsers) { users ->
        users.fetchUsers(developerId).map { it.toModel() }
    }

    override suspend fun inviteUser(developerId: String, invite: PlayUserInvite) = call(Provider::playUsers) { users ->
        val grants = invite.grants.map { PlayGrantInfo(it.packageName, it.appLevelPermissions) }
        users.inviteUser(developerId, invite.email, invite.accountPermissions, grants, invite.expiration?.toCoreDate()).toModel()
    }

    override suspend fun updateUser(developerId: String, email: String, accountPermissions: List<String>, expiration: Instant?) =
        call(Provider::playUsers) { it.updateUser(developerId, email, accountPermissions, expiration?.toCoreDate()).toModel() }

    override suspend fun deleteUser(developerId: String, email: String) =
        call(Provider::playUsers) { it.deleteUser(developerId, email) }

    override suspend fun setGrant(developerId: String, email: String, grant: GooglePlayGrantModel) = call(Provider::playUsers) {
        it.setGrant(developerId, email, grant.packageName, grant.appLevelPermissions).toModel()
    }

    override suspend fun deleteGrant(developerId: String, email: String, packageName: String) =
        call(Provider::playUsers) { it.deleteGrant(developerId, email, packageName) }

    override fun close() = session.close()

    private companion object {
        const val MAX_REVIEWS = 100
    }
}

/** Google answers a track without releases with an empty body, which the core cannot read. */
internal val Outcome<*>.isEmptyBody: Boolean
    get() {
        val detail = ((this as? Outcome.Failure)?.error as? AppError.InvalidResponse)?.detail ?: return false
        return detail.startsWith("tracks.releases.list response:") && "EOF while parsing a value at line 1 column 0" in detail
    }
