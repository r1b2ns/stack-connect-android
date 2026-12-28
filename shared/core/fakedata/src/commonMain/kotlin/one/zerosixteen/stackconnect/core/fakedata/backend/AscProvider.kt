package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AccessibilityDeclarations
import io.github.r1b2ns.stackcore.Analytics
import io.github.r1b2ns.stackcore.AppDetails
import io.github.r1b2ns.stackcore.AppIcons
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.AppMetadata
import io.github.r1b2ns.stackcore.AppStoreVersions
import io.github.r1b2ns.stackcore.BetaAppLocalizations
import io.github.r1b2ns.stackcore.BetaAppReviewDetail
import io.github.r1b2ns.stackcore.BetaBuildLocalizations
import io.github.r1b2ns.stackcore.BetaFeedback
import io.github.r1b2ns.stackcore.BetaGroups
import io.github.r1b2ns.stackcore.Builds
import io.github.r1b2ns.stackcore.BundleIds
import io.github.r1b2ns.stackcore.Capability
import io.github.r1b2ns.stackcore.Certificates
import io.github.r1b2ns.stackcore.Devices
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.OfferCodes
import io.github.r1b2ns.stackcore.PlayUsers
import io.github.r1b2ns.stackcore.Profiles
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.Reviews
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.StoreListings
import io.github.r1b2ns.stackcore.Stores
import io.github.r1b2ns.stackcore.Tracks
import io.github.r1b2ns.stackcore.Users
import io.github.r1b2ns.stackcore.Webhooks

/** A connection of the core with nothing behind it. Without a native handle, closing has nothing to free. */
@Suppress("TooManyFunctions")
internal abstract class FakeProvider(private val service: ServiceKind) : Provider(NoHandle) {
    override fun close() = Unit

    override fun kind(): ServiceKind = service

    override suspend fun validate() = Unit

    override fun accessibilityDeclarations(): AccessibilityDeclarations? = null

    override fun analytics(): Analytics? = null

    override fun appDetails(): AppDetails? = null

    override fun appIcons(): AppIcons? = null

    override fun appMetadata(): AppMetadata? = null

    override fun appStoreVersions(): AppStoreVersions? = null

    override fun betaAppLocalizations(): BetaAppLocalizations? = null

    override fun betaAppReviewDetail(): BetaAppReviewDetail? = null

    override fun betaBuildLocalizations(): BetaBuildLocalizations? = null

    override fun betaFeedback(): BetaFeedback? = null

    override fun betaGroups(): BetaGroups? = null

    override fun builds(): Builds? = null

    override fun bundleIds(): BundleIds? = null

    override fun certificates(): Certificates? = null

    override fun devices(): Devices? = null

    override fun playUsers(): PlayUsers? = null

    override fun profiles(): Profiles? = null

    override fun reviews(): Reviews? = null

    override fun storeListings(): StoreListings? = null

    override fun stores(): Stores? = null

    override fun tracks(): Tracks? = null

    override fun users(): Users? = null

    override fun webhooks(): Webhooks? = null

    override fun offerCodes(): OfferCodes? = null
}

/** App Store Connect in memory. An Apple ID session has no Analytics Reports, as with the real service. */
@Suppress("TooManyFunctions")
internal class AscProvider(private val team: FakeStore<AscState>, private val hasReports: Boolean = true) :
    FakeProvider(ServiceKind.APP_STORE_CONNECT) {
    override fun capabilities(): List<Capability> = listOfNotNull(
        Capability.APPS,
        Capability.REVIEWS,
        Capability.APP_STORE_VERSIONS,
        Capability.BUILDS,
        Capability.BETA_GROUPS,
        Capability.BETA_BUILD_LOCALIZATIONS,
        Capability.BETA_APP_LOCALIZATIONS,
        Capability.BETA_APP_REVIEW_DETAIL,
        Capability.APP_METADATA,
        Capability.ACCESSIBILITY_DECLARATIONS,
        Capability.USERS,
        Capability.DEVICES,
        Capability.BUNDLE_IDS,
        Capability.CERTIFICATES,
        Capability.PROFILES,
        Capability.ANALYTICS.takeIf { hasReports },
        Capability.BETA_FEEDBACK,
        Capability.WEBHOOKS,
        Capability.OFFER_CODES,
    )

    override suspend fun fetchApps(): List<AppInfo> = team.use { apps.toList() }

    override fun accessibilityDeclarations() = AscAccessibility(team)

    override fun analytics() = if (hasReports) AscReports(team) else null

    override fun appMetadata() = AscMetadata(team)

    override fun appStoreVersions() = AscVersions(team)

    override fun betaAppLocalizations() = AscBetaAppTexts(team)

    override fun betaAppReviewDetail() = AscBetaReviewDetail(team)

    override fun betaBuildLocalizations() = AscBuildTexts(team)

    override fun betaFeedback() = AscFeedback(team)

    override fun betaGroups() = AscGroups(team)

    override fun builds() = AscBuilds(team)

    override fun bundleIds() = AscIdentifiers(team)

    override fun certificates() = AscCertificates(team)

    override fun devices() = AscDevices(team)

    override fun profiles() = AscProfiles(team)

    override fun reviews() = AscReviews(team)

    override fun users() = AscUsers(team)

    override fun webhooks() = AscWebhooks(team)

    override fun offerCodes() = AscOfferCodes(team)
}
