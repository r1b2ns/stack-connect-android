package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUsersCache
import one.zerosixteen.stackconnect.core.model.GooglePlayVersionCodeSighting
import one.zerosixteen.stackconnect.core.model.GooglePlayVersionCodesSeenCache
import kotlin.time.Instant

internal data class PlayAppSeed(
    val packageName: String,
    val name: String,
    val symbol: String,
    val color: String,
    val website: String,
    val listings: List<GooglePlayStoreListingModel>,
    val tracks: List<GooglePlayTrackModel>,
    /** Version code to the state of its release, where it is not simply published or a draft. */
    val lifecycles: Map<String, String> = emptyMap(),
    val unreleasedBundles: List<String> = emptyList(),
    val reviews: List<PlayReviewSeed>,
)

internal data class PlayReviewSeed(
    val rating: Int,
    val body: String,
    val author: String,
    val daysAgo: Double,
    val reply: String? = null,
)

internal fun notes(entries: List<Pair<String, String>>) = entries.map { (language, text) -> GooglePlayLocalizedTextModel(language, text) }

data class FakePlayApp(
    val app: GooglePlayAppItem,
    val details: GooglePlayAppDetailsCache,
    val listings: GooglePlayStoreListingsCache,
    val tracks: GooglePlayTracksCache,
    val summaries: GooglePlayReleaseSummariesCache,
    val reviews: List<CustomerReviewModel>,
    /** Every version code uploaded, on a track or not, newest first. */
    val bundles: List<String>,
)

/** One Google Play developer account. */
internal class PlayCatalog(private val accountId: String, val clock: FakeClock) {
    val apps: List<FakePlayApp> = listOf(playTrailhead, playLedger, playMosaic, playHarbor).map(::app)

    private fun app(seed: PlayAppSeed) = FakePlayApp(
        app = GooglePlayAppItem(
            id = seed.packageName,
            packageName = seed.packageName,
            title = seed.name,
            iconUrl = fakeIconUrl(seed.name, seed.symbol, seed.color),
        ),
        details = GooglePlayAppDetailsCache(
            accountId,
            seed.packageName,
            GooglePlayAppDetailsModel(
                packageName = seed.packageName,
                defaultLanguage = seed.listings.firstOrNull()?.language,
                contactEmail = "android-support@northwind.example",
                contactPhone = "+1 415 555 0199",
                contactWebsite = seed.website,
            ),
        ),
        listings = GooglePlayStoreListingsCache(accountId, seed.packageName, seed.listings),
        tracks = GooglePlayTracksCache(accountId, seed.packageName, seed.tracks, fetchedAt = clock.daysAgo(1.0)),
        summaries = GooglePlayReleaseSummariesCache(
            accountId = accountId,
            packageName = seed.packageName,
            summaries = seed.tracks.flatMap { track -> summaries(seed, track) },
            fetchedAt = clock.daysAgo(1.0),
            tracksDiscoveredAt = clock.daysAgo(1.0),
        ),
        reviews = seed.reviews.mapIndexed { index, review -> review(seed, index, review) },
        bundles = (seed.tracks.flatMap { track -> track.releases.flatMap { it.versionCodes } } + seed.unreleasedBundles)
            .distinct()
            .sortedByDescending { it.toLong() },
    )

    private fun summaries(app: PlayAppSeed, track: GooglePlayTrackModel) = track.releases.map { release ->
        val state = release.versionCodes.firstNotNullOfOrNull { app.lifecycles[it] }
            ?: if (release.status == GooglePlayReleaseStatus.DRAFT) DRAFT else PUBLISHED
        GooglePlayReleaseSummaryModel(
            track = track.track,
            name = release.name,
            lifecycleState = GooglePlayReleaseLifecycleState.fromRaw(state),
            versionCodes = release.versionCodes,
        )
    }

    private fun review(app: PlayAppSeed, index: Int, seed: PlayReviewSeed): CustomerReviewModel {
        val id = "${app.packageName}/gp:AOqpTO${slug(app.name).take(3).uppercase()}${index}x${stableHash(seed.body) % 100_000}"
        return CustomerReviewModel(
            id = id,
            rating = seed.rating,
            body = seed.body,
            reviewerNickname = seed.author,
            createdDate = clock.daysAgo(seed.daysAgo),
            responseId = seed.reply?.let { "$id/reply" },
            responseBody = seed.reply,
            responseDate = seed.reply?.let { clock.daysAgo((seed.daysAgo - 0.3).coerceAtLeast(0.05)) },
            appId = app.packageName,
        )
    }

    /** Everything was there two days ago except the build the pipeline of GitLab just delivered. */
    fun versionCodesSeen(): GooglePlayVersionCodesSeenCache = GooglePlayVersionCodesSeenCache(
        accountId = accountId,
        packageName = playTrailhead.packageName,
        lastCheckedAt = clock.hoursAgo(0.1),
        tracks = playTrailhead.tracks.associate { track ->
            track.track to track.releases.flatMap { release ->
                release.versionCodes.map { code ->
                    val isDelivery = track.track == "internal" && code == DELIVERED_VERSION_CODE
                    GooglePlayVersionCodeSighting(
                        versionCode = code,
                        releaseName = release.name,
                        firstSeenAt = if (isDelivery) clock.hoursAgo(0.67) else clock.daysAgo(2.0),
                        notSeenAt = if (isDelivery) clock.hoursAgo(0.75) else null,
                        isBaseline = !isDelivery,
                    )
                }
            }
        },
    )

    fun users(): GooglePlayUsersCache = GooglePlayUsersCache(accountId, playUsers(clock), fetchedAt = clock.daysAgo(1.0))

    companion object {
        const val DEVELOPER_ID = "4829103756618820931"
        const val PROJECT_ID = "northwind-labs-play"
        const val CLIENT_EMAIL = "play-publisher@northwind-labs.iam.example"
        const val DELIVERED_VERSION_CODE = "4303"
        private const val DRAFT = "RELEASE_LIFECYCLE_STATE_DRAFT"
        private const val PUBLISHED = "RELEASE_LIFECYCLE_STATE_PUBLISHED"
    }
}

private fun playUsers(clock: FakeClock): List<GooglePlayUserModel> {
    fun user(
        email: String,
        state: String = "ACCESS_GRANTED",
        expires: Instant? = null,
        account: List<String> = emptyList(),
        grants: List<GooglePlayGrantModel> = emptyList(),
    ) = GooglePlayUserModel(email, "developers/0/users/$email", state, expires, account.map { "CAN_$it" + "_GLOBAL" }, grants)

    fun grant(app: String, vararg permissions: String) =
        GooglePlayGrantModel("com.northwind.$app", (listOf("VIEW_NON_FINANCIAL_DATA") + permissions).map { "CAN_$it" })

    return listOf(
        user("dana.whitfield@northwind.example", account = listOf("MANAGE_PERMISSIONS")),
        user(
            "omar.haddad@northwind.example",
            account = listOf(
                "VIEW_NON_FINANCIAL_DATA",
                "VIEW_APP_QUALITY",
                "MANAGE_PUBLIC_APKS",
                "MANAGE_TRACK_APKS",
                "MANAGE_TRACK_USERS",
            ),
        ),
        user(
            "aiko.kimura@northwind.example",
            grants = listOf(
                grant("trailhead", "MANAGE_PUBLIC_APKS", "MANAGE_TRACK_APKS", "MANAGE_PUBLIC_LISTING", "REPLY_TO_REVIEWS"),
                grant("ledger", "REPLY_TO_REVIEWS"),
            ),
        ),
        user("support@northwind.example", grants = listOf("trailhead", "mosaic", "harbor").map { grant(it, "REPLY_TO_REVIEWS") }),
        user(
            "priya.raman@northwind.example",
            account = listOf("VIEW_NON_FINANCIAL_DATA", "VIEW_FINANCIAL_DATA", "MANAGE_ORDERS"),
        ),
        user("kai.nakamura@contractor.example", "INVITED", clock.daysFromNow(45.0), grants = listOf(grant("harbor", "MANAGE_TRACK_APKS"))),
        user(
            "joana.lima@freelance.example",
            "INVITATION_EXPIRED",
            grants = listOf(grant("mosaic", "MANAGE_TRACK_APKS", "MANAGE_TRACK_USERS")),
        ),
        user(
            "lena.fischer@agency.example",
            "ACCESS_EXPIRED",
            clock.daysAgo(12.0),
            account = listOf("VIEW_NON_FINANCIAL_DATA", "MANAGE_PUBLIC_LISTING"),
        ),
        user(PlayCatalog.CLIENT_EMAIL, account = listOf("MANAGE_PERMISSIONS")),
        user(
            "ci-publisher@northwind-labs.iam.example",
            account = listOf("VIEW_NON_FINANCIAL_DATA", "MANAGE_TRACK_APKS", "MANAGE_PUBLIC_APKS"),
        ),
    )
}
