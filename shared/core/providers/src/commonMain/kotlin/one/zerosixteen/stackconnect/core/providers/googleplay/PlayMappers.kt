package one.zerosixteen.stackconnect.core.providers.googleplay

import io.github.r1b2ns.stackcore.AppDetailsInfo
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.ChangesInReviewBehavior
import io.github.r1b2ns.stackcore.CommitOptions
import io.github.r1b2ns.stackcore.LocalizedTextInfo
import io.github.r1b2ns.stackcore.NewRelease
import io.github.r1b2ns.stackcore.NewReleaseStatus
import io.github.r1b2ns.stackcore.PlayGrantInfo
import io.github.r1b2ns.stackcore.PlayUserInfo
import io.github.r1b2ns.stackcore.ReleaseChange
import io.github.r1b2ns.stackcore.ReleaseMetadataUpdate
import io.github.r1b2ns.stackcore.ReleaseSummaryInfo
import io.github.r1b2ns.stackcore.StoreListingInfo
import io.github.r1b2ns.stackcore.TrackInfo
import io.github.r1b2ns.stackcore.TrackReleaseInfo
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayCountryTargetingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayNewRelease
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.providers.parseCoreDate

internal fun AppInfo.toPlayApp() = GooglePlayAppItem(id = bundleId, packageName = bundleId, title = name.ifEmpty { null })

internal fun AppDetailsInfo.toModel() = GooglePlayAppDetailsModel(appId, defaultLanguage, contactEmail, contactPhone, contactWebsite)

internal fun StoreListingInfo.toModel() = GooglePlayStoreListingModel(language, title, shortDescription, fullDescription, video)

internal fun TrackInfo.toModel() = GooglePlayTrackModel(track, releases.map { it.toModel() })

private fun TrackReleaseInfo.toModel() = GooglePlayReleaseModel(
    name = name,
    status = GooglePlayReleaseStatus.fromRaw(status),
    versionCodes = versionCodes,
    userFraction = userFraction,
    releaseNotes = releaseNotes.map { GooglePlayLocalizedTextModel(it.language, it.text) },
    inAppUpdatePriority = inAppUpdatePriority,
    countryTargeting = countryTargeting?.let { GooglePlayCountryTargetingModel(it.countries, it.includeRestOfWorld) },
)

internal fun ReleaseSummaryInfo.toModel() =
    GooglePlayReleaseSummaryModel(track, name, GooglePlayReleaseLifecycleState.fromRaw(lifecycleState), versionCodes)

internal fun PlayGrantInfo.toModel() = GooglePlayGrantModel(packageName, appLevelPermissions)

internal fun PlayUserInfo.toModel() = GooglePlayUserModel(
    email = email,
    resourceName = name,
    accessStateRaw = accessState,
    expirationTime = parseCoreDate(expirationTime),
    developerAccountPermissions = developerAccountPermissions,
    grants = grants.map { it.toModel() },
    partial = partial,
)

// Country targeting is only shown: `null` keeps what the release has.

internal fun GooglePlayReleaseChange.toCore(): ReleaseChange = when (this) {
    is GooglePlayReleaseChange.SetRollout -> ReleaseChange.SetRollout(versionCodes, userFraction)

    is GooglePlayReleaseChange.Halt -> ReleaseChange.Halt(versionCodes)

    is GooglePlayReleaseChange.Resume -> ReleaseChange.Resume(versionCodes)

    is GooglePlayReleaseChange.Complete -> ReleaseChange.Complete(versionCodes)

    is GooglePlayReleaseChange.UpdateMetadata -> ReleaseChange.UpdateMetadata(
        versionCodes,
        ReleaseMetadataUpdate(update.name, update.releaseNotes?.toCore(), update.inAppUpdatePriority, countryTargeting = null),
    )

    is GooglePlayReleaseChange.Create -> ReleaseChange.CreateRelease(release.toCore())

    is GooglePlayReleaseChange.Promote -> ReleaseChange.Promote(
        fromTrack = fromTrack,
        versionCodes = versionCodes,
        status = status.toCore(),
        name = name,
        releaseNotes = releaseNotes?.toCore(),
        inAppUpdatePriority = inAppUpdatePriority,
        countryTargeting = null,
    )
}

private fun GooglePlayNewRelease.toCore() = NewRelease(
    versionCodes = versionCodes,
    name = name,
    releaseNotes = releaseNotes.toCore(),
    status = status.toCore(),
    inAppUpdatePriority = inAppUpdatePriority,
    countryTargeting = null,
)

private fun GooglePlayNewReleaseStatus.toCore(): NewReleaseStatus = when (this) {
    GooglePlayNewReleaseStatus.Draft -> NewReleaseStatus.Draft
    is GooglePlayNewReleaseStatus.InProgress -> NewReleaseStatus.InProgress(userFraction)
    GooglePlayNewReleaseStatus.Completed -> NewReleaseStatus.Completed
}

private fun List<GooglePlayLocalizedTextModel>.toCore() = map { LocalizedTextInfo(it.language, it.text) }

internal fun GooglePlayCommitOptions.toCore() = CommitOptions(
    sendForReview = sendForReview,
    changesInReviewBehavior = when (reviewInProgress) {
        GooglePlayCommitOptions.ReviewInProgress.STOP_AND_REPORT -> ChangesInReviewBehavior.ERROR_IF_IN_REVIEW
        GooglePlayCommitOptions.ReviewInProgress.CANCEL_AND_RESUBMIT -> ChangesInReviewBehavior.CANCEL_IN_REVIEW_AND_SUBMIT
    },
)
