package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AccessibilityDeclarationInfo
import io.github.r1b2ns.stackcore.AgeRatingDeclarationInfo
import io.github.r1b2ns.stackcore.AppCategoryInfo
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.AppInfoDetails
import io.github.r1b2ns.stackcore.AppInfoLocalizationInfo
import io.github.r1b2ns.stackcore.AppReviewDetailInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationInfo
import io.github.r1b2ns.stackcore.AppStoreVersionInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizationInfo
import io.github.r1b2ns.stackcore.BuildInfo
import io.github.r1b2ns.stackcore.BundleIdCapabilityInfo
import io.github.r1b2ns.stackcore.BundleIdInfo
import io.github.r1b2ns.stackcore.CertificateInfo
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.DeviceInfo
import io.github.r1b2ns.stackcore.PhasedReleaseInfo
import io.github.r1b2ns.stackcore.ProvisioningProfileInfo
import io.github.r1b2ns.stackcore.ReviewResponse
import io.github.r1b2ns.stackcore.ReviewSubmission
import io.github.r1b2ns.stackcore.ScreenshotInfo
import io.github.r1b2ns.stackcore.ScreenshotSetInfo
import io.github.r1b2ns.stackcore.TeamMemberInfo
import io.github.r1b2ns.stackcore.UserInfo
import one.zerosixteen.stackconnect.core.catalog.AppStoreCategories
import one.zerosixteen.stackconnect.core.fakedata.AscAppSeed
import one.zerosixteen.stackconnect.core.fakedata.AscCatalog
import one.zerosixteen.stackconnect.core.fakedata.AscVersionSeed
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreApp
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreVersion
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.fakeScreenshotUrl
import one.zerosixteen.stackconnect.core.fakedata.fakeSha
import one.zerosixteen.stackconnect.core.fakedata.fakeUuid
import one.zerosixteen.stackconnect.core.fakedata.slug
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import kotlin.io.encoding.Base64

internal const val API_KEY_USER = "StackConnect API Key"

/** A team that starts with nothing: what a key typed in the demo opens. */
internal fun emptyAscState(clock: FakeClock) = AscState("Sandbox", clock).apply { addCategories() }

/** The team of [catalog] in the records of the core, so what a refresh brings agrees with what was seeded. */
internal fun ascState(catalog: AscCatalog) = AscState(catalog.team.name, catalog.clock).apply {
    addCategories()
    addPeople(catalog)
    addDevices(catalog)
    addSigning(catalog)
    catalog.team.apps
        .zip(catalog.apps)
        .forEach { (seed, app) -> addApp(catalog, seed, app) }
}

private fun AscState.addCategories() {
    categories += AppStoreCategories.all.map { AppCategoryInfo(it.id, it.subcategoryIds) }
}

private fun AscState.addPeople(catalog: AscCatalog) = catalog.team.people.forEachIndexed { index, person ->
    val id = "user-${slug(teamName)}-$index"
    users += UserInfo(
        id = id,
        firstName = person.firstName,
        lastName = person.lastName,
        email = person.email,
        roles = person.roles,
        allAppsVisible = person.allAppsVisible,
        provisioningAllowed = person.provisioningAllowed,
        isPending = person.isPending,
        expirationDate = if (person.isPending) clock.daysFromNow(12.0 + index).iso else null,
    )
    if (!person.allAppsVisible) visibleApps[id] = person.visibleAppIds
    if (!person.isPending) members += TeamMemberInfo(id, person.firstName, person.lastName, person.email, person.roles)
}

private fun AscState.addDevices(catalog: AscCatalog) = catalog.team.devices.forEachIndexed { index, device ->
    val seed = "${catalog.team.teamId}-$index"
    val hex = fakeSha(seed).uppercase()
    devices += DeviceInfo(
        id = "device-${slug(teamName)}-$index",
        name = device.name,
        udid = if (device.deviceClass == "MAC") fakeUuid(seed).uppercase() else "00008${hex.take(3)}-${hex.drop(3).take(16)}",
        platform = device.platform,
        deviceClass = device.deviceClass,
        model = device.model,
        status = device.status,
        addedDate = clock.daysAgo(device.addedDaysAgo).iso,
    )
}

/** Certificates and profiles, plus the wildcard identifier with the profile every device is in. */
private fun AscState.addSigning(catalog: AscCatalog) {
    val team = catalog.team
    val assets = catalog.signingAssets()
    certificates += assets.certificates.map { certificate ->
        CertificateInfo(
            id = certificate.id,
            displayName = certificate.displayName,
            name = certificate.name,
            certificateType = certificate.certificateType,
            platform = certificate.platform,
            serialNumber = certificate.serialNumber,
            expirationDate = certificate.expirationDate?.iso,
            isActivated = true,
            certificateContent = fakeDer(certificate.id),
        )
    }
    profiles += assets.profiles.map { profile ->
        ProvisioningProfileInfo(
            id = profile.id,
            name = profile.name,
            profileType = profile.profileType,
            profileState = profile.profileState,
            platform = profile.platform,
            uuid = profile.uuid,
            bundleId = profile.bundleId,
            createdDate = profile.createdDate?.iso,
            expirationDate = profile.expirationDate?.iso,
            profileContent = fakeDer(profile.id),
        )
    }
    val domain = team.apps
        .firstOrNull()
        ?.bundleId
        ?.split(".")
        ?.take(2)
        ?.joinToString(".") ?: "com.example"
    val wildcard = BundleIdInfo("bundle-${slug(teamName)}-wildcard", "$domain.*", "$teamName Wildcard", "UNIVERSAL", team.teamId)
    bundleIds += wildcard
    val id = "profile-${slug(teamName)}-dev"
    profiles += storedProfile(id, "$teamName Team Development", "IOS_APP_DEVELOPMENT", wildcard.identifier, createdDaysAgo = 64.0)
    team.apps.firstOrNull { it.name == "Trailhead" }?.let { app ->
        val adHoc = "profile-${slug(app.name)}-adhoc"
        profiles += storedProfile(adHoc, "${app.name} Ad Hoc (Field Test)", "IOS_APP_ADHOC", app.bundleId, createdDaysAgo = 410.0)
            .copy(profileState = "INVALID")
    }
}

/** A profile lasts a year. */
private fun AscState.storedProfile(id: String, name: String, type: String, bundleId: String, createdDaysAgo: Double) =
    ProvisioningProfileInfo(
        id = id,
        name = name,
        profileType = type,
        profileState = "ACTIVE",
        platform = "IOS",
        uuid = fakeUuid(id),
        bundleId = bundleId,
        createdDate = clock.daysAgo(createdDaysAgo).iso,
        expirationDate = clock.daysFromNow(365 - createdDaysAgo).iso,
        profileContent = fakeDer(id),
    )

private fun AscState.addApp(catalog: AscCatalog, seed: AscAppSeed, app: FakeAppStoreApp) {
    val platform = seed.versions.first().platform
    apps += AppInfo(seed.id, seed.name, seed.bundleId, platform)
    iconUrls[seed.id] = seed.iconUrl
    builds[seed.id] = app.builds.map { it.record(seed.id) }
    seed.versions.zip(app.versions).forEach { (version, model) -> addVersion(catalog, seed, version, model) }
    reviews[seed.id] = app.reviews.map(CustomerReviewModel::record)
    addInformation(seed, platform)
    addIdentifier(seed, platform, catalog.team.teamId)
    addTestFlight(catalog, seed)
    addFeedback(seed, platform)
    addReportRequest(apps.last(), "ONGOING")
    if (apps.size == 1) addSubscriptions(seed.id, seed.name)
}

private fun AscState.addVersion(catalog: AscCatalog, app: AscAppSeed, seed: AscVersionSeed, version: FakeAppStoreVersion) {
    val model = version.version
    versions.append(
        app.id,
        AppStoreVersionInfo(
            id = model.id,
            appId = app.id,
            platform = seed.platform,
            appStoreState = seed.state,
            appVersionState = model.appVersionState,
            versionString = seed.version,
            copyright = model.copyright,
            releaseType = seed.releaseType,
            createdDate = model.createdDate?.iso,
            earliestReleaseDate = model.earliestReleaseDate?.iso,
        ),
    )
    versionBuilds[model.id] = version.build.id
    val notes = "Release candidate for ${app.name} ${seed.version}. Please run through sign-in, sync and the main flows before we submit."
    buildLocalizations[version.build.id] = listOf(BetaBuildLocalizationInfo("bbl-${version.build.id}", "en-US", notes))
    version.phasedRelease?.let { phased ->
        phasedReleases[model.id] = PhasedReleaseInfo(
            id = phased.id,
            state = if (seed.phasedDay != null) "ACTIVE" else "INACTIVE",
            startDate = phased.startDate?.iso,
            totalPauseDuration = 0,
            currentDayNumber = phased.currentDayNumber,
        )
    }
    val isNewest = app.versions.first { it.platform == seed.platform } == seed
    localizations[model.id] = app.texts.mapIndexed { index, (locale, text) ->
        val id = "loc-${model.id}-$locale"
        screenshotSets[id] = screenshotSets(app, seed.platform, id, isPrimary = index == 0)
        AppStoreLocalizationInfo(
            id = id,
            locale = locale,
            description = text.description,
            keywords = text.keywords,
            promotionalText = text.promotionalText,
            supportUrl = "${website(app)}/support",
            marketingUrl = website(app),
            whatsNew = if (isNewest) text.whatsNew else olderNotes[locale] ?: "Bug fixes and performance improvements.",
        )
    }
    addReview(catalog, app, seed, model.id)
}

private fun AscState.addReview(catalog: AscCatalog, app: AscAppSeed, seed: AscVersionSeed, versionId: String) {
    val owner = catalog.team.people.firstOrNull()
    reviewDetails[versionId] = AppReviewDetailInfo(
        id = "ard-$versionId",
        contactFirstName = owner?.firstName,
        contactLastName = owner?.lastName,
        contactEmail = "app-review@${if (catalog.team.apps.size > 2) "northwind" else "mail"}.example",
        contactPhone = CONTACT_PHONE,
        notes = "Sign in with the demo account below. Premium features are unlocked for it. Location permission is only needed for " +
            "live tracking; you can deny it and use the sample routes.",
        demoAccountName = "review@${slug(app.name)}.example",
        demoAccountPassword = "Review-2026!",
        isDemoAccountRequired = true,
    )
    val submitted = seed.submittedDaysAgo ?: return
    val isByKey = submitted < 3
    submissions.append(
        app.id,
        ReviewSubmission(
            id = "sub-$versionId",
            appId = app.id,
            platform = seed.platform,
            submittedDate = clock.daysAgo(submitted).iso,
            state = when (seed.state) {
                "WAITING_FOR_REVIEW", "IN_REVIEW" -> seed.state
                "REJECTED", "METADATA_REJECTED" -> "UNRESOLVED_ISSUES"
                else -> "COMPLETE"
            },
            versionString = seed.version,
            versionId = versionId,
            submittedByName = if (isByKey) API_KEY_USER else owner?.let { "${it.firstName} ${it.lastName}" },
            submittedByEmail = owner?.email.takeUnless { isByKey },
        ),
    )
}

private fun screenshotSets(app: AscAppSeed, platform: String, localizationId: String, isPrimary: Boolean): List<ScreenshotSetInfo> {
    val displays = when (platform) {
        "MAC_OS" -> listOf(Triple("APP_DESKTOP", 2880, 1800))
        "TV_OS" -> listOf(Triple("APP_APPLE_TV", 3840, 2160))
        "VISION_OS" -> listOf(Triple("APP_APPLE_VISION_PRO", 3840, 2160))
        else -> listOfNotNull(Triple("APP_IPHONE_67", 1290, 2796), Triple("APP_IPAD_PRO_3GEN_129", 2048, 2732).takeIf { app.hasIPad })
    }
    val captions = if (isPrimary) app.screenshotCaptions else app.screenshotCaptions.take(2)
    return displays.map { (display, width, height) ->
        val shots = captions.mapIndexed { index, caption ->
            ScreenshotInfo(
                id = "shot-$localizationId-${display.lowercase()}-$index",
                imageUrl = fakeScreenshotUrl(app, caption, width, height),
                fileName = "${slug(app.name)}_${display.lowercase()}_${index + 1}.png",
                fileSize = 900_000 + index * 73_000,
                width = width,
                height = height,
            )
        }
        ScreenshotSetInfo("sset-$localizationId-${display.lowercase()}", display, shots)
    }
}

private fun AscState.addInformation(app: AscAppSeed, platform: String) {
    val slug = slug(app.name)
    appInfos[app.id] = AppInfoDetails(
        appInfoId = "appinfo-$slug",
        appId = app.id,
        sku = app.sku,
        primaryLocale = app.texts.firstOrNull()?.first ?: "en-US",
        contentRightsDeclaration = "DOES_NOT_USE_THIRD_PARTY_CONTENT",
        primaryCategoryId = app.primaryCategory,
        primarySubcategoryOneId = app.primarySubcategory,
        secondaryCategoryId = app.secondaryCategory,
        secondarySubcategoryOneId = null,
        ageRatingDeclarationId = "age-$slug",
        appStoreAgeRating = app.appStoreAgeRating,
        localizations = app.texts.map { (locale, text) ->
            AppInfoLocalizationInfo(
                id = "ail-$slug-$locale",
                locale = locale,
                name = text.name,
                subtitle = text.subtitle,
                privacyPolicyUrl = "${website(app)}/privacy",
                privacyChoicesUrl = "${website(app)}/privacy/choices",
                privacyPolicyText = null,
            )
        },
        ageRating = ageRating("age-$slug", app.ageRatingAnswers),
    )
    val others = app.versions.map { it.platform }.distinct() - platform
    val families = listOfNotNull(family(platform), "IPAD".takeIf { app.hasIPad && platform == "IOS" }) + others.map(::family)
    accessibility[app.id] = families.mapIndexed { index, family ->
        AccessibilityDeclarationInfo(
            id = "a11y-$slug-${family.lowercase()}",
            deviceFamily = family,
            state = if (index == 0) "PUBLISHED" else "DRAFT",
            supportsAudioDescriptions = false,
            supportsCaptions = family != "APPLE_TV",
            supportsDarkInterface = true,
            supportsDifferentiateWithoutColor = true,
            supportsLargerText = family != "APPLE_TV",
            supportsReducedMotion = true,
            supportsSufficientContrast = true,
            supportsVoiceControl = index == 0,
            supportsVoiceover = true,
        )
    }
}

private fun ageRating(id: String, answers: Map<String, String>): AgeRatingDeclarationInfo {
    fun answer(key: String) = answers[key] ?: "NONE"
    return AgeRatingDeclarationInfo(
        id = id,
        alcoholTobaccoOrDrugUseOrReferences = answer("alcoholTobaccoOrDrugUseOrReferences"),
        contests = answer("contests"),
        gamblingSimulated = answer("gamblingSimulated"),
        gunsOrOtherWeapons = answer("gunsOrOtherWeapons"),
        medicalOrTreatmentInformation = answer("medicalOrTreatmentInformation"),
        profanityOrCrudeHumor = answer("profanityOrCrudeHumor"),
        sexualContentGraphicAndNudity = answer("sexualContentGraphicAndNudity"),
        sexualContentOrNudity = answer("sexualContentOrNudity"),
        horrorOrFearThemes = answer("horrorOrFearThemes"),
        matureOrSuggestiveThemes = answer("matureOrSuggestiveThemes"),
        violenceCartoonOrFantasy = answer("violenceCartoonOrFantasy"),
        violenceRealistic = answer("violenceRealistic"),
        violenceRealisticProlongedGraphicOrSadistic = answer("violenceRealisticProlongedGraphicOrSadistic"),
        isAdvertising = false,
        isGambling = false,
        isUnrestrictedWebAccess = false,
        isUserGeneratedContent = false,
        ageRatingOverrideV2 = "NONE",
    )
}

private fun AscState.addIdentifier(app: AscAppSeed, platform: String, teamId: String) {
    val id = "bundle-${slug(app.name)}"
    bundleIds += BundleIdInfo(id, app.bundleId, app.name, if (platform == "MAC_OS") "MAC_OS" else "IOS", teamId)
    capabilities[id] = app.capabilities.map { BundleIdCapabilityInfo("${id}_$it", it) }
}

private fun family(platform: String) = when (platform) {
    "MAC_OS" -> "MAC"
    "TV_OS" -> "APPLE_TV"
    "VISION_OS" -> "VISION"
    else -> "IPHONE"
}

private fun BuildModel.record(app: String) = BuildInfo(
    id = id,
    appId = app,
    version = version,
    uploadedDate = uploadedDate?.iso,
    expired = isExpired,
    processingState = processingState,
    minOsVersion = minOsVersion,
    expirationDate = expirationDate?.iso,
    marketingVersion = marketingVersion,
    platform = platform,
    externalBuildState = externalBuildState,
    internalBuildState = internalBuildState,
    autoNotifyEnabled = autoNotifyEnabled,
    betaReviewState = betaReviewState,
    submittedDate = submittedDate?.iso,
    computedMinMacOsVersion = "14.0".takeIf { platform == "MAC_OS" || platform == "IOS" },
    computedMinVisionOsVersion = "1.0".takeIf { platform == "VISION_OS" || platform == "IOS" },
    buildAudienceType = buildAudienceType,
    usesNonExemptEncryption = usesNonExemptEncryption,
    iconUrl = iconUrl,
)

internal fun CustomerReviewModel.record() = CustomerReview(
    id = id,
    rating = rating,
    title = title,
    body = body,
    reviewerNickname = reviewerNickname,
    createdDate = createdDate?.iso,
    territory = territory,
    response = responseId?.let { ReviewResponse(it, responseBody, responseState, responseDate?.iso) },
)

internal fun website(app: AscAppSeed) = "https://${slug(app.name)}.northwind.example"

internal const val CONTACT_PHONE = "+1 415 555 0142"

/** The file of a certificate or a profile. It says what it is. */
internal fun fakeDer(seed: String): String = Base64.encode("FAKE-DATA-$seed-NOT-A-REAL-CERTIFICATE".encodeToByteArray())

internal fun certificateName(type: String, team: String): String = when (type) {
    "DISTRIBUTION", "IOS_DISTRIBUTION" -> "Apple Distribution: $team"
    "DEVELOPMENT", "IOS_DEVELOPMENT" -> "Apple Development: $team"
    "DEVELOPER_ID_APPLICATION" -> "Developer ID Application: $team"
    "MAC_INSTALLER_DISTRIBUTION" -> "3rd Party Mac Developer Installer: $team"
    "MAC_APP_DISTRIBUTION" -> "3rd Party Mac Developer Application: $team"
    else -> "${type.lowercase().split("_").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }}: $team"
}

private val olderNotes = mapOf(
    "pt-BR" to "Correções de bugs e melhorias de desempenho.",
    "de-DE" to "Fehlerbehebungen und Leistungsverbesserungen.",
    "fr-FR" to "Corrections de bugs et améliorations des performances.",
    "es-ES" to "Corrección de errores y mejoras de rendimiento.",
    "ja" to "バグ修正とパフォーマンスの改善。",
)
