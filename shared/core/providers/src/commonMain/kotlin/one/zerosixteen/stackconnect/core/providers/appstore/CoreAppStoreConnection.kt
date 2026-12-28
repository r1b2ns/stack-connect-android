package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AppServerNotificationUrlsUpdate
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.WebhookCreate
import io.github.r1b2ns.stackcore.WebhookUpdate
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.BundleCapabilityModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.providers.CoreSession
import one.zerosixteen.stackconnect.core.providers.toCoreDate
import java.time.LocalDate
import kotlin.time.Instant

/** App Store Connect over the Rust core, with an API key or with the session of an Apple ID. */
internal class CoreAppStoreConnection(private val session: CoreSession<Provider>, private val watch: AppleSessionWatch?) :
    AppStoreConnection {
    private suspend fun <C : AutoCloseable, T> read(capability: Provider.() -> C?, call: suspend (C) -> T): Outcome<T> =
        watched(session.read { it.with(capability, call) })

    private suspend fun <C : AutoCloseable, T> write(capability: Provider.() -> C?, call: suspend (C) -> T): Outcome<T> =
        watched(session.write { it.with(capability, call) })

    private suspend fun <C : AutoCloseable, T> Provider.with(capability: Provider.() -> C?, call: suspend (C) -> T): T =
        (capability() ?: throw AppError.Unsupported("This account does not offer it")).use { call(it) }

    /** Every answer tells whether the Apple ID is still signed in. */
    private suspend fun <T> watched(outcome: Outcome<T>): Outcome<T> = outcome.also { watch?.onAnswer(it.errorOrNull()) }

    override fun close() = session.close()

    // AppStoreApps
    override suspend fun validate() = watched(session.write { it.validate() })

    override suspend fun apps(accountId: String) = watched(session.read { provider -> provider.fetchApps().map { it.toModel(accountId) } })

    override suspend fun iconUrl(appId: String) = read(Provider::appMetadata) { appMetadata -> appMetadata.fetchIconUrl(appId) }

    // AppStoreVersions
    override suspend fun versions(
        appId: String,
        limit: Int,
    ) = read(Provider::appStoreVersions) { appStoreVersions -> appStoreVersions.fetchVersions(appId, limit.toUInt()).map { it.toModel() } }

    override suspend fun createVersion(appId: String, platform: AppPlatform, version: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.createVersion(appId, platform.raw, version).toModel() }

    override suspend fun updateVersion(
        id: String,
        versionString: String?,
        copyright: String?,
        releaseType: String?,
        earliestReleaseDate: Instant?,
    ) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.updateVersion(id, versionString, copyright, releaseType, earliestReleaseDate?.toCoreDate()) }

    override suspend fun deleteVersion(id: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.deleteVersion(id) }

    override suspend fun submitForReview(appId: String, versionId: String, platform: AppPlatform?) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.submitForReview(appId, versionId, platform?.raw) }

    override suspend fun cancelReview(appId: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.cancelReview(appId) }

    override suspend fun cancelSubmission(appId: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.cancelSubmission(appId) }

    override suspend fun releaseVersion(versionId: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.releaseVersion(versionId) }

    override suspend fun rejectVersion(versionId: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.rejectVersion(versionId) }

    override suspend fun phasedRelease(versionId: String) = read(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.fetchPhasedRelease(versionId)?.toModel() }

    override suspend fun createPhasedRelease(versionId: String, state: PhasedReleaseStatus) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.createPhasedRelease(versionId, state.raw).toModel() }

    override suspend fun updatePhasedRelease(id: String, state: PhasedReleaseStatus) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.updatePhasedReleaseState(id, state.raw).toModel() }

    override suspend fun deletePhasedRelease(id: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.deletePhasedRelease(id) }

    override suspend fun currentBuild(versionId: String) = read(
        Provider::builds,
    ) { builds -> builds.fetchCurrentBuild(versionId)?.toModel() }

    override suspend fun attachBuild(versionId: String, buildId: String) = write(
        Provider::builds,
    ) { builds -> builds.attachBuild(versionId, buildId) }

    override suspend fun reviewContact(versionId: String) = read(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.fetchAppReviewDetail(versionId)?.toModel() }

    override suspend fun createReviewContact(versionId: String, contact: ReviewContactModel) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions ->
        appStoreVersions
            .createAppReviewDetail(
                versionId,
                contact.firstName.orAbsent(),
                contact.lastName.orAbsent(),
                contact.email.orAbsent(),
                contact.phone.orAbsent(),
                contact.notes.orAbsent(),
                contact.demoAccountName.orAbsent(),
                contact.demoAccountPassword.orAbsent(),
                contact.isDemoAccountRequired,
            ).toModel()
    }

    override suspend fun updateReviewContact(contact: ReviewContactModel) = write(Provider::appStoreVersions) { appStoreVersions ->
        appStoreVersions.updateAppReviewDetail(
            contact.id,
            contact.firstName,
            contact.lastName,
            contact.email,
            contact.phone,
            contact.notes,
            contact.demoAccountName,
            contact.demoAccountPassword,
            contact.isDemoAccountRequired,
        )
        Unit
    }

    // AppStoreMetadata
    override suspend fun localizations(
        versionId: String,
    ) = read(Provider::appStoreVersions) { appStoreVersions -> appStoreVersions.fetchLocalizations(versionId).map { it.toModel() } }

    override suspend fun updateLocalization(localization: AppStoreLocalizationModel) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions ->
        appStoreVersions.changeLocalization(localization.id, localization.toUpdate())
    }

    override suspend fun screenshotSets(localizationId: String) = read(
        Provider::appStoreVersions,
    ) { appStoreVersions ->
        appStoreVersions.fetchScreenshotSets(localizationId).map {
            it.toModel()
        }
    }

    override suspend fun deleteScreenshotSet(id: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.deleteScreenshotSet(id) }

    override suspend fun deleteScreenshot(id: String) = write(
        Provider::appStoreVersions,
    ) { appStoreVersions -> appStoreVersions.deleteScreenshot(id) }

    override suspend fun appInformation(appId: String) = read(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.fetchAppInfo(appId).toModel() }

    override suspend fun updateApp(id: String, contentRightsDeclaration: String?, primaryLocale: String?) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.updateApp(id, contentRightsDeclaration, primaryLocale) }

    override suspend fun updateCategories(appInfoId: String, categories: AppCategorySelection) = write(
        Provider::appMetadata,
    ) { appMetadata ->
        appMetadata.updateAppInfoCategory(
            appInfoId,
            categories.primaryId,
            categories.primarySubcategoryId,
            categories.secondaryId,
            categories.secondarySubcategoryId,
        )
    }

    override suspend fun categories() = read(Provider::appMetadata) { appMetadata ->
        appMetadata.fetchAppCategories().map {
            AppCategoryModel(it.id, it.subcategoryIds)
        }
    }

    override suspend fun appInfoLocalizations(appInfoId: String) = read(
        Provider::appMetadata,
    ) { appMetadata ->
        appMetadata.fetchAppInfoLocalizations(appInfoId).map {
            it.toModel()
        }
    }

    override suspend fun createAppInfoLocalization(appInfoId: String, locale: String, name: String, subtitle: String?) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.createAppInfoLocalization(appInfoId, locale, name, subtitle).toModel() }

    override suspend fun updateAppInfoLocalization(id: String, name: String, subtitle: String?) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.updateAppInfoLocalization(id, name, subtitle).toModel() }

    override suspend fun updatePrivacy(id: String, policyUrl: String?, choicesUrl: String?, policyText: String?) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.changeAppInfoLocalizationPrivacy(id, privacyUpdate(policyUrl, choicesUrl, policyText)).toModel() }

    override suspend fun deleteAppInfoLocalization(id: String) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.deleteAppInfoLocalization(id) }

    override suspend fun updateAgeRating(rating: AgeRatingDeclarationModel) = write(
        Provider::appMetadata,
    ) { appMetadata -> appMetadata.updateAgeRating(rating) }

    override suspend fun accessibilityDeclarations(appId: String) = read(
        Provider::accessibilityDeclarations,
    ) { accessibilityDeclarations ->
        accessibilityDeclarations.fetchAccessibilityDeclarations(appId, 20).map {
            it.toModel()
        }
    }

    override suspend fun createAccessibilityDeclaration(appId: String, deviceFamily: String) = write(
        Provider::accessibilityDeclarations,
    ) { accessibilityDeclarations ->
        accessibilityDeclarations
            .createAccessibilityDeclaration(
                appId,
                requireOneOf("deviceFamily", deviceFamily, accessibilityDeviceFamilies),
            ).toModel()
    }

    override suspend fun updateAccessibilityDeclaration(declaration: AccessibilityDeclarationModel, publishes: Boolean) = write(
        Provider::accessibilityDeclarations,
    ) { accessibilityDeclarations ->
        accessibilityDeclarations.updateAccessibilityDeclaration(
            declaration.id,
            publishes,
            declaration.supportsAudioDescriptions,
            declaration.supportsCaptions,
            declaration.supportsDarkInterface,
            declaration.supportsDifferentiateWithoutColor,
            declaration.supportsLargerText,
            declaration.supportsReducedMotion,
            declaration.supportsSufficientContrast,
            declaration.supportsVoiceControl,
            declaration.supportsVoiceover,
        )
        Unit
    }

    override suspend fun deleteAccessibilityDeclaration(id: String) = write(
        Provider::accessibilityDeclarations,
    ) { accessibilityDeclarations -> accessibilityDeclarations.deleteAccessibilityDeclaration(id) }

    // AppStoreReviews
    override suspend fun customerReviews(
        appId: String,
        sort: String,
        rating: Int?,
        limit: Int,
        pageToken: String?,
    ) = read(Provider::reviews) { reviews ->
        reviews.fetchCustomerReviewsPage(appId, sort, listOfNotNull(rating?.toString()), limit.toUInt(), pageToken).let { page ->
            Page(page.reviews.map { it.toModel(appId) }, page.nextToken)
        }
    }

    override suspend fun replyToReview(reviewId: String, body: String) = write(
        Provider::reviews,
    ) { reviews -> reviews.replyToReview(reviewId, body).toModel() }

    override suspend fun deleteReviewResponse(responseId: String) = write(
        Provider::reviews,
    ) { reviews -> reviews.deleteReviewResponse(responseId) }

    override suspend fun reviewSubmissions(appId: String) = read(Provider::reviews) { reviews ->
        reviews.fetchReviewSubmissions(appId).map { it.toModel() }.sortedByDescending {
            it.submittedDate
                ?: Instant.DISTANT_PAST
        }
    }

    override suspend fun submitReviewSubmission(id: String) = write(Provider::reviews) { reviews -> reviews.submitReviewSubmission(id) }

    override suspend fun discardReviewSubmission(id: String) = write(Provider::reviews) { reviews -> reviews.discardReviewSubmission(id) }

    // AppStoreTestFlight
    override suspend fun builds(
        appId: String,
        limit: Int,
    ) = read(Provider::builds) { builds -> builds.fetchBuilds(appId, limit.toUInt()).map { it.toModel() } }

    override suspend fun buildsPage(
        appId: String,
        platform: String?,
        processingStates: List<String>,
        limit: Int,
        pageToken: String?,
    ) = read(
        Provider::builds,
    ) { builds ->
        builds.fetchBuildsPage(appId, platform, processingStates, limit.toUInt(), pageToken).let { page ->
            Page(
                page.builds.map {
                    it.toModel()
                },
                page.nextToken,
            )
        }
    }

    override suspend fun buildDetail(buildId: String) = read(Provider::builds) { builds -> builds.fetchBuildDetail(buildId).toModel() }

    override suspend fun expireBuild(buildId: String) = write(Provider::builds) { builds -> builds.expireBuild(buildId) }

    override suspend fun submitBuildForBetaReview(buildId: String) = write(
        Provider::builds,
    ) { builds -> builds.submitBuildForBetaReview(buildId) }

    override suspend fun buildsOfGroup(groupId: String) = read(Provider::builds) { builds ->
        builds.fetchBuildsForGroup(groupId, 200u).map {
            it.toModel()
        }
    }

    override suspend fun addBuildToGroups(buildId: String, groupIds: List<String>) = write(
        Provider::builds,
    ) { builds -> builds.addBuildToGroups(buildId, groupIds) }

    override suspend fun removeBuildFromGroup(buildId: String, groupId: String) = write(
        Provider::builds,
    ) { builds -> builds.removeBuildFromGroup(buildId, groupId) }

    override suspend fun buildLocalizations(buildId: String) = read(
        Provider::betaBuildLocalizations,
    ) { betaBuildLocalizations ->
        betaBuildLocalizations.fetchBetaBuildLocalizations(buildId, 50u).map {
            it.toModel()
        }
    }

    override suspend fun createBuildLocalization(buildId: String, locale: String, whatsNew: String) = write(
        Provider::betaBuildLocalizations,
    ) { betaBuildLocalizations -> betaBuildLocalizations.createBetaBuildLocalization(buildId, locale, whatsNew).toModel() }

    override suspend fun updateBuildLocalization(id: String, whatsNew: String) = write(
        Provider::betaBuildLocalizations,
    ) { betaBuildLocalizations -> betaBuildLocalizations.updateBetaBuildLocalization(id, whatsNew).toModel() }

    override suspend fun betaGroups(appId: String) = read(Provider::betaGroups) { betaGroups ->
        betaGroups.fetchBetaGroups(appId, 50u).map {
            it.toModel()
        }
    }

    override suspend fun createBetaGroup(appId: String, group: NewBetaGroup) = write(
        Provider::betaGroups,
    ) { betaGroups ->
        betaGroups
            .createBetaGroup(
                appId,
                group.name,
                group.isInternal,
                group.isPublicLinkEnabled,
                group.hasAccessToAllBuilds,
            ).toModel()
    }

    override suspend fun updateBetaGroup(id: String, change: BetaGroupChange) = write(
        Provider::betaGroups,
    ) { betaGroups ->
        betaGroups
            .updateBetaGroup(
                id,
                change.name,
                change.isPublicLinkEnabled,
                change.publicLinkLimit,
                change.isFeedbackEnabled,
            ).toModel()
    }

    override suspend fun deleteBetaGroup(id: String) = write(Provider::betaGroups) { betaGroups -> betaGroups.deleteBetaGroup(id) }

    override suspend fun testerCount(groupId: String) = read(
        Provider::betaGroups,
    ) { betaGroups -> betaGroups.fetchTesterCount(groupId).toInt() }

    override suspend fun testers(groupId: String) = read(
        Provider::betaGroups,
    ) { betaGroups ->
        betaGroups.fetchBetaTesters(groupId, 200u).map {
            it.toModel()
        }
    }

    override suspend fun addTester(groupId: String, email: String, firstName: String?, lastName: String?) = write(
        Provider::betaGroups,
    ) { betaGroups -> betaGroups.addBetaTester(groupId, email, firstName, lastName).toModel() }

    override suspend fun removeTester(groupId: String, testerId: String) = write(
        Provider::betaGroups,
    ) { betaGroups -> betaGroups.removeBetaTester(groupId, testerId) }

    override suspend fun resendInvite(testerId: String, appId: String) = write(
        Provider::betaGroups,
    ) { betaGroups -> betaGroups.resendInvite(testerId, appId) }

    override suspend fun betaReviewContact(appId: String) = read(
        Provider::betaAppReviewDetail,
    ) { betaAppReviewDetail -> betaAppReviewDetail.fetchBetaAppReviewDetail(appId).toModel() }

    override suspend fun updateBetaReviewContact(contact: ReviewContactModel) = write(
        Provider::betaAppReviewDetail,
    ) { betaAppReviewDetail ->
        betaAppReviewDetail.updateBetaAppReviewDetail(
            contact.id,
            contact.firstName,
            contact.lastName,
            contact.email,
            contact.phone,
            contact.demoAccountName,
            contact.demoAccountPassword,
            contact.isDemoAccountRequired,
            contact.notes,
        )
        Unit
    }

    override suspend fun betaAppLocalizations(appId: String) = read(
        Provider::betaAppLocalizations,
    ) { betaAppLocalizations ->
        betaAppLocalizations.fetchBetaAppLocalizations(appId, 50u).map {
            it.toModel()
        }
    }

    override suspend fun createBetaAppLocalization(appId: String, locale: String, feedbackEmail: String?, description: String?) = write(
        Provider::betaAppLocalizations,
    ) { betaAppLocalizations -> betaAppLocalizations.createBetaAppLocalization(appId, locale, feedbackEmail, description).toModel() }

    override suspend fun updateBetaAppLocalization(id: String, feedbackEmail: String?, description: String?) = write(
        Provider::betaAppLocalizations,
    ) { betaAppLocalizations -> betaAppLocalizations.updateBetaAppLocalization(id, feedbackEmail, description).toModel() }

    override suspend fun crashLog(feedbackId: String) = read(
        Provider::betaFeedback,
    ) { betaFeedback -> betaFeedback.fetchCrashLog(feedbackId) }

    // AppStoreTeam
    override suspend fun users() = read(Provider::users) { users -> users.fetchUsers().map { it.toModel() } }

    override suspend fun teamMembers() = read(Provider::users) { users -> users.fetchTeamMembers().map { it.toModel() } }

    override suspend fun inviteUser(invite: UserInvite) = write(
        Provider::users,
    ) { users ->
        users.inviteUser(
            invite.email,
            invite.firstName,
            invite.lastName,
            invite.roles,
            invite.allAppsVisible,
            invite.provisioningAllowed,
        )
    }

    override suspend fun updateUser(id: String, roles: List<String>, allAppsVisible: Boolean, provisioningAllowed: Boolean) = write(
        Provider::users,
    ) { users -> users.updateUser(id, roles, allAppsVisible, provisioningAllowed) }

    override suspend fun deleteUser(id: String, isPending: Boolean) = write(Provider::users) { users -> users.deleteUser(id, isPending) }

    override suspend fun userVisibleApps(id: String) = read(Provider::users) { users -> users.fetchUserVisibleApps(id) }

    override suspend fun updateUserVisibleApps(id: String, appIds: List<String>) = write(
        Provider::users,
    ) { users -> users.updateUserVisibleApps(id, appIds) }

    // AppStoreProvisioning
    override suspend fun certificates() = read(
        Provider::certificates,
    ) { certificates -> certificates.fetchCertificates().map { it.toModel() } }

    override suspend fun certificateContent(id: String) = read(
        Provider::certificates,
    ) { certificates -> certificates.fetchCertificateContent(id) }

    override suspend fun createCertificate(request: NewCertificate) = write(
        Provider::certificates,
    ) { certificates ->
        certificates
            .createCertificate(
                request.csrContent,
                request.certificateType,
                request.passTypeId,
                request.merchantId,
            ).let {
                SignedFile(it.toModel(), it.certificateContent)
            }
    }

    override suspend fun revokeCertificate(id: String) = write(
        Provider::certificates,
    ) { certificates -> certificates.revokeCertificate(id) }

    override suspend fun bundleIds() = read(Provider::bundleIds) { bundleIds -> bundleIds.fetchBundleIds().map { it.toModel() } }

    override suspend fun createBundleId(identifier: String, name: String, platform: String) = write(
        Provider::bundleIds,
    ) { bundleIds -> bundleIds.createBundleId(identifier, name, requireOneOf("platform", platform, bundleIdPlatforms)).toModel() }

    override suspend fun updateBundleId(id: String, name: String) = write(
        Provider::bundleIds,
    ) { bundleIds -> bundleIds.updateBundleId(id, name) }

    override suspend fun deleteBundleId(id: String) = write(Provider::bundleIds) { bundleIds -> bundleIds.deleteBundleId(id) }

    override suspend fun capabilitiesOf(bundleId: String) = read(
        Provider::bundleIds,
    ) { bundleIds ->
        bundleIds.fetchBundleIdCapabilities(bundleId).map {
            BundleCapabilityModel(it.id, it.capabilityType)
        }
    }

    override suspend fun enableCapability(bundleId: String, capabilityType: String) = write(
        Provider::bundleIds,
    ) { bundleIds ->
        bundleIds.enableCapability(bundleId, capabilityType).let {
            BundleCapabilityModel(it.id, it.capabilityType)
        }
    }

    override suspend fun disableCapability(capabilityId: String) = write(
        Provider::bundleIds,
    ) { bundleIds -> bundleIds.disableCapability(capabilityId) }

    override suspend fun devices() = read(Provider::devices) { devices -> devices.fetchDevices().map { it.toModel() } }

    override suspend fun createDevice(name: String, platform: String, udid: String) = write(
        Provider::devices,
    ) { devices -> devices.createDevice(name, requireOneOf("platform", platform, bundleIdPlatforms), udid).toModel() }

    override suspend fun updateDevice(id: String, name: String?, status: String?) = write(
        Provider::devices,
    ) { devices -> devices.updateDevice(id, name, status) }

    override suspend fun profiles() = read(Provider::profiles) { profiles -> profiles.fetchProfiles().map { it.toModel() } }

    override suspend fun profileContent(id: String) = read(Provider::profiles) { profiles -> profiles.fetchProfileContent(id) }

    override suspend fun createProfile(request: NewProfile) = write(
        Provider::profiles,
    ) { profiles ->
        profiles
            .createProfile(
                request.name,
                request.profileType,
                request.bundleIdId,
                request.certificateIds,
                request.deviceIds,
            ).let {
                SignedFile(it.toModel(), it.profileContent)
            }
    }

    override suspend fun deleteProfile(id: String) = write(Provider::profiles) { profiles -> profiles.deleteProfile(id) }

    // AppStoreAnalytics
    override suspend fun createReportRequest(
        appId: String,
        accessType: String,
    ) = write(Provider::analytics) { analytics -> analytics.createAnalyticsReportRequest(appId, accessType) }

    override suspend fun reportRequests(appId: String, accessType: String?, pageToken: String?) = read(
        Provider::analytics,
    ) { analytics ->
        analytics.fetchAnalyticsReportRequestsPage(appId, accessType, 50u, pageToken).let {
            Page(it.requests, it.nextToken)
        }
    }

    override suspend fun reports(requestId: String, category: String?, pageToken: String?) = read(
        Provider::analytics,
    ) { analytics ->
        analytics.fetchAnalyticsReportsPage(requestId, category, 50u, pageToken).let {
            Page(it.reports, it.nextToken)
        }
    }

    override suspend fun reportInstances(reportId: String, granularity: String?, pageToken: String?) = read(
        Provider::analytics,
    ) { analytics ->
        analytics.fetchAnalyticsReportInstancesPage(reportId, granularity, 50u, pageToken).let {
            Page(it.instances, it.nextToken)
        }
    }

    override suspend fun reportSegments(instanceId: String, pageToken: String?) = read(
        Provider::analytics,
    ) { analytics ->
        analytics.fetchAnalyticsReportSegmentsPage(instanceId, 50u, pageToken).let {
            Page(it.segments, it.nextToken)
        }
    }

    override suspend fun downloadSegment(url: String, maxBytes: Long) = read(
        Provider::analytics,
    ) { analytics -> analytics.downloadAnalyticsSegment(url, maxBytes.toULong()) }

    // AppStoreWebhooks
    override suspend fun webhooks(appId: String) = read(Provider::webhooks) { webhooks -> webhooks.fetchWebhooks(appId) }

    override suspend fun webhook(id: String) = read(Provider::webhooks) { webhooks -> webhooks.fetchWebhook(id) }

    override suspend fun createWebhook(webhook: WebhookCreate) = write(Provider::webhooks) { webhooks -> webhooks.createWebhook(webhook) }

    override suspend fun updateWebhook(id: String, change: WebhookUpdate) = write(
        Provider::webhooks,
    ) { webhooks -> webhooks.updateWebhook(id, change) }

    override suspend fun deleteWebhook(id: String) = write(Provider::webhooks) { webhooks -> webhooks.deleteWebhook(id) }

    override suspend fun pingWebhook(id: String) = write(Provider::webhooks) { webhooks -> webhooks.pingWebhook(id) }

    override suspend fun webhookDeliveries(id: String, createdSince: Instant, limit: Int) = read(
        Provider::webhooks,
    ) { webhooks -> webhooks.fetchWebhookDeliveries(id, createdSince.toCoreDate(), limit.toUInt()) }

    override suspend fun redeliver(deliveryId: String) = write(
        Provider::webhooks,
    ) { webhooks -> webhooks.redeliverWebhookDelivery(deliveryId) }

    override suspend fun buildUpload(id: String) = read(Provider::webhooks) { webhooks -> webhooks.fetchBuildUpload(id) }

    override suspend fun serverNotificationUrls(appId: String) = read(
        Provider::webhooks,
    ) { webhooks -> webhooks.fetchServerNotificationUrls(appId) }

    override suspend fun updateServerNotificationUrls(appId: String, change: AppServerNotificationUrlsUpdate) = write(
        Provider::webhooks,
    ) { webhooks -> webhooks.updateServerNotificationUrls(appId, change) }

    // AppStoreOfferCodes
    override suspend fun subscriptionGroups(appId: String) = read(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.fetchSubscriptionGroups(appId).map { it.toModel() } }

    override suspend fun offerCodes(subscriptionId: String) = read(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.fetchOfferCodes(subscriptionId).map { it.toModel() } }

    override suspend fun createFreeOfferCode(offer: NewFreeOffer) = write(Provider::offerCodes) { offerCodes ->
        offerCodes
            .createFreeOfferCode(
                offer.subscriptionId,
                offer.name,
                offer.customerEligibilities.map { it.toCore() },
                offer.introEligibility.toCore(),
                offer.duration.toCore(),
            ).toModel()
    }

    override suspend fun deactivateOfferCode(offerCodeId: String) = write(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.deactivateOfferCode(offerCodeId).toModel() }

    override suspend fun oneTimeUseBatches(offerCodeId: String) = read(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.fetchOneTimeUseBatches(offerCodeId).map { it.toModel() } }

    override suspend fun createOneTimeUseBatch(
        offerCodeId: String,
        count: Int,
        expirationDate: LocalDate,
        environment: OfferCodeEnvironment,
    ) = write(Provider::offerCodes) { offerCodes ->
        offerCodes.createOneTimeUseBatch(offerCodeId, count.toUInt(), expirationDate.toString(), environment.toCore()).toModel()
    }

    override suspend fun oneTimeUseCodeValues(batchId: String) = read(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.fetchOneTimeUseCodeValues(batchId) }

    override suspend fun deactivateOneTimeUseBatch(batchId: String) = write(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.deactivateOneTimeUseBatch(batchId).toModel() }

    override suspend fun customCodes(offerCodeId: String) = read(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.fetchCustomCodes(offerCodeId).map { it.toModel() } }

    override suspend fun createCustomCode(offerCodeId: String, code: String, redemptionLimit: Int, expirationDate: LocalDate?) =
        write(Provider::offerCodes) { offerCodes ->
            offerCodes.createCustomCode(offerCodeId, code, redemptionLimit.toUInt(), expirationDate?.toString()).toModel()
        }

    override suspend fun deactivateCustomCode(customCodeId: String) = write(
        Provider::offerCodes,
    ) { offerCodes -> offerCodes.deactivateCustomCode(customCodeId).toModel() }

    override suspend fun feedback(kind: BetaFeedbackKind, appId: String, limit: Int) = read(Provider::betaFeedback) { feedback ->
        val count = limit.coerceAtLeast(1).toUInt()
        when (kind) {
            BetaFeedbackKind.CRASH -> feedback.fetchCrashFeedback(appId, count).map { it.toModel(kind) }
            BetaFeedbackKind.SCREENSHOT -> feedback.fetchScreenshotFeedback(appId, count).map { it.toModel() }
        }
    }

    override suspend fun deleteFeedback(feedback: BetaFeedbackModel) = write(Provider::betaFeedback) {
        when (feedback.kind) {
            BetaFeedbackKind.CRASH -> it.deleteCrashFeedback(feedback.id)
            BetaFeedbackKind.SCREENSHOT -> it.deleteScreenshotFeedback(feedback.id)
        }
    }
}

private val accessibilityDeviceFamilies = setOf("IPHONE", "IPAD", "APPLE_TV", "APPLE_WATCH", "MAC", "VISION")
private val bundleIdPlatforms = setOf("IOS", "MAC_OS", "UNIVERSAL", "SERVICES")

private fun requireOneOf(field: String, value: String, allowed: Set<String>): String =
    if (value in allowed) value else throw AppError.Validation(field, "Unknown $field")

/** A new record only gets the fields that were filled in. */
private fun String?.orAbsent(): String? = this?.ifBlank { null }
