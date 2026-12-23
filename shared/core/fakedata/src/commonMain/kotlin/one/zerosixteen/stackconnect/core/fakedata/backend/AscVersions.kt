package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AppReviewDetailInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationUpdate
import io.github.r1b2ns.stackcore.AppStoreVersionInfo
import io.github.r1b2ns.stackcore.AppStoreVersions
import io.github.r1b2ns.stackcore.AttributeChange
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.CustomerReviewsPage
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.PhasedReleaseInfo
import io.github.r1b2ns.stackcore.ReviewResponse
import io.github.r1b2ns.stackcore.ReviewSubmission
import io.github.r1b2ns.stackcore.Reviews
import io.github.r1b2ns.stackcore.ScreenshotInfo
import io.github.r1b2ns.stackcore.ScreenshotSetInfo

private const val WAITING = "WAITING_FOR_REVIEW"
private const val DRAFT = "READY_FOR_REVIEW"

private fun AppStoreVersionInfo.inState(state: String) = copy(appStoreState = state, appVersionState = state)

@Suppress("TooManyFunctions")
internal class AscVersions(private val team: FakeStore<AscState>) : AppStoreVersions(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchVersions(appId: String, limit: UInt): List<AppStoreVersionInfo> =
        team.use { versions.of(appId).sortedByDescending { it.createdDate }.take(limit.toInt()) }

    /** A new version starts with the texts and the review contact of the one before it, as on App Store Connect. */
    override suspend fun createVersion(appId: String, platform: String, versionString: String): AppStoreVersionInfo = team.use {
        app(appId)
        val previous = versions.of(appId).filter { it.platform == platform }.maxByOrNull { it.createdDate.orEmpty() }
        val created = AppStoreVersionInfo(
            id = fakeId("ver"),
            appId = appId,
            platform = platform,
            appStoreState = "PREPARE_FOR_SUBMISSION",
            appVersionState = "PREPARE_FOR_SUBMISSION",
            versionString = versionString,
            copyright = "© ${team.now.day.take(4)} $teamName",
            releaseType = "AFTER_APPROVAL",
            createdDate = team.now.iso,
        )
        versions.append(appId, created)
        previous?.let { old ->
            localizations[created.id] = localizations.of(old.id).map { it.copy(id = fakeId("loc"), whatsNew = null) }
            reviewDetails[old.id]?.let { reviewDetails[created.id] = it.copy(id = fakeId("ard")) }
        }
        created
    }

    override suspend fun updateVersion(
        id: String,
        versionString: String?,
        copyright: String?,
        releaseType: String?,
        earliestReleaseDate: String?,
    ) = team.use<Unit> {
        changeVersion(id) {
            it.copy(
                versionString = versionString ?: it.versionString,
                copyright = copyright ?: it.copyright,
                releaseType = releaseType ?: it.releaseType,
                earliestReleaseDate = earliestReleaseDate ?: it.earliestReleaseDate,
            )
        }
    }

    override suspend fun deleteVersion(id: String) = team.use<Unit> {
        version(id)
        versions.removeAll { it.id == id }
        listOf(localizations, reviewDetails, phasedReleases, versionBuilds).forEach { it.remove(id) }
    }

    override suspend fun submitForReview(appId: String, versionId: String, platform: String?) = team.use {
        val version = changeVersion(versionId) { it.inState(WAITING) }
        val submission = ReviewSubmission(
            id = fakeId("sub"),
            appId = appId,
            platform = platform ?: version.platform,
            submittedDate = team.now.iso,
            state = WAITING,
            versionString = version.versionString,
            versionId = versionId,
            submittedByName = API_KEY_USER,
            submittedByEmail = null,
        )
        submissions.append(appId, submission)
    }

    override suspend fun cancelSubmission(appId: String) = cancelReview(appId)

    override suspend fun cancelReview(appId: String) = team.use<Unit> {
        val open = submissions
            .of(appId)
            .filter { it.state in setOf("READY_FOR_REVIEW", WAITING, "IN_REVIEW") }
            .maxByOrNull { it.submittedDate.orEmpty() }
            ?: throw FakeErrors.conflict("There is no submission in review for this app.")
        submissions.change("Review submission", { it.id == open.id }) { it.copy(state = "COMPLETE") }
        open.versionId?.let { id -> changeVersion(id) { it.inState("DEVELOPER_REJECTED") } }
    }

    override suspend fun rejectVersion(versionId: String) = team.use<Unit> {
        changeVersion(versionId) { it.inState("DEVELOPER_REJECTED") }
    }

    /** The version of the platform that was on sale is replaced. */
    override suspend fun releaseVersion(versionId: String) = team.use<Unit> {
        val released = version(versionId)
        versions[released.appId] = versions.of(released.appId).map { version ->
            val isReplaced = version.platform == released.platform && version.appStoreState == "READY_FOR_SALE" && version.id != versionId
            if (isReplaced) version.inState("REPLACED_WITH_NEW_VERSION") else version
        }
        changeVersion(versionId) { it.copy(appStoreState = "READY_FOR_SALE", appVersionState = "READY_FOR_DISTRIBUTION") }
    }

    override suspend fun fetchLocalizations(versionId: String): List<AppStoreLocalizationInfo> = team.use { localizations.of(versionId) }

    override suspend fun updateLocalization(
        id: String,
        description: String?,
        keywords: String?,
        promotionalText: String?,
        supportUrl: String?,
        marketingUrl: String?,
        whatsNew: String?,
    ) = team.use<Unit> {
        localizations.change("Localization $id", { it.id == id }) {
            it.copy(
                description = description ?: it.description,
                keywords = keywords ?: it.keywords,
                promotionalText = promotionalText ?: it.promotionalText,
                supportUrl = supportUrl ?: it.supportUrl,
                marketingUrl = marketingUrl ?: it.marketingUrl,
                whatsNew = whatsNew ?: it.whatsNew,
            )
        }
    }

    override suspend fun changeLocalization(id: String, update: AppStoreLocalizationUpdate) = team.use<Unit> {
        listOf(update.supportUrl, update.marketingUrl).forEach(::requireAddress)
        localizations.change("Localization $id", { it.id == id }) {
            it.copy(
                description = update.description.on(it.description),
                keywords = update.keywords.on(it.keywords),
                promotionalText = update.promotionalText.on(it.promotionalText),
                supportUrl = update.supportUrl.on(it.supportUrl),
                marketingUrl = update.marketingUrl.on(it.marketingUrl),
                whatsNew = update.whatsNew.on(it.whatsNew),
            )
        }
    }

    override suspend fun fetchScreenshotSets(localizationId: String): List<ScreenshotSetInfo> =
        team.use { screenshotSets.of(localizationId) }

    override suspend fun createScreenshotSet(localizationId: String, displayType: String): ScreenshotSetInfo = team.use {
        ScreenshotSetInfo(fakeId("sset"), displayType, emptyList()).also { screenshotSets.append(localizationId, it) }
    }

    override suspend fun deleteScreenshotSet(screenshotSetId: String) = team.use { screenshotSets.removeAll { it.id == screenshotSetId } }

    /** The app does not send screenshots yet. */
    override suspend fun uploadScreenshot(screenshotSetId: String, fileName: String, fileData: ByteArray): ScreenshotInfo =
        throw FakeErrors.unsupported("Uploading a screenshot")

    override suspend fun deleteScreenshot(screenshotId: String) = team.use {
        screenshotSets.keys.toList().forEach { key ->
            screenshotSets[key] = screenshotSets.of(key).map { set ->
                set.copy(screenshots = set.screenshots.filterNot { it.id == screenshotId })
            }
        }
    }

    override suspend fun fetchAppReviewDetail(versionId: String): AppReviewDetailInfo? = team.use { reviewDetails[versionId] }

    override suspend fun updateAppReviewDetail(
        detailId: String,
        contactFirstName: String?,
        contactLastName: String?,
        contactEmail: String?,
        contactPhone: String?,
        notes: String?,
        demoAccountName: String?,
        demoAccountPassword: String?,
        isDemoAccountRequired: Boolean?,
    ): AppReviewDetailInfo = team.use {
        val (version, detail) = reviewDetails.entries.firstOrNull { it.value.id == detailId }
            ?: throw FakeErrors.notFound("App review detail $detailId")
        val changed = detail.copy(
            contactFirstName = contactFirstName ?: detail.contactFirstName,
            contactLastName = contactLastName ?: detail.contactLastName,
            contactEmail = contactEmail ?: detail.contactEmail,
            contactPhone = contactPhone ?: detail.contactPhone,
            notes = notes ?: detail.notes,
            demoAccountName = demoAccountName ?: detail.demoAccountName,
            demoAccountPassword = demoAccountPassword ?: detail.demoAccountPassword,
            isDemoAccountRequired = isDemoAccountRequired ?: detail.isDemoAccountRequired,
        )
        changed.also { reviewDetails[version] = it }
    }

    override suspend fun createAppReviewDetail(
        versionId: String,
        contactFirstName: String?,
        contactLastName: String?,
        contactEmail: String?,
        contactPhone: String?,
        notes: String?,
        demoAccountName: String?,
        demoAccountPassword: String?,
        isDemoAccountRequired: Boolean?,
    ): AppReviewDetailInfo = team.use {
        version(versionId)
        if (versionId in reviewDetails) throw FakeErrors.conflict("This version already has review details.")
        AppReviewDetailInfo(
            id = fakeId("ard"),
            contactFirstName = contactFirstName,
            contactLastName = contactLastName,
            contactEmail = contactEmail,
            contactPhone = contactPhone,
            notes = notes,
            demoAccountName = demoAccountName,
            demoAccountPassword = demoAccountPassword,
            isDemoAccountRequired = isDemoAccountRequired,
        ).also { reviewDetails[versionId] = it }
    }

    override suspend fun fetchPhasedRelease(versionId: String): PhasedReleaseInfo? = team.use { phasedReleases[versionId] }

    override suspend fun createPhasedRelease(versionId: String, state: String): PhasedReleaseInfo = team.use {
        val isActive = state == "ACTIVE"
        PhasedReleaseInfo(
            id = fakeId("phased"),
            state = state,
            startDate = if (isActive) team.now.iso else null,
            totalPauseDuration = 0,
            currentDayNumber = if (isActive) 1 else 0,
        ).also { phasedReleases[versionId] = it }
    }

    override suspend fun updatePhasedReleaseState(id: String, state: String): PhasedReleaseInfo = team.use {
        val (version, phased) = phasedReleases.entries.firstOrNull { it.value.id == id } ?: throw FakeErrors.notFound("Phased release $id")
        val day = if (state == "COMPLETE") 7 else phased.currentDayNumber
        phased.copy(state = state, currentDayNumber = day).also { phasedReleases[version] = it }
    }

    override suspend fun deletePhasedRelease(id: String) = team.use<Unit> { phasedReleases.values.removeAll { it.id == id } }
}

internal class AscReviews(private val team: FakeStore<AscState>) : Reviews(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchCustomerReviews(appId: String): List<CustomerReview> =
        team.use { reviews.of(appId).sortedByDescending { it.createdDate } }

    override suspend fun fetchCustomerReviewsPage(
        appId: String,
        sort: String,
        filterRating: List<String>,
        limit: UInt,
        pageToken: String?,
    ): CustomerReviewsPage = team.use { reviews.of(appId) }.reviewsPage(sort, filterRating, limit, pageToken)

    override suspend fun replyToReview(reviewId: String, body: String): ReviewResponse = team.use {
        val response = ReviewResponse(fakeId("resp"), body, "PENDING_PUBLISH", team.now.iso)
        reviews.change("Customer review $reviewId", { it.id == reviewId }) { it.copy(response = response) }
        response
    }

    override suspend fun deleteReviewResponse(responseId: String) = team.use {
        reviews.keys.toList().forEach { key ->
            reviews[key] = reviews.of(key).map { if (it.response?.id == responseId) it.copy(response = null) else it }
        }
    }

    override suspend fun fetchReviewSubmissions(appId: String): List<ReviewSubmission> =
        team.use { submissions.of(appId).sortedByDescending { it.submittedDate } }

    override suspend fun submitReviewSubmission(submissionId: String) = team.use<Unit> {
        val sent = submissions.change("Review submission $submissionId", { it.id == submissionId }) {
            it.copy(state = WAITING, submittedDate = team.now.iso)
        }
        sent.versionId?.let { id -> changeVersion(id) { it.inState(WAITING) } }
    }

    /** A draft loses its version; what waits or is in review is canceled. */
    override suspend fun discardReviewSubmission(submissionId: String) = team.use<Unit> {
        val submission = submissions.keys
            .flatMap { submissions.of(it) }
            .firstOrNull { it.id == submissionId }
            ?: throw FakeErrors.notFound("Review submission $submissionId")
        val isDraft = submission.state == DRAFT
        when {
            isDraft -> {
                submissions.removeAll { it.id == submissionId }
            }

            submission.state in setOf(WAITING, "IN_REVIEW", "UNRESOLVED_ISSUES") -> {
                submissions.change("Review submission", { it.id == submissionId }) { it.copy(state = "COMPLETE") }
            }

            else -> {
                return@use
            }
        }
        submission.versionId?.let { id -> changeVersion(id) { it.inState(if (isDraft) "PREPARE_FOR_SUBMISSION" else "DEVELOPER_REJECTED") } }
    }
}

/** The value after a change; without one it stays. */
internal fun AttributeChange?.on(old: String?): String? = when (this) {
    null -> old
    is AttributeChange.Set -> value
    AttributeChange.Clear -> null
}

/** App Store Connect refuses an empty address: it has to be cleared. */
internal fun requireAddress(change: AttributeChange?) {
    if (change is AttributeChange.Set && change.value.isBlank()) throw FakeErrors.conflict("The URL is not valid.")
}

/** One page of the reviews of either store. */
internal fun List<CustomerReview>.reviewsPage(
    sort: String,
    filterRating: List<String>,
    limit: UInt,
    pageToken: String?,
): CustomerReviewsPage {
    val ratings = filterRating.mapNotNull(String::toIntOrNull)
    val newestFirst = compareByDescending<CustomerReview> { it.createdDate }
    val order = when (sort) {
        "createdDate" -> compareBy { it.createdDate }
        "-rating" -> compareByDescending<CustomerReview> { it.rating }.then(newestFirst)
        "rating" -> compareBy<CustomerReview> { it.rating }.then(newestFirst)
        else -> newestFirst
    }
    val (reviews, next) = filter { ratings.isEmpty() || it.rating in ratings }.sortedWith(order).page(limit, pageToken)
    return CustomerReviewsPage(reviews, next)
}
