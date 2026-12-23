package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AccessibilityDeclarationInfo
import io.github.r1b2ns.stackcore.AccessibilityDeclarations
import io.github.r1b2ns.stackcore.AgeRatingDeclarationInfo
import io.github.r1b2ns.stackcore.Analytics
import io.github.r1b2ns.stackcore.AnalyticsReportData
import io.github.r1b2ns.stackcore.AnalyticsReportInstancesPage
import io.github.r1b2ns.stackcore.AnalyticsReportRequest
import io.github.r1b2ns.stackcore.AnalyticsReportRequestsPage
import io.github.r1b2ns.stackcore.AnalyticsReportSegmentsPage
import io.github.r1b2ns.stackcore.AnalyticsReportsPage
import io.github.r1b2ns.stackcore.AppCategoryInfo
import io.github.r1b2ns.stackcore.AppInfoDetails
import io.github.r1b2ns.stackcore.AppInfoLocalizationInfo
import io.github.r1b2ns.stackcore.AppInfoLocalizationPrivacyUpdate
import io.github.r1b2ns.stackcore.AppMetadata
import io.github.r1b2ns.stackcore.NoHandle

@Suppress("TooManyFunctions")
internal class AscMetadata(private val team: FakeStore<AscState>) : AppMetadata(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchIconUrl(appId: String): String? = team.use { iconUrls[appId] }

    override suspend fun fetchAppInfo(appId: String): AppInfoDetails =
        team.use { appInfos[appId] } ?: throw FakeErrors.notFound("App info for $appId")

    override suspend fun fetchAppCategories(): List<AppCategoryInfo> = team.use { categories.toList() }

    override suspend fun fetchAppInfoLocalizations(appInfoId: String): List<AppInfoLocalizationInfo> =
        team.use {
            appInfos.values
                .firstOrNull { it.appInfoId == appInfoId }
                ?.localizations
                .orEmpty()
        }

    override suspend fun createAppInfoLocalization(
        appInfoId: String,
        locale: String,
        name: String,
        subtitle: String?,
    ): AppInfoLocalizationInfo {
        val created = AppInfoLocalizationInfo(fakeId("ail"), locale, name, subtitle, null, null, null)
        changeInfo("App info $appInfoId", { it.appInfoId == appInfoId }) { it.copy(localizations = it.localizations + created) }
        return created
    }

    override suspend fun deleteAppInfoLocalization(id: String) = team.use {
        appInfos.replaceAll { _, info -> info.copy(localizations = info.localizations.filterNot { it.id == id }) }
    }

    override suspend fun updateAppInfoLocalization(id: String, name: String, subtitle: String?): AppInfoLocalizationInfo =
        changeText(id) { it.copy(name = name, subtitle = subtitle) }

    override suspend fun updateAppInfoLocalizationPrivacy(
        id: String,
        privacyPolicyUrl: String?,
        privacyChoicesUrl: String?,
        privacyPolicyText: String?,
    ): AppInfoLocalizationInfo = changeText(id) {
        it.copy(privacyPolicyUrl = privacyPolicyUrl, privacyChoicesUrl = privacyChoicesUrl, privacyPolicyText = privacyPolicyText)
    }

    override suspend fun changeAppInfoLocalizationPrivacy(id: String, update: AppInfoLocalizationPrivacyUpdate): AppInfoLocalizationInfo {
        listOf(update.privacyPolicyUrl, update.privacyChoicesUrl).forEach(::requireAddress)
        return changeText(id) {
            it.copy(
                privacyPolicyUrl = update.privacyPolicyUrl.on(it.privacyPolicyUrl),
                privacyChoicesUrl = update.privacyChoicesUrl.on(it.privacyChoicesUrl),
                privacyPolicyText = update.privacyPolicyText.on(it.privacyPolicyText),
            )
        }
    }

    override suspend fun updateAppInfoCategory(
        appInfoId: String,
        primaryCategoryId: String?,
        subcategoryOneId: String?,
        secondaryCategoryId: String?,
        secondarySubcategoryOneId: String?,
    ) = changeInfo("App info $appInfoId", { it.appInfoId == appInfoId }) {
        it.copy(
            primaryCategoryId = primaryCategoryId,
            primarySubcategoryOneId = subcategoryOneId,
            secondaryCategoryId = secondaryCategoryId,
            secondarySubcategoryOneId = secondarySubcategoryOneId,
        )
    }

    override suspend fun updateApp(id: String, contentRightsDeclaration: String?, primaryLocale: String?) =
        changeInfo("App $id", { it.appId == id }) {
            it.copy(
                contentRightsDeclaration = contentRightsDeclaration ?: it.contentRightsDeclaration,
                primaryLocale = primaryLocale ?: it.primaryLocale,
            )
        }

    override suspend fun updateAgeRating(
        id: String,
        alcoholTobacco: String,
        contests: String,
        gamblingSimulated: String,
        gunsOrOtherWeapons: String,
        medicalInformation: String,
        profanity: String,
        sexualContentGraphic: String,
        sexualContentOrNudity: String,
        horrorOrFear: String,
        matureOrSuggestive: String,
        violenceCartoon: String,
        violenceRealistic: String,
        violenceGraphic: String,
        isAdvertising: Boolean,
        isGambling: Boolean,
        isUnrestrictedWebAccess: Boolean,
        isUserGeneratedContent: Boolean,
        ageRatingOverride: String,
    ) {
        val rating = AgeRatingDeclarationInfo(
            id = id,
            alcoholTobaccoOrDrugUseOrReferences = alcoholTobacco,
            contests = contests,
            gamblingSimulated = gamblingSimulated,
            gunsOrOtherWeapons = gunsOrOtherWeapons,
            medicalOrTreatmentInformation = medicalInformation,
            profanityOrCrudeHumor = profanity,
            sexualContentGraphicAndNudity = sexualContentGraphic,
            sexualContentOrNudity = sexualContentOrNudity,
            horrorOrFearThemes = horrorOrFear,
            matureOrSuggestiveThemes = matureOrSuggestive,
            violenceCartoonOrFantasy = violenceCartoon,
            violenceRealistic = violenceRealistic,
            violenceRealisticProlongedGraphicOrSadistic = violenceGraphic,
            isAdvertising = isAdvertising,
            isGambling = isGambling,
            isUnrestrictedWebAccess = isUnrestrictedWebAccess,
            isUserGeneratedContent = isUserGeneratedContent,
            ageRatingOverrideV2 = ageRatingOverride,
        )
        changeInfo("Age rating declaration $id", { it.ageRatingDeclarationId == id }) { it.copy(ageRating = rating) }
    }

    private fun changeInfo(what: String, matches: (AppInfoDetails) -> Boolean, change: (AppInfoDetails) -> AppInfoDetails) = team.use {
        val (app, info) = appInfos.entries.firstOrNull { matches(it.value) } ?: throw FakeErrors.notFound(what)
        appInfos[app] = change(info)
    }

    private fun changeText(id: String, change: (AppInfoLocalizationInfo) -> AppInfoLocalizationInfo): AppInfoLocalizationInfo {
        val matches = { info: AppInfoDetails -> info.localizations.any { it.id == id } }
        changeInfo("App info localization $id", matches) { info ->
            info.copy(localizations = info.localizations.map { if (it.id == id) change(it) else it })
        }
        return team.use { appInfos.values.firstNotNullOf { info -> info.localizations.firstOrNull { it.id == id } } }
    }
}

internal class AscAccessibility(private val team: FakeStore<AscState>) : AccessibilityDeclarations(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchAccessibilityDeclarations(appId: String, limit: Long): List<AccessibilityDeclarationInfo> =
        team.use { accessibility.of(appId).take(limit.toInt()) }

    override suspend fun createAccessibilityDeclaration(appId: String, deviceFamily: String): AccessibilityDeclarationInfo = team.use {
        AccessibilityDeclarationInfo(
            id = fakeId("a11y"),
            deviceFamily = deviceFamily,
            state = "DRAFT",
            supportsAudioDescriptions = false,
            supportsCaptions = false,
            supportsDarkInterface = false,
            supportsDifferentiateWithoutColor = false,
            supportsLargerText = false,
            supportsReducedMotion = false,
            supportsSufficientContrast = false,
            supportsVoiceControl = false,
            supportsVoiceover = false,
        ).also { accessibility.append(appId, it) }
    }

    override suspend fun updateAccessibilityDeclaration(
        id: String,
        publish: Boolean,
        supportsAudioDescriptions: Boolean,
        supportsCaptions: Boolean,
        supportsDarkInterface: Boolean,
        supportsDifferentiateWithoutColor: Boolean,
        supportsLargerText: Boolean,
        supportsReducedMotion: Boolean,
        supportsSufficientContrast: Boolean,
        supportsVoiceControl: Boolean,
        supportsVoiceover: Boolean,
    ): AccessibilityDeclarationInfo = team.use {
        accessibility.change("Accessibility declaration $id", { it.id == id }) {
            it.copy(
                state = if (publish) "PUBLISHED" else "DRAFT",
                supportsAudioDescriptions = supportsAudioDescriptions,
                supportsCaptions = supportsCaptions,
                supportsDarkInterface = supportsDarkInterface,
                supportsDifferentiateWithoutColor = supportsDifferentiateWithoutColor,
                supportsLargerText = supportsLargerText,
                supportsReducedMotion = supportsReducedMotion,
                supportsSufficientContrast = supportsSufficientContrast,
                supportsVoiceControl = supportsVoiceControl,
                supportsVoiceover = supportsVoiceover,
            )
        }
    }

    override suspend fun deleteAccessibilityDeclaration(id: String) = team.use { accessibility.removeAll { it.id == id } }
}

internal class AscReports(private val team: FakeStore<AscState>) : Analytics(NoHandle) {
    override fun close() = Unit

    override suspend fun createAnalyticsReportRequest(appId: String, accessType: String): AnalyticsReportRequest =
        team.use { addReportRequest(app(appId), accessType) }

    override suspend fun fetchAnalyticsReportRequestsPage(
        appId: String,
        filterAccessType: String?,
        limit: UInt,
        pageToken: String?,
    ): AnalyticsReportRequestsPage {
        val all = team.use { reportRequests.of(appId) }.filter { filterAccessType == null || it.accessType == filterAccessType }
        val (page, next) = all.page(limit, pageToken)
        return AnalyticsReportRequestsPage(page, next)
    }

    override suspend fun fetchAnalyticsReportsPage(
        requestId: String,
        filterCategory: String?,
        limit: UInt,
        pageToken: String?,
    ): AnalyticsReportsPage {
        val all = team.use { reports.of(requestId) }.filter { filterCategory == null || it.category == filterCategory }
        val (page, next) = all.page(limit, pageToken)
        return AnalyticsReportsPage(page, next)
    }

    override suspend fun fetchAnalyticsReportInstancesPage(
        reportId: String,
        filterGranularity: String?,
        limit: UInt,
        pageToken: String?,
    ): AnalyticsReportInstancesPage {
        val all = team.use { reportInstances.of(reportId) }.filter { filterGranularity == null || it.granularity == filterGranularity }
        val (page, next) = all.page(limit, pageToken)
        return AnalyticsReportInstancesPage(page, next)
    }

    override suspend fun fetchAnalyticsReportSegmentsPage(instanceId: String, limit: UInt, pageToken: String?): AnalyticsReportSegmentsPage {
        val (page, next) = team.use { reportSegments.of(instanceId) }.page(limit, pageToken)
        return AnalyticsReportSegmentsPage(page, next)
    }

    override suspend fun downloadAnalyticsSegment(url: String, maxBytes: ULong): AnalyticsReportData {
        val source = team.use { segmentSources[url] } ?: throw FakeErrors.notFound("Analytics segment")
        return source.data()
    }
}
