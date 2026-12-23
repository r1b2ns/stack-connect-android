package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.BetaAppLocalizationInfo
import io.github.r1b2ns.stackcore.BetaAppLocalizations
import io.github.r1b2ns.stackcore.BetaAppReviewDetail
import io.github.r1b2ns.stackcore.BetaAppReviewDetailInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizationInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizations
import io.github.r1b2ns.stackcore.BetaFeedback
import io.github.r1b2ns.stackcore.BetaFeedbackInfo
import io.github.r1b2ns.stackcore.BetaGroupInfo
import io.github.r1b2ns.stackcore.BetaGroups
import io.github.r1b2ns.stackcore.BetaScreenshotFeedbackInfo
import io.github.r1b2ns.stackcore.BetaTesterInfo
import io.github.r1b2ns.stackcore.BuildDetailInfo
import io.github.r1b2ns.stackcore.BuildInfo
import io.github.r1b2ns.stackcore.Builds
import io.github.r1b2ns.stackcore.BuildsPage
import io.github.r1b2ns.stackcore.NoHandle

private const val EXPIRED = "EXPIRED"

private fun List<BuildInfo>.newestFirst() = sortedByDescending { it.uploadedDate }

@Suppress("TooManyFunctions")
internal class AscBuilds(private val team: FakeStore<AscState>) : Builds(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBuilds(appId: String, limit: UInt): List<BuildInfo> =
        team.use { builds.of(appId).newestFirst().take(limit.toInt()) }

    override suspend fun fetchBuildsPage(
        appId: String,
        platform: String?,
        processingStates: List<String>,
        limit: UInt,
        pageToken: String?,
    ): BuildsPage {
        val all = team.use { builds.of(appId) }.newestFirst().filter {
            (platform == null || it.platform == platform) && (processingStates.isEmpty() || it.processingState in processingStates)
        }
        val (page, next) = all.page(limit, pageToken)
        return BuildsPage(page, next)
    }

    override suspend fun fetchBuildsForGroup(groupId: String, limit: UInt): List<BuildInfo> =
        team.use {
            groupBuildIds
                .of(groupId)
                .mapNotNull(::build)
                .newestFirst()
                .take(limit.toInt())
        }

    override suspend fun fetchBuildDetail(buildId: String): BuildDetailInfo = team.use {
        val build = build(buildId) ?: throw FakeErrors.notFound("Build $buildId")
        val groups = betaGroups.of(build.appId).filter { buildId in groupBuildIds.of(it.id) }
        BuildDetailInfo(build, groups, buildLocalizations.of(buildId))
    }

    override suspend fun fetchCurrentBuild(versionId: String): BuildInfo? = team.use { versionBuilds[versionId]?.let(::build) }

    override suspend fun attachBuild(versionId: String, buildId: String) = team.use {
        build(buildId) ?: throw FakeErrors.notFound("Build $buildId")
        versionBuilds[versionId] = buildId
    }

    override suspend fun addBuildToGroups(buildId: String, groupIds: List<String>) = team.use<Unit> {
        changeBuild(buildId) { build ->
            val isFirst = build.externalBuildState == null || build.externalBuildState == "READY_FOR_BETA_SUBMISSION"
            if (isFirst) build.copy(externalBuildState = "IN_BETA_TESTING") else build
        }
        groupIds.forEach { groupBuildIds[it] = (groupBuildIds.of(it) + buildId).distinct() }
    }

    override suspend fun removeBuildFromGroup(buildId: String, groupId: String) = team.use {
        groupBuildIds[groupId] = groupBuildIds.of(groupId) - buildId
    }

    override suspend fun expireBuild(buildId: String) = team.use<Unit> {
        changeBuild(buildId) {
            it.copy(expired = true, expirationDate = team.now.iso, externalBuildState = EXPIRED, internalBuildState = EXPIRED)
        }
    }

    override suspend fun submitBuildForBetaReview(buildId: String) = team.use<Unit> {
        changeBuild(buildId) {
            it.copy(
                betaReviewState = "WAITING_FOR_REVIEW",
                externalBuildState = "WAITING_FOR_BETA_REVIEW",
                submittedDate = team.now.iso,
            )
        }
    }
}

@Suppress("TooManyFunctions")
internal class AscGroups(private val team: FakeStore<AscState>) : BetaGroups(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBetaGroups(appId: String, limit: UInt): List<BetaGroupInfo> =
        team.use { betaGroups.of(appId).take(limit.toInt()) }

    override suspend fun fetchBetaTesters(groupId: String, limit: UInt): List<BetaTesterInfo> =
        team.use { groupTesters.of(groupId).take(limit.toInt()) }

    override suspend fun fetchTesterCount(groupId: String): UInt = team.use { groupTesters.of(groupId).size.toUInt() }

    override suspend fun createBetaGroup(
        appId: String,
        name: String,
        isInternal: Boolean,
        publicLinkEnabled: Boolean,
        hasAccessToAllBuilds: Boolean,
    ): BetaGroupInfo = team.use {
        BetaGroupInfo(
            id = fakeId("group"),
            appId = appId,
            name = name,
            createdDate = team.now.iso,
            isInternalGroup = isInternal,
            hasAccessToAllBuilds = hasAccessToAllBuilds,
            publicLinkEnabled = publicLinkEnabled,
            publicLink = if (publicLinkEnabled) newLink() else null,
            feedbackEnabled = true,
        ).also { betaGroups.append(appId, it) }
    }

    /** The limit of the link is accepted and not shown anywhere, as on iOS. */
    override suspend fun updateBetaGroup(
        groupId: String,
        name: String?,
        publicLinkEnabled: Boolean?,
        publicLinkLimit: Int?,
        feedbackEnabled: Boolean?,
    ): BetaGroupInfo = team.use {
        betaGroups.change("Beta group $groupId", { it.id == groupId }) { group ->
            group.copy(
                name = name ?: group.name,
                publicLinkEnabled = publicLinkEnabled ?: group.publicLinkEnabled,
                publicLink = group.publicLink ?: if (publicLinkEnabled == true) newLink() else null,
                feedbackEnabled = feedbackEnabled ?: group.feedbackEnabled,
            )
        }
    }

    private fun newLink() = publicLink(fakeId("link"))

    override suspend fun deleteBetaGroup(groupId: String) = team.use<Unit> {
        betaGroups.removeAll { it.id == groupId }
        groupTesters.remove(groupId)
        groupBuildIds.remove(groupId)
    }

    override suspend fun addBetaTester(groupId: String, email: String, firstName: String?, lastName: String?): BetaTesterInfo = team.use {
        betaGroups.keyOf { it.id == groupId } ?: throw FakeErrors.notFound("Beta group $groupId")
        BetaTesterInfo(fakeId("tester"), firstName, lastName, email, "EMAIL", "INVITED").also { groupTesters.append(groupId, it) }
    }

    override suspend fun removeBetaTester(groupId: String, testerId: String) = team.use {
        groupTesters[groupId] = groupTesters.of(groupId).filterNot { it.id == testerId }
    }

    override suspend fun resendInvite(testerId: String, appId: String) = Unit
}

internal class AscBuildTexts(private val team: FakeStore<AscState>) : BetaBuildLocalizations(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBetaBuildLocalizations(buildId: String, limit: UInt): List<BetaBuildLocalizationInfo> =
        team.use { buildLocalizations.of(buildId).take(limit.toInt()) }

    override suspend fun createBetaBuildLocalization(buildId: String, locale: String, whatsNew: String): BetaBuildLocalizationInfo =
        team.use { BetaBuildLocalizationInfo(fakeId("bbl"), locale, whatsNew).also { buildLocalizations.append(buildId, it) } }

    override suspend fun updateBetaBuildLocalization(id: String, whatsNew: String): BetaBuildLocalizationInfo = team.use {
        buildLocalizations.change("Beta build localization $id", { it.id == id }) { it.copy(whatsNew = whatsNew) }
    }
}

internal class AscBetaAppTexts(private val team: FakeStore<AscState>) : BetaAppLocalizations(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBetaAppLocalizations(appId: String, limit: UInt): List<BetaAppLocalizationInfo> =
        team.use { betaAppLocalizations.of(appId).take(limit.toInt()) }

    override suspend fun createBetaAppLocalization(
        appId: String,
        locale: String,
        feedbackEmail: String?,
        description: String?,
    ): BetaAppLocalizationInfo = team.use {
        BetaAppLocalizationInfo(fakeId("bal"), locale, feedbackEmail, description).also { betaAppLocalizations.append(appId, it) }
    }

    override suspend fun updateBetaAppLocalization(id: String, feedbackEmail: String?, description: String?): BetaAppLocalizationInfo =
        team.use {
            betaAppLocalizations.change("Beta app localization $id", { it.id == id }) {
                it.copy(feedbackEmail = feedbackEmail ?: it.feedbackEmail, description = description ?: it.description)
            }
        }
}

internal class AscBetaReviewDetail(private val team: FakeStore<AscState>) : BetaAppReviewDetail(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBetaAppReviewDetail(appId: String): BetaAppReviewDetailInfo =
        team.use { betaReviewDetails[appId] } ?: throw FakeErrors.notFound("Beta app review detail for $appId")

    override suspend fun updateBetaAppReviewDetail(
        detailId: String,
        contactFirstName: String?,
        contactLastName: String?,
        contactEmail: String?,
        contactPhone: String?,
        demoAccountName: String?,
        demoAccountPassword: String?,
        isDemoAccountRequired: Boolean?,
        notes: String?,
    ): BetaAppReviewDetailInfo = team.use {
        val (app, detail) = betaReviewDetails.entries.firstOrNull { it.value.id == detailId }
            ?: throw FakeErrors.notFound("Beta app review detail $detailId")
        val changed = detail.copy(
            contactFirstName = contactFirstName ?: detail.contactFirstName,
            contactLastName = contactLastName ?: detail.contactLastName,
            contactEmail = contactEmail ?: detail.contactEmail,
            contactPhone = contactPhone ?: detail.contactPhone,
            demoAccountName = demoAccountName ?: detail.demoAccountName,
            demoAccountPassword = demoAccountPassword ?: detail.demoAccountPassword,
            isDemoAccountRequired = isDemoAccountRequired ?: detail.isDemoAccountRequired,
            notes = notes ?: detail.notes,
        )
        changed.also { betaReviewDetails[app] = it }
    }
}

internal class AscFeedback(private val team: FakeStore<AscState>) : BetaFeedback(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchCrashFeedback(appId: String, limit: UInt): List<BetaFeedbackInfo> =
        team.use { crashes.of(appId).sortedByDescending { it.createdDate }.take(limit.toInt()) }

    override suspend fun fetchScreenshotFeedback(appId: String, limit: UInt): List<BetaScreenshotFeedbackInfo> =
        team.use { screenshots.of(appId).sortedByDescending { it.feedback.createdDate }.take(limit.toInt()) }

    override suspend fun fetchCrashLog(submissionId: String): String? = team.use {
        crashes.find { it.id == submissionId } ?: throw FakeErrors.notFound("Crash feedback $submissionId")
        crashLogs[submissionId]
    }

    override suspend fun deleteCrashFeedback(submissionId: String) = team.use<Unit> {
        crashes.find { it.id == submissionId } ?: throw FakeErrors.notFound("Crash feedback $submissionId")
        crashes.removeAll { it.id == submissionId }
        crashLogs.remove(submissionId)
    }

    override suspend fun deleteScreenshotFeedback(submissionId: String) = team.use {
        screenshots.find { it.feedback.id == submissionId } ?: throw FakeErrors.notFound("Screenshot feedback $submissionId")
        screenshots.removeAll { it.feedback.id == submissionId }
    }
}
