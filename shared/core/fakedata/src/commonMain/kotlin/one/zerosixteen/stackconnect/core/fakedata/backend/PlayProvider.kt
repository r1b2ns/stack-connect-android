package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AppDetails
import io.github.r1b2ns.stackcore.AppDetailsInfo
import io.github.r1b2ns.stackcore.AppIcons
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.BundleInfo
import io.github.r1b2ns.stackcore.Capability
import io.github.r1b2ns.stackcore.CommitOptions
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.CustomerReviewsPage
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.PlayGrantInfo
import io.github.r1b2ns.stackcore.PlayUserInfo
import io.github.r1b2ns.stackcore.PlayUsers
import io.github.r1b2ns.stackcore.ReleaseChange
import io.github.r1b2ns.stackcore.ReleaseSummaryInfo
import io.github.r1b2ns.stackcore.ReviewResponse
import io.github.r1b2ns.stackcore.ReviewSubmission
import io.github.r1b2ns.stackcore.Reviews
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.StoreListingInfo
import io.github.r1b2ns.stackcore.StoreListings
import io.github.r1b2ns.stackcore.TrackInfo
import io.github.r1b2ns.stackcore.Tracks

/** Google Play in memory. */
internal class PlayProvider(private val developer: FakeStore<PlayState>) : FakeProvider(ServiceKind.GOOGLE_PLAY) {
    override fun capabilities(): List<Capability> = listOf(
        Capability.APPS,
        Capability.REVIEWS,
        Capability.APP_DETAILS,
        Capability.STORE_LISTINGS,
        Capability.TRACKS,
        Capability.APP_ICONS,
        Capability.RELEASE_MANAGEMENT,
        Capability.PLAY_USERS,
    )

    override suspend fun fetchApps(): List<AppInfo> = developer.use { apps.toList() }

    override fun appDetails() = PlayAppDetails(developer)

    override fun appIcons() = PlayAppIcons(developer)

    override fun reviews() = PlayReviews(developer)

    override fun storeListings() = PlayListings(developer)

    override fun tracks() = PlayTracks(developer)

    override fun playUsers() = PlayPeople(developer)
}

private fun <T> T?.ofPackage(name: String): T = this ?: throw FakeErrors.notFound("Package $name")

internal class PlayAppDetails(private val developer: FakeStore<PlayState>) : AppDetails(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchAppDetails(appId: String): AppDetailsInfo = developer.use { details[appId] }.ofPackage(appId)
}

internal class PlayAppIcons(private val developer: FakeStore<PlayState>) : AppIcons(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchIconUrl(appId: String): String? = developer.use { iconUrls[appId] }
}

internal class PlayListings(private val developer: FakeStore<PlayState>) : StoreListings(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchStoreListings(appId: String): List<StoreListingInfo> = developer.use { listings[appId] }.ofPackage(appId)
}

internal class PlayTracks(private val developer: FakeStore<PlayState>) : Tracks(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchTracks(appId: String): List<TrackInfo> = developer.use { tracks[appId] }.ofPackage(appId)

    /** Google answers a track without releases with an empty body, which the core cannot read; an unknown track is an empty list. */
    override suspend fun fetchReleaseSummaries(appId: String, track: String): List<ReleaseSummaryInfo> = developer.use {
        if (isQuotaExceeded) throw quotaError("GET applications/$appId/tracks/$track/releases", retryAfterSeconds = 60)
        val exists = track in standardTracks || tracks[appId].ofPackage(appId).any { it.track == track }
        summaries(appId, track).also { if (exists && it.isEmpty()) throw StackException.Decode(EMPTY_BODY) }
    }

    override suspend fun fetchBundles(appId: String): List<BundleInfo> = developer.use { bundles[appId] }.ofPackage(appId)

    override suspend fun applyReleaseChange(appId: String, track: String, change: ReleaseChange, options: CommitOptions): TrackInfo =
        developer.use {
            val before = tracks[appId].ofPackage(appId)
            val (releases, changed) = PlayReleaseRules(before, track, bundles.of(appId)).apply(change)
            val after = TrackInfo(track, releases)
            tracks[appId] = if (before.any { it.track == track }) before.map { if (it.track == track) after else it } else before + after
            lifecycles[releaseKey(appId, track, changed.versionCodes)] = "RELEASE_LIFECYCLE_STATE_" + when {
                changed.status == "draft" -> "DRAFT"
                options.sendForReview -> "IN_REVIEW"
                else -> "NOT_SENT_FOR_REVIEW"
            }
            after
        }

    private companion object {
        const val EMPTY_BODY = "tracks.releases.list response: EOF while parsing a value at line 1 column 0"
        val standardTracks = setOf("production", "beta", "alpha", "internal")
    }
}

/** Worded like the core, which answers 429 whatever Google said. */
internal fun quotaError(request: String, retryAfterSeconds: Int? = null): StackException {
    val retry = retryAfterSeconds?.let { " (Retry-After: $it s)" }.orEmpty()
    return StackException.Http(
        429u,
        "Listing releases quota exceeded. [PERMISSION_DENIED]; this is a Google Play API quota/rate limit, not a permission problem " +
            "— wait and retry later$retry (HTTP 403 on $request)",
    )
}

internal class PlayReviews(private val developer: FakeStore<PlayState>) : Reviews(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchCustomerReviews(appId: String): List<CustomerReview> =
        developer.use { reviews.of(appId).sortedByDescending { it.createdDate } }

    override suspend fun fetchCustomerReviewsPage(
        appId: String,
        sort: String,
        filterRating: List<String>,
        limit: UInt,
        pageToken: String?,
    ): CustomerReviewsPage {
        if (sort != "-createdDate") throw FakeErrors.unsupported("Sorting Google Play reviews by $sort")
        return developer.use { reviews.of(appId) }.reviewsPage(sort, filterRating, limit, pageToken)
    }

    override suspend fun replyToReview(reviewId: String, body: String): ReviewResponse = developer.use {
        if (body.length > MAX_REPLY) throw badRequest("Reply text is too long")
        val response = ReviewResponse("$reviewId/reply", body, null, developer.now.iso)
        reviews.change("Review $reviewId", { it.id == reviewId }) { it.copy(response = response) }
        response
    }

    override suspend fun deleteReviewResponse(responseId: String) = throw FakeErrors.unsupported("Deleting a Google Play reply")

    override suspend fun fetchReviewSubmissions(appId: String): List<ReviewSubmission> = throw FakeErrors.unsupported("Review submissions")

    override suspend fun submitReviewSubmission(submissionId: String) = throw FakeErrors.unsupported("Review submissions")

    override suspend fun discardReviewSubmission(submissionId: String) = throw FakeErrors.unsupported("Review submissions")

    private companion object {
        const val MAX_REPLY = 350
    }
}

internal class PlayPeople(private val developer: FakeStore<PlayState>) : PlayUsers(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchUsers(developerId: String): List<PlayUserInfo> {
        requireNumber(developerId)
        return developer.use { users.map { it.copy(name = resourceName(developerId, it.email)) } }
    }

    override suspend fun inviteUser(
        developerId: String,
        email: String,
        accountPermissions: List<String>,
        grants: List<PlayGrantInfo>,
        expirationTime: String?,
    ): PlayUserInfo {
        requireNumber(developerId)
        val name = resourceName(developerId, email)
        val user = PlayUserInfo(email, name, "INVITED", expirationTime, accountPermissions, grants, partial = false)
        return developer.use {
            if (users.any { it.email.equals(email, ignoreCase = true) }) {
                throw StackException.Http(409u, "User $email already exists (fake data).")
            }
            user.also(users::add)
        }
    }

    override suspend fun updateUser(
        developerId: String,
        email: String,
        accountPermissions: List<String>,
        expirationTime: String?,
    ): PlayUserInfo = change(developerId, email) { it.copy(developerAccountPermissions = accountPermissions, expirationTime = expirationTime) }

    override suspend fun deleteUser(developerId: String, email: String) {
        change(developerId, email) { it }
        developer.use { users.removeAll { it.email == email } }
    }

    override suspend fun setGrant(
        developerId: String,
        email: String,
        packageName: String,
        appLevelPermissions: List<String>,
    ): PlayGrantInfo {
        val grant = PlayGrantInfo(packageName, appLevelPermissions)
        change(developerId, email) { user -> user.copy(grants = user.grants.filterNot { it.packageName == packageName } + grant) }
        return grant
    }

    override suspend fun deleteGrant(developerId: String, email: String, packageName: String) {
        change(developerId, email) { user -> user.copy(grants = user.grants.filterNot { it.packageName == packageName }) }
    }

    private fun change(developerId: String, email: String, change: (PlayUserInfo) -> PlayUserInfo): PlayUserInfo {
        requireNumber(developerId)
        return developer.use { users.change("User $email", { it.email == email }, change) }
    }

    private fun resourceName(developerId: String, email: String) = "developers/$developerId/users/$email"

    /** The core checks the id before it sends anything, in these words. */
    private fun requireNumber(developerId: String) {
        if (developerId.isNotEmpty() && developerId.all { it in '0'..'9' }) return
        val problem = if (developerId.isEmpty()) "is empty" else "is not numeric"
        throw StackException.Http(
            404u,
            "local validation failed: developer ID \"${developerId.take(64)}\" $problem (${developerId.length} chars); " +
                "it is the number after /developers/ in a Play Console URL; request not sent to Google",
        )
    }
}
