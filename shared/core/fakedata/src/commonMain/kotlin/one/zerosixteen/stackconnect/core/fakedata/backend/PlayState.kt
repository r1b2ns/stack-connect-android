package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AppDetailsInfo
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.BundleInfo
import io.github.r1b2ns.stackcore.CountryTargetingInfo
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.LocalizedTextInfo
import io.github.r1b2ns.stackcore.PlayGrantInfo
import io.github.r1b2ns.stackcore.PlayUserInfo
import io.github.r1b2ns.stackcore.ReleaseSummaryInfo
import io.github.r1b2ns.stackcore.StoreListingInfo
import io.github.r1b2ns.stackcore.TrackInfo
import io.github.r1b2ns.stackcore.TrackReleaseInfo
import one.zerosixteen.stackconnect.core.fakedata.FakePlayApp
import one.zerosixteen.stackconnect.core.fakedata.PlayCatalog
import one.zerosixteen.stackconnect.core.fakedata.fakeSha
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel

/** One Google Play developer account in the records of the core. Everything but the users is by package name. */
internal class PlayState(
    /** Every list of releases answers that the quota is used up. */
    val isQuotaExceeded: Boolean = false,
) {
    val apps = mutableListOf<AppInfo>()
    val iconUrls = mutableMapOf<String, String>()
    val details = mutableMapOf<String, AppDetailsInfo>()
    val listings: Lists<StoreListingInfo> = mutableMapOf()
    val tracks: Lists<TrackInfo> = mutableMapOf()
    val bundles: Lists<BundleInfo> = mutableMapOf()
    val reviews: Lists<CustomerReview> = mutableMapOf()
    val users = mutableListOf<PlayUserInfo>()

    /** By app, track and version codes. */
    val lifecycles = mutableMapOf<List<String>, String>()

    fun summaries(app: String, track: String): List<ReleaseSummaryInfo> =
        tracks.of(app).firstOrNull { it.track == track }?.releases.orEmpty().map { release ->
            ReleaseSummaryInfo(track, release.name, lifecycles[releaseKey(app, track, release.versionCodes)], release.versionCodes)
        }
}

internal fun releaseKey(app: String, track: String, versionCodes: List<String>) = listOf(app, track) + versionCodes.sorted()

internal fun playState(catalog: PlayCatalog, isQuotaExceeded: Boolean) = PlayState(isQuotaExceeded).apply {
    catalog.apps.forEach(::addApp)
    users += catalog.users().users.map(GooglePlayUserModel::record)
}

private fun PlayState.addApp(app: FakePlayApp) {
    val id = app.app.packageName
    apps += AppInfo(id, app.app.title.orEmpty(), id, "ANDROID")
    app.app.iconUrl?.let { iconUrls[id] = it }
    with(app.details.details) { details[id] = AppDetailsInfo(id, defaultLanguage, contactEmail, contactPhone, contactWebsite) }
    listings[id] = app.listings.listings.map { StoreListingInfo(it.language, it.title, it.shortDescription, it.fullDescription, it.video) }
    tracks[id] = app.tracks.tracks.map { track -> TrackInfo(track.track, track.releases.map(GooglePlayReleaseModel::record)) }
    bundles[id] = app.bundles.map { code -> BundleInfo(code, (fakeSha("$id/$code") + fakeSha("$code/$id")).take(64)) }
    reviews[id] = app.reviews.map(CustomerReviewModel::record)
    app.summaries.summaries.forEach { release ->
        release.lifecycleState.raw?.let { lifecycles[releaseKey(id, release.track, release.versionCodes)] = it }
    }
}

private fun GooglePlayReleaseModel.record() = TrackReleaseInfo(
    name = name,
    status = status.raw,
    versionCodes = versionCodes,
    userFraction = userFraction,
    releaseNotes = releaseNotes.map { LocalizedTextInfo(it.language, it.text) },
    inAppUpdatePriority = inAppUpdatePriority,
    countryTargeting = countryTargeting?.let { CountryTargetingInfo(it.countries, it.includeRestOfWorld) },
)

private fun GooglePlayUserModel.record() = PlayUserInfo(
    email = email,
    name = resourceName,
    accessState = accessStateRaw,
    expirationTime = expirationTime?.iso,
    developerAccountPermissions = developerAccountPermissions,
    grants = grants.map { PlayGrantInfo(it.packageName, it.appLevelPermissions) },
    partial = partial,
)
