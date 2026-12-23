package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.WebhookCreate
import io.github.r1b2ns.stackcore.WebhookEventType
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.providers.appstore.AppCategorySelection
import one.zerosixteen.stackconnect.core.providers.appstore.BetaGroupChange
import one.zerosixteen.stackconnect.core.providers.appstore.NewBetaGroup
import one.zerosixteen.stackconnect.core.providers.appstore.NewCertificate
import one.zerosixteen.stackconnect.core.providers.appstore.NewProfile
import one.zerosixteen.stackconnect.core.providers.appstore.UserInvite
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class FakeAppStoreConnectTest {
    private val demo = FakeConnections()
    private val trailhead = "6479201101"
    private val ledger = "6479201102"
    private val orbit = "6479201105"

    @Test
    fun eachTeamHasItsApps() = runTest {
        val apps = demo
            .appStore()
            .apps(FakeAccountIds.APP_STORE)
            .value
            .map { it.name }
        assertTrue(apps.containsAll(listOf("Trailhead", "Ledger Pocket", "Mosaic Notes", "Lumen", "Orbit Focus")), "$apps")

        val personal = demo.appStore(FakeAccountIds.PERSONAL_APP_STORE).apps(FakeAccountIds.PERSONAL_APP_STORE).value
        assertEquals(setOf("Tide Tables", "Pocket Haiku"), personal.map { it.name }.toSet())
    }

    @Test
    fun aKeyTypedInTheDemoOpensAnEmptyTeam() = runTest {
        val connection = demo.factory.appStore(AppleCredentials("new-issuer", "KEY", "PEM"))
        assertTrue(connection.apps("new").value.isEmpty())
        assertTrue(connection.categories().value.isNotEmpty())
    }

    @Test
    fun anAppleIdSessionOpensThePersonalTeamWithoutReports() = runTest {
        val connections = FakeConnections(FakeDataMode(isEnabled = true, seedsAppleIdSession = true))
        val connection = connections.appStore(FakeAccountIds.PERSONAL_APP_STORE)

        val app = connection.apps(FakeAccountIds.PERSONAL_APP_STORE).value.first()

        assertEquals("Tide Tables", app.name)
        assertNotNull(connection.reportRequests(app.id).errorOrNull())
    }

    @Test
    fun versionsCoverEveryStateAndAgreeWithTheSeeds() = runTest {
        val connection = demo.appStore()
        val seeded = demo.catalog.appStoreApps(FakeAccountIds.APP_STORE)

        val states = seeded.flatMap { app ->
            val versions = connection.versions(app.app.id).value
            assertEquals(app.versions.map { it.version.id }.toSet(), versions.map { it.id }.toSet())
            versions.mapNotNull { it.appStoreState }
        }

        val expected = setOf(
            AppStoreState.READY_FOR_SALE,
            AppStoreState.IN_REVIEW,
            AppStoreState.WAITING_FOR_REVIEW,
            AppStoreState.PENDING_DEVELOPER_RELEASE,
            AppStoreState.REJECTED,
            AppStoreState.PREPARE_FOR_SUBMISSION,
        )
        assertTrue(states.containsAll(expected))
    }

    @Test
    fun phasedReleasesAreUnderWayAndCanBePaused() = runTest {
        val live = demo
            .appStore()
            .versions(trailhead)
            .value
            .first { it.versionString == "4.2.0" }
        val phased = assertNotNull(demo.appStore().phasedRelease(live.id).value)
        assertEquals(PhasedReleaseStatus.ACTIVE to 3, phased.state to phased.currentDayNumber)

        demo.appStore().updatePhasedRelease(phased.id, PhasedReleaseStatus.PAUSED).value
        assertEquals(
            PhasedReleaseStatus.PAUSED,
            demo
                .appStore()
                .phasedRelease(live.id)
                .value
                ?.state,
        )
        demo.appStore().deletePhasedRelease(phased.id).value
        assertNull(demo.appStore().phasedRelease(live.id).value)
        assertEquals(
            1,
            demo
                .appStore()
                .createPhasedRelease(live.id, PhasedReleaseStatus.ACTIVE)
                .value.currentDayNumber,
        )
    }

    @Test
    fun aNewVersionStartsWithTheTextsOfThePreviousOne() = runTest {
        val connection = demo.appStore()
        val live = connection.versions(trailhead).value.first { it.versionString == "4.2.0" }
        val created = connection.createVersion(trailhead, AppPlatform.IOS, "9.0").value

        val texts = connection.localizations(created.id).value
        assertEquals(
            connection
                .localizations(live.id)
                .value
                .map { it.locale }
                .toSet(),
            texts.map { it.locale }.toSet(),
        )
        assertTrue(texts.all { it.whatsNew == null && !it.description.isNullOrEmpty() })
        connection.updateLocalization(texts.first().copy(whatsNew = "Better maps")).value
        assertEquals(
            "Better maps",
            connection
                .localizations(created.id)
                .value
                .first()
                .whatsNew,
        )
        assertNotNull(connection.reviewContact(created.id).value)
    }

    @Test
    fun aVersionGetsItsReviewDetailsOnce() = runTest {
        val connection = demo.appStore()
        val created = connection.createVersion(trailhead, AppPlatform.TV_OS, "1.0").value
        assertNull(connection.reviewContact(created.id).value)
        val contact = ReviewContactModel("", firstName = "Dana", lastName = "", isDemoAccountRequired = false)
        val saved = connection.createReviewContact(created.id, contact).value
        assertEquals("Dana" to null, saved.firstName to saved.lastName)
        assertEquals(saved, connection.reviewContact(created.id).value)
        assertEquals(409, assertIs<AppError.Server>(connection.createReviewContact(created.id, contact).errorOrNull()).status)
    }

    @Test
    fun theDateOfAScheduledReleaseIsReadBack() = runTest {
        val connection = demo.appStore()
        val scheduled = connection.versions(orbit).value.first { it.releaseType == "SCHEDULED" }
        assertNotNull(scheduled.earliestReleaseDate)
        val date = Instant.parse("2027-02-01T15:00:00Z")
        connection.updateVersion(scheduled.id, earliestReleaseDate = date).value
        val changed = connection.versions(orbit).value.first { it.id == scheduled.id }
        assertEquals(date, changed.earliestReleaseDate)
    }

    @Test
    fun anAddressIsRemovedAndTheOtherTextsStay() = runTest {
        val connection = demo.appStore()
        val version = connection.versions(trailhead).value.first()
        val text = connection.localizations(version.id).value.first()
        connection.updateLocalization(AppStoreLocalizationModel(text.id, supportUrl = "")).value
        assertEquals(text.copy(supportUrl = null), connection.localizations(version.id).value.first())

        val information = connection.appInformation(trailhead).value
        val privacy = information.localizations.first { it.privacyPolicyUrl != null }
        assertEquals(privacy.copy(privacyPolicyUrl = null), connection.updatePrivacy(privacy.id, "", null, null).value)
    }

    @Test
    fun aVersionIsSentToReviewAndReleased() = runTest {
        val connection = demo.appStore()
        val live = connection.versions(trailhead).value.first { it.versionString == "4.2.0" }
        val created = connection.createVersion(trailhead, AppPlatform.IOS, "9.0").value
        val build = connection.builds(trailhead).value.first()
        connection.attachBuild(created.id, build.id).value
        assertEquals(build.id, connection.currentBuild(created.id).value?.id)
        connection.updateVersion(created.id, copyright = "© Northwind").value

        connection.submitForReview(trailhead, created.id).value
        assertEquals(
            AppStoreState.WAITING_FOR_REVIEW,
            connection
                .versions(trailhead)
                .value
                .first { it.id == created.id }
                .appStoreState,
        )
        assertEquals(
            created.id,
            connection
                .reviewSubmissions(trailhead)
                .value
                .first()
                .versionId,
        )
        connection.cancelReview(trailhead).value
        assertEquals(
            AppStoreState.DEVELOPER_REJECTED,
            connection
                .versions(trailhead)
                .value
                .first { it.id == created.id }
                .appStoreState,
        )

        connection.releaseVersion(created.id).value
        val after = connection.versions(trailhead).value.associate { it.id to it.appStoreState }
        assertEquals(AppStoreState.READY_FOR_SALE, after[created.id])
        assertEquals(AppStoreState.REPLACED_WITH_NEW_VERSION, after[live.id])

        connection.deleteVersion(created.id).value
        assertEquals(404, connection.deleteVersion(created.id).status)
    }

    @Test
    fun cancellingWithNothingInReviewIsRefusedInApplesWords() = runTest {
        val connection = demo.appStore(FakeAccountIds.PERSONAL_APP_STORE)
        val app = connection.apps("personal").value.first()
        assertEquals(409, connection.cancelReview(app.id).status)
    }

    @Test
    fun aReplyIsThereOnTheNextRead() = runTest {
        val unanswered = demo
            .appStore()
            .customerReviews(ledger)
            .value.items
            .first { it.responseBody == null }
        demo.appStore().replyToReview(unanswered.id, "Thanks for the feedback!").value

        val answered = demo
            .appStore()
            .customerReviews(ledger)
            .value.items
            .first { it.id == unanswered.id }
        assertEquals("Thanks for the feedback!", answered.responseBody)

        demo.appStore().deleteReviewResponse(assertNotNull(answered.responseId)).value
        assertNull(
            demo
                .appStore()
                .customerReviews(ledger)
                .value.items
                .first { it.id == unanswered.id }
                .responseBody,
        )
    }

    @Test
    fun reviewsComeInPagesSortedAndFiltered() = runTest {
        val connection = demo.appStore()
        val all = connection.customerReviews(trailhead).value.items
        val first = connection.customerReviews(trailhead, limit = 2).value
        val second = connection.customerReviews(trailhead, limit = 2, pageToken = first.nextPageToken).value

        assertEquals(all.take(4), first.items + second.items)
        assertEquals(all.sortedByDescending { it.createdDate }, all)
        assertTrue(
            connection
                .customerReviews(trailhead, rating = 1)
                .value.items
                .all { it.rating == 1 },
        )
        val ratings = connection
            .customerReviews(trailhead, sort = "rating")
            .value.items
            .map { it.rating }
        assertEquals(ratings.sorted(), ratings)
    }

    @Test
    fun feedbackHasDevicesAndLogsAndCanBeDeleted() = runTest {
        val connection = demo.appStore()
        val crashes = connection.feedback(BetaFeedbackKind.CRASH, trailhead, 50).value
        assertTrue(crashes.size > 2)
        assertTrue(crashes.all { it.buildNumber != null && it.deviceModel != null })
        assertContains(assertNotNull(connection.crashLog(crashes.first().id).value), "Exception Type:")

        val screenshots = connection.feedback(BetaFeedbackKind.SCREENSHOT, trailhead, 50).value
        assertEquals(3, screenshots.first().screenshots.size)
        connection.deleteFeedback(screenshots.first()).value
        assertEquals(screenshots.drop(1), demo.appStore().feedback(BetaFeedbackKind.SCREENSHOT, trailhead, 50).value)
    }

    @Test
    fun testersGroupsAndBuildsWorkTogether() = runTest {
        val connection = demo.appStore()
        assertEquals(listOf(true, false, false), connection.betaGroups(trailhead).value.map { it.isInternalGroup })
        val group = connection.createBetaGroup(trailhead, NewBetaGroup("Trail crew", isInternal = false)).value
        connection.updateBetaGroup(group.id, BetaGroupChange(name = "Trail team", isPublicLinkEnabled = true)).value.let {
            assertEquals("Trail team", it.name)
            assertNotNull(it.publicLink)
        }

        val tester = connection.addTester(group.id, "new@mail.example", "New", "Tester").value
        assertEquals(1, connection.testerCount(group.id).value)
        connection.resendInvite(tester.id, trailhead).value
        connection.removeTester(group.id, tester.id).value
        assertTrue(connection.testers(group.id).value.isEmpty())

        val build = connection.builds(trailhead).value.first { it.processingState == "VALID" && !it.isExpired }
        connection.addBuildToGroups(build.id, listOf(group.id)).value
        assertContains(
            connection
                .buildDetail(build.id)
                .value.betaGroups
                .map { it.id },
            group.id,
        )
        assertEquals(listOf(build.id), connection.buildsOfGroup(group.id).value.map { it.id })
        connection.removeBuildFromGroup(build.id, group.id).value
        connection.submitBuildForBetaReview(build.id).value
        assertEquals(
            "WAITING_FOR_BETA_REVIEW",
            connection
                .buildDetail(build.id)
                .value.build.externalBuildState,
        )
        connection.expireBuild(build.id).value
        assertTrue(
            connection
                .buildDetail(build.id)
                .value.build.isExpired,
        )

        connection.deleteBetaGroup(group.id).value
        assertFalse(connection.betaGroups(trailhead).value.any { it.id == group.id })
    }

    @Test
    fun textsForTestersAreSaved() = runTest {
        val connection = demo.appStore()
        val build = connection.builds(trailhead).value.first()
        val notes = connection.createBuildLocalization(build.id, "fr-FR", "Quoi de neuf").value
        assertEquals("Nouveau", connection.updateBuildLocalization(notes.id, "Nouveau").value.whatsNew)
        assertContains(connection.buildLocalizations(build.id).value.map { it.locale }, "fr-FR")

        val text = connection.betaAppLocalizations(trailhead).value.single()
        assertEquals("New", connection.updateBetaAppLocalization(text.id, null, "New").value.description)
        connection.createBetaAppLocalization(trailhead, "pt-BR", "beta@example.com", null).value
        val contact = connection.betaReviewContact(trailhead).value
        connection.updateBetaReviewContact(contact.copy(notes = "Changed")).value
        assertEquals("Changed", connection.betaReviewContact(trailhead).value.notes)
    }

    @Test
    fun buildsComeInPages() = runTest {
        val connection = demo.appStore()
        val first = connection.buildsPage(trailhead, limit = 10).value
        assertTrue(first.hasNextPage)
        val valid = connection.buildsPage(trailhead, processingStates = listOf("PROCESSING")).value
        assertTrue(valid.items.isNotEmpty() && valid.items.all { it.processingState == "PROCESSING" })
    }

    @Test
    fun theInformationOfAnAppCanBeEdited() = runTest {
        val connection = demo.appStore()
        val info = connection.appInformation(trailhead).value
        connection.updateCategories(info.id, AppCategorySelection("SPORTS")).value
        connection.updateApp(trailhead, primaryLocale = "pt-BR").value
        val added = connection.createAppInfoLocalization(info.id, "it", "Trailhead", null).value
        connection.updateAppInfoLocalization(added.id, "Sentieri", "Mappe").value
        connection.updatePrivacy(added.id, "https://trailhead.example/it", null, null).value
        connection.updateAgeRating(assertNotNull(info.ageRating).copy(contests = "FREQUENT_OR_INTENSE")).value

        val after = connection.appInformation(trailhead).value
        assertEquals("SPORTS" to "pt-BR", after.primaryCategoryId to after.primaryLocale)
        assertEquals("FREQUENT_OR_INTENSE", after.ageRating?.contests)
        val text = after.localizations.first { it.id == added.id }
        assertEquals("Sentieri" to "https://trailhead.example/it", text.name to text.privacyPolicyUrl)
        connection.deleteAppInfoLocalization(added.id).value
        assertEquals(info.localizations, connection.appInfoLocalizations(info.id).value)
    }

    @Test
    fun screenshotsAndAccessibilityCanBeEdited() = runTest {
        val connection = demo.appStore()
        val version = connection.versions(trailhead).value.first()
        val text = connection.localizations(version.id).value.first()
        val set = connection.screenshotSets(text.id).value.first()
        connection.deleteScreenshot(set.screenshots.first().id).value
        assertEquals(
            set.screenshots.drop(1),
            connection
                .screenshotSets(text.id)
                .value
                .first()
                .screenshots,
        )
        connection.deleteScreenshotSet(set.id).value
        assertFalse(connection.screenshotSets(text.id).value.any { it.id == set.id })

        val declaration = connection.createAccessibilityDeclaration(trailhead, "APPLE_WATCH").value
        connection.updateAccessibilityDeclaration(declaration.copy(supportsVoiceover = true), publishes = true).value
        val saved = connection.accessibilityDeclarations(trailhead).value.first { it.id == declaration.id }
        assertEquals("PUBLISHED" to true, saved.state to saved.supportsVoiceover)
        connection.deleteAccessibilityDeclaration(declaration.id).value
        assertFalse(connection.accessibilityDeclarations(trailhead).value.any { it.id == declaration.id })
    }

    @Test
    fun peopleAreInvitedChangedAndRemoved() = runTest {
        val connection = demo.appStore()
        val before = connection.users().value
        val invite = UserInvite("new@northwind.example", "New", "Person", listOf("DEVELOPER"), allAppsVisible = false, false)
        connection.inviteUser(invite).value
        assertEquals(409, connection.inviteUser(invite.copy(email = "NEW@northwind.example")).status)

        val invited = connection.users().value.single { it !in before }
        assertTrue(invited.isPending)
        assertEquals(demo.clock.now + 30.days, invited.expirationDate)
        connection.updateUser(invited.id, listOf("MARKETING"), allAppsVisible = false, provisioningAllowed = false).value
        connection.updateUserVisibleApps(invited.id, listOf(trailhead)).value
        assertEquals(listOf(trailhead), connection.userVisibleApps(invited.id).value)
        assertEquals(
            listOf("MARKETING"),
            connection
                .users()
                .value
                .first { it.id == invited.id }
                .roles,
        )
        connection.deleteUser(invited.id, isPending = true).value
        assertEquals(before, connection.users().value)
        assertTrue(connection.teamMembers().value.isNotEmpty())
    }

    @Test
    fun signingAssetsAgreeWithTheSeedsAndCanBeManaged() = runTest {
        val connection = demo.appStore()
        val seeded = demo.catalog.signingAssets.first { it.accountId == FakeAccountIds.APP_STORE }
        assertEquals(seeded.certificates.map { it.id }, connection.certificates().value.map { it.id })

        val certificate = connection.createCertificate(NewCertificate("csr", "DISTRIBUTION")).value
        assertNotNull(certificate.content)
        assertEquals(certificate.content, connection.certificateContent(certificate.item.id).value)

        val bundle = connection.createBundleId("com.northwind.new", "New", "IOS").value
        assertEquals(409, connection.createBundleId("com.northwind.new", "Again", "IOS").status)
        connection.updateBundleId(bundle.id, "Renamed").value
        val capability = connection.enableCapability(bundle.id, "PUSH_NOTIFICATIONS").value
        connection.enableCapability(bundle.id, "PUSH_NOTIFICATIONS").value
        assertEquals(listOf(capability), connection.capabilitiesOf(bundle.id).value)
        connection.disableCapability(capability.id).value
        assertTrue(connection.capabilitiesOf(bundle.id).value.isEmpty())

        val device = connection.createDevice("Test phone", "IOS", "00008150-0011223344556677").value
        assertEquals(409, connection.createDevice("Same", "IOS", "00008150-0011223344556677").status)
        connection.updateDevice(device.id, status = "DISABLED").value
        assertEquals(
            "DISABLED",
            connection
                .devices()
                .value
                .first { it.id == device.id }
                .status,
        )

        val request = NewProfile("New store", "IOS_APP_STORE", bundle.id, listOf(certificate.item.id), emptyList())
        val profile = connection.createProfile(request).value
        assertEquals("com.northwind.new", profile.item.bundleId)
        assertEquals(profile.content, connection.profileContent(profile.item.id).value)
        connection.deleteProfile(profile.item.id).value
        connection.deleteBundleId(bundle.id).value
        connection.revokeCertificate(certificate.item.id).value
        assertFalse(connection.certificates().value.any { it.id == certificate.item.id })
    }

    @Test
    fun reportsCanBeRequestedAndDownloaded() = runTest {
        val connection = demo.appStore()
        val request = connection.createReportRequest(trailhead, "ONE_TIME_SNAPSHOT").value
        assertEquals(listOf(request), connection.reportRequests(trailhead, "ONE_TIME_SNAPSHOT").value.items)
        val downloads = connection
            .reports(request.id, category = "COMMERCE")
            .value.items
            .first { it.name == "App Store Downloads" }
        val instance = connection
            .reportInstances(downloads.id, granularity = "WEEKLY")
            .value.items
            .first()
        val segment = connection
            .reportSegments(instance.id)
            .value.items
            .single()

        val data = connection.downloadSegment(segment.url, 1_000_000).value

        assertEquals(24, data.rows.size)
        assertTrue(data.rows.all { it.size == data.headers.size && it[1] == "Trailhead" })
        assertEquals(data, connection.downloadSegment(segment.url, 1_000_000).value)
    }

    @Test
    fun webhooksFollowTheRulesOfApple() = runTest {
        val connection = demo.appStore()
        val events = listOf(WebhookEventType.BuildUploadStateUpdated)
        val create = WebhookCreate(trailhead, "StackConnect", "https://hooks.example/1", "secret", events, enabled = true)
        val webhook = connection.createWebhook(create).value
        assertNotNull(connection.createWebhook(create.copy(url = "http://hooks.example")).errorOrNull())
        repeat(9) { connection.createWebhook(create).value }
        assertNotNull(connection.createWebhook(create).errorOrNull())

        connection.pingWebhook(webhook.id).value
        val delivery = connection.webhookDeliveries(webhook.id, demo.clock.daysAgo(1.0), 10).value.single()
        assertEquals(true, connection.redeliver(delivery.id).value.redelivery)
        connection.deleteWebhook(webhook.id).value
        assertNotNull(connection.webhook(webhook.id).errorOrNull())
    }

    @Test
    fun ratingsAreTheSeededOnes() = runTest {
        val summary = FakeAppStoreRatings(demo.catalog).summary("com.northwind.trailhead")
        assertTrue(summary.isComplete && summary.storefronts.isNotEmpty())
        assertTrue(FakeAppStoreRatings(demo.catalog).summary("com.example.unknown").storefronts.isEmpty())
    }
}
