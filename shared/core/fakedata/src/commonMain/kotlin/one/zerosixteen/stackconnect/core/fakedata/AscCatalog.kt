package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

internal const val NORTHWIND_ISSUER_ID = "3f6c1d52-8a4e-4b7f-9e21-6d0b5a9c4e17"
internal const val PERSONAL_ISSUER_ID = "a92e4b10-7c3d-4f58-b6e1-0d8c2f5a7b93"

/** One version with what hangs off it. */
data class FakeAppStoreVersion(
    val version: AppStoreVersionModel,
    val build: BuildModel,
    val phasedRelease: PhasedReleaseModel?,
)

data class FakeAppStoreApp(
    val app: AppModel,
    val versions: List<FakeAppStoreVersion>,
    /** Every build of the app, those of TestFlight included. */
    val builds: List<BuildModel>,
    val reviews: List<CustomerReviewModel>,
)

/** One App Store Connect team, expanded from its seed. */
internal class AscCatalog(
    val team: AscTeamSeed,
    private val accountId: String,
    val clock: FakeClock,
) {
    val apps: List<FakeAppStoreApp> = team.apps.map(::app)

    private fun app(seed: AscAppSeed): FakeAppStoreApp {
        val versions = seed.versions.map { version(seed, it) }
        val newest = seed.versions.first()
        val perPlatform = seed.versions
            .groupBy { it.platform }
            .values
            .map { it.first() }
        val awaiting = seed.versions.filter { it.state in awaitingStates }
        return FakeAppStoreApp(
            app = AppModel(
                id = seed.id,
                name = seed.name,
                bundleId = seed.bundleId,
                platform = newest.platform,
                accountId = accountId,
                iconUrl = seed.iconUrl,
                appStoreState = AppStoreState.fromRaw(newest.state),
                versionString = newest.version,
                lastModifiedDate = clock.daysAgo(newest.createdDaysAgo),
                hasReviewPending = awaiting.isNotEmpty(),
                platformVersions = perPlatform.map { platformVersion(seed, it) },
                awaitingVersions = awaiting.map { platformVersion(seed, it) },
            ),
            versions = versions,
            builds = (versions.map { it.build } + earlierBuilds(seed) + testFlightBuilds(seed)).distinctBy { it.id },
            reviews = seed.reviews.mapIndexed { index, review -> review(seed, index, review) },
        )
    }

    private fun versionId(app: AscAppSeed, seed: AscVersionSeed) = "ver-${slug(app.name)}-${slug(seed.platform)}-${seed.version}"

    private fun platformVersion(app: AscAppSeed, seed: AscVersionSeed) = AppPlatformVersion(
        platform = seed.platform,
        appStoreState = AppStoreState.fromRaw(seed.state),
        versionString = seed.version,
        id = versionId(app, seed),
        iconUrl = app.iconUrl,
    )

    private fun version(app: AscAppSeed, seed: AscVersionSeed): FakeAppStoreVersion {
        val id = versionId(app, seed)
        val created = clock.daysAgo(seed.createdDaysAgo)
        return FakeAppStoreVersion(
            version = AppStoreVersionModel(
                id = id,
                platform = AppPlatform.fromRaw(seed.platform),
                appStoreState = AppStoreState.fromRaw(seed.state),
                appVersionState = if (seed.state == "READY_FOR_SALE") "READY_FOR_DISTRIBUTION" else seed.state,
                versionString = seed.version,
                copyright = "© ${created.toString().take(4)} ${team.name}",
                releaseType = seed.releaseType,
                earliestReleaseDate = seed.releasesInDays?.let { clock.daysFromNow(it) },
                createdDate = created,
                appId = app.id,
            ),
            build = build(app, seed.platform, seed.version, seed.build, seed.createdDaysAgo + 0.4, "APPROVED"),
            phasedRelease = phasedRelease(id, seed),
        )
    }

    private fun phasedRelease(versionId: String, seed: AscVersionSeed): PhasedReleaseModel? = when {
        seed.phasedDay != null -> PhasedReleaseModel(
            id = "phased-$versionId",
            state = PhasedReleaseStatus.ACTIVE,
            startDate = clock.daysAgo(seed.phasedDay - 1.0) - 3.hours,
            totalPauseDuration = 0,
            currentDayNumber = seed.phasedDay,
        )

        seed.state == "PENDING_DEVELOPER_RELEASE" -> PhasedReleaseModel(
            id = "phased-$versionId",
            state = PhasedReleaseStatus.INACTIVE,
            totalPauseDuration = 0,
            currentDayNumber = 0,
        )

        else -> null
    }

    /** The rounds of TestFlight before each version, so an app has more than one page of builds. */
    private fun earlierBuilds(app: AscAppSeed): List<BuildModel> = app.versions.flatMap { version ->
        (1..EARLIER_BUILDS).mapNotNull { offset ->
            val number = version.build.toInt() - offset
            if (number <= 0) return@mapNotNull null
            val age = version.createdDaysAgo + 0.4 + offset * 0.8
            build(app, version.platform, version.version, number.toString(), age, "APPROVED")
        }
    }

    /** The next version: the oldest build is in testing, the last one still processes, the others wait for review. */
    private fun testFlightBuilds(app: AscAppSeed): List<BuildModel> {
        val seed = app.testFlight ?: return emptyList()
        seed.deliveredHoursAgo?.let { hours ->
            return seed.builds.map { build(app, app.versions.first().platform, seed.version, it, hours / 24, "APPROVED") }
        }
        return seed.builds.mapIndexed { index, number ->
            val state = when (index) {
                seed.builds.lastIndex -> null
                0 -> "APPROVED"
                else -> "WAITING_FOR_REVIEW"
            }
            build(app, app.versions.first().platform, seed.version, number, (seed.builds.size - index) * 1.7 - 1.2, state)
        }
    }

    /** Without a [betaReview] state the build is still processing. */
    private fun build(
        app: AscAppSeed,
        platform: String,
        version: String,
        number: String,
        uploadedDaysAgo: Double,
        betaReview: String?,
    ): BuildModel {
        val uploaded = clock.daysAgo(uploadedDaysAgo.coerceAtLeast(0.01))
        val expiration = uploaded + 90.days
        val isExpired = expiration < clock.now
        val external = when {
            betaReview == null -> "PROCESSING"
            isExpired -> "EXPIRED"
            betaReview == "APPROVED" -> "IN_BETA_TESTING"
            else -> "WAITING_FOR_BETA_REVIEW"
        }
        return BuildModel(
            id = "build-${slug(app.name)}-${slug(platform)}-$number",
            version = number,
            marketingVersion = version,
            processingState = if (betaReview == null) "PROCESSING" else "VALID",
            uploadedDate = uploaded,
            iconUrl = app.iconUrl,
            platform = platform,
            externalBuildState = external,
            betaReviewState = betaReview,
            submittedDate = betaReview?.let { minOf(uploaded + 3.hours, clock.now) },
            expirationDate = expiration,
            isExpired = isExpired,
            minOsVersion = if (platform == "MAC_OS") "14.0" else "17.0",
            buildAudienceType = "APP_STORE_ELIGIBLE",
            usesNonExemptEncryption = false,
            internalBuildState = if (betaReview != null && !isExpired) "IN_BETA_TESTING" else external,
            autoNotifyEnabled = true,
        )
    }

    private fun review(app: AscAppSeed, index: Int, seed: AscReviewSeed) = CustomerReviewModel(
        id = "review-${slug(app.name)}-$index",
        rating = seed.rating,
        title = seed.title,
        body = seed.body,
        reviewerNickname = seed.nickname,
        createdDate = clock.daysAgo(seed.daysAgo),
        territory = seed.territory,
        responseId = seed.reply?.let { "resp-${slug(app.name)}-$index" },
        responseBody = seed.reply,
        responseState = seed.reply?.let { if (seed.replyPending) "PENDING_PUBLISH" else "PUBLISHED" },
        responseDate = seed.reply?.let { clock.daysAgo((seed.daysAgo - 0.5).coerceAtLeast(0.05)) },
        appId = app.id,
    )

    fun signingAssets(): AppleSigningAssetsSnapshot = AppleSigningAssetsSnapshot(
        accountId = accountId,
        certificates = team.certificates.mapIndexed(::certificate),
        profiles = team.apps.map(::storeProfile),
        fetchedAt = clock.now,
        attemptedAt = clock.now,
    )

    private fun certificate(index: Int, seed: AscCertificateSeed): CertificateModel {
        val name = when (seed.type) {
            "DISTRIBUTION" -> "Apple Distribution: ${seed.owner}"
            "DEVELOPER_ID_APPLICATION" -> "Developer ID Application: ${seed.owner}"
            "MAC_INSTALLER_DISTRIBUTION" -> "3rd Party Mac Developer Installer: ${seed.owner}"
            else -> "Apple Development: ${seed.owner}"
        }
        val id = "cert-${slug(team.name)}-$index"
        return CertificateModel(
            id = id,
            displayName = name,
            name = name,
            certificateType = seed.type,
            platform = if (seed.type.startsWith("MAC") || seed.type.startsWith("DEVELOPER_ID")) "MAC_OS" else "IOS",
            serialNumber = fakeSha(id).take(16).uppercase(),
            expirationDate = clock.daysFromNow(seed.expiresInDays),
            isActivated = true,
        )
    }

    private fun storeProfile(app: AscAppSeed): ProvisioningProfileModel {
        val platform = app.versions.first().platform
        return ProvisioningProfileModel(
            id = "profile-${slug(app.name)}-store",
            name = "${app.name} App Store",
            profileType = when (platform) {
                "MAC_OS" -> "MAC_APP_STORE"
                "TV_OS" -> "TVOS_APP_STORE"
                else -> "IOS_APP_STORE"
            },
            profileState = "ACTIVE",
            platform = if (platform == "MAC_OS") "MAC_OS" else "IOS",
            uuid = fakeUuid("${app.id}-store"),
            bundleId = app.bundleId,
            createdDate = clock.daysAgo(150.0),
            expirationDate = clock.daysFromNow(215.0),
        )
    }

    private companion object {
        const val EARLIER_BUILDS = 6
        val awaitingStates = setOf("WAITING_FOR_REVIEW", "IN_REVIEW", "PENDING_DEVELOPER_RELEASE")
    }
}

/** The team with what Now looks for: a certificate about to expire, a bad review of today, a white label app. */
internal fun northwindTeam(includesWhiteLabel: Boolean): AscTeamSeed {
    val signals = ascNorthwind.apps.map { app ->
        if (app.name != "Trailhead") return@map app
        app.copy(
            reviews = app.reviews + AscReviewSeed(
                rating = 1,
                title = "Crashes since the update",
                body = "Since 4.2 the app closes when I open an offline map. Lost my track twice on the trail.",
                nickname = "summit_sam",
                territory = "USA",
                daysAgo = 2.0 / 24,
            ),
        )
    }
    return ascNorthwind.copy(
        apps = if (includesWhiteLabel) signals + listOf(amperiaSeed, amperiaQaSeed) else signals,
        certificates = ascNorthwind.certificates + AscCertificateSeed("DISTRIBUTION", "Northwind Labs", expiresInDays = 9.0),
    )
}
