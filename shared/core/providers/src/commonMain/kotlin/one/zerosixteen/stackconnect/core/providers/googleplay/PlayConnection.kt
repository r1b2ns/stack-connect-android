package one.zerosixteen.stackconnect.core.providers.googleplay

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewResponseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayBundleModel
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.Page
import kotlin.time.Instant

// Every call answers `AppError.Offline` without a connection, reads included: Google's are slow to fail.

interface PlayApps {
    suspend fun validate(): Outcome<Unit>

    suspend fun apps(): Outcome<List<GooglePlayAppItem>>

    /** From the public store page; `null` for an app that is not published. */
    suspend fun iconUrl(packageName: String): Outcome<String?>
}

/**
 * What Google only serves inside an *edit*. Each call opens a temporary one, which cancels the edit the same service
 * account has open for the app somewhere else, like the upload of a CI. Call them only when the user opens or refreshes
 * the section, never from the sync (the rollout alerts are the one exception, and the user turns them on).
 */
interface PlayAppContent {
    suspend fun details(packageName: String): Outcome<GooglePlayAppDetailsModel>

    suspend fun listings(packageName: String): Outcome<List<GooglePlayStoreListingModel>>

    suspend fun tracks(packageName: String): Outcome<List<GooglePlayTrackModel>>

    suspend fun bundles(packageName: String): Outcome<List<GooglePlayBundleModel>>
}

interface PlayReleases {
    /** Needs no edit, so the sync can ask it. */
    suspend fun releaseSummaries(packageName: String, track: String): Outcome<List<GooglePlayReleaseSummaryModel>>

    /** Commits one change and answers the whole track as it is afterwards. Use `PlayReleaseWriter`, which checks the permission. */
    suspend fun applyReleaseChange(
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
        options: GooglePlayCommitOptions,
    ): Outcome<GooglePlayTrackModel>
}

interface PlayReviews {
    /** Only the reviews of the last seven days that have a text, newest first: Google gives no others. */
    suspend fun reviews(packageName: String, rating: Int? = null, limit: Int = 50, pageToken: String? = null):
        Outcome<Page<CustomerReviewModel>>

    /** A second reply replaces the first. There is no way to delete one. */
    suspend fun replyToReview(reviewId: String, body: String): Outcome<CustomerReviewResponseModel>
}

/** The people of a developer account. [developerId] is the number in the address of Play Console. */
interface PlayUsers {
    suspend fun users(developerId: String): Outcome<List<GooglePlayUserModel>>

    suspend fun inviteUser(developerId: String, invite: PlayUserInvite): Outcome<GooglePlayUserModel>

    suspend fun updateUser(
        developerId: String,
        email: String,
        accountPermissions: List<String>,
        expiration: Instant?,
    ): Outcome<GooglePlayUserModel>

    suspend fun deleteUser(developerId: String, email: String): Outcome<Unit>

    suspend fun setGrant(developerId: String, email: String, grant: GooglePlayGrantModel): Outcome<GooglePlayGrantModel>

    suspend fun deleteGrant(developerId: String, email: String, packageName: String): Outcome<Unit>
}

data class PlayUserInvite(
    val email: String,
    val accountPermissions: List<String>,
    val grants: List<GooglePlayGrantModel>,
    val expiration: Instant? = null,
)

/** Everything of one Google Play account. Ask for the narrowest interface that does the job. */
interface PlayConnection :
    PlayApps,
    PlayAppContent,
    PlayReleases,
    PlayReviews,
    PlayUsers,
    AutoCloseable
