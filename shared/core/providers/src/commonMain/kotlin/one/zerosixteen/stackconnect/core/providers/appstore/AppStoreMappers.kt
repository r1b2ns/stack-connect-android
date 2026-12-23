package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AccessibilityDeclarationInfo
import io.github.r1b2ns.stackcore.AgeRatingDeclarationInfo
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.AppInfoDetails
import io.github.r1b2ns.stackcore.AppInfoLocalizationInfo
import io.github.r1b2ns.stackcore.AppInfoLocalizationPrivacyUpdate
import io.github.r1b2ns.stackcore.AppMetadata
import io.github.r1b2ns.stackcore.AppReviewDetailInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationInfo
import io.github.r1b2ns.stackcore.AppStoreLocalizationUpdate
import io.github.r1b2ns.stackcore.AppStoreVersionInfo
import io.github.r1b2ns.stackcore.AttributeChange
import io.github.r1b2ns.stackcore.BetaAppLocalizationInfo
import io.github.r1b2ns.stackcore.BetaAppReviewDetailInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizationInfo
import io.github.r1b2ns.stackcore.BetaFeedbackInfo
import io.github.r1b2ns.stackcore.BetaGroupInfo
import io.github.r1b2ns.stackcore.BetaScreenshotFeedbackInfo
import io.github.r1b2ns.stackcore.BetaTesterInfo
import io.github.r1b2ns.stackcore.BuildDetailInfo
import io.github.r1b2ns.stackcore.BuildInfo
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
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BetaAppLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaBuildLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.BetaFeedbackScreenshotModel
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewResponseModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.model.ScreenshotModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.TeamMemberModel
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.withResponse
import one.zerosixteen.stackconnect.core.providers.parseCoreDate

internal fun AppStoreVersionInfo.toModel() = AppStoreVersionModel(
    id = id,
    platform = platform?.let(AppPlatform::fromRaw),
    appStoreState = appStoreState?.let(AppStoreState::fromRaw),
    appVersionState = appVersionState,
    versionString = versionString,
    copyright = copyright,
    releaseType = releaseType,
    earliestReleaseDate = parseCoreDate(earliestReleaseDate),
    createdDate = parseCoreDate(createdDate),
    appId = appId,
)

internal fun BuildInfo.toModel() = BuildModel(
    id = id,
    version = version,
    marketingVersion = marketingVersion,
    processingState = processingState,
    uploadedDate = parseCoreDate(uploadedDate),
    iconUrl = iconUrl,
    platform = platform,
    externalBuildState = externalBuildState,
    betaReviewState = betaReviewState,
    submittedDate = parseCoreDate(submittedDate),
    expirationDate = parseCoreDate(expirationDate),
    isExpired = expired ?: false,
    minOsVersion = minOsVersion,
    computedMinMacOsVersion = computedMinMacOsVersion,
    computedMinVisionOsVersion = computedMinVisionOsVersion,
    buildAudienceType = buildAudienceType,
    usesNonExemptEncryption = usesNonExemptEncryption,
    internalBuildState = internalBuildState,
    autoNotifyEnabled = autoNotifyEnabled,
)

internal fun PhasedReleaseInfo.toModel() = PhasedReleaseModel(
    id = id,
    state = state?.let(PhasedReleaseStatus::fromRaw),
    startDate = parseCoreDate(startDate),
    totalPauseDuration = totalPauseDuration,
    currentDayNumber = currentDayNumber,
)

internal fun CertificateInfo.toModel() = CertificateModel(
    id = id,
    displayName = displayName,
    name = name,
    certificateType = certificateType,
    platform = platform,
    serialNumber = serialNumber,
    expirationDate = parseCoreDate(expirationDate),
    isActivated = isActivated,
)

internal fun ProvisioningProfileInfo.toModel() = ProvisioningProfileModel(
    id = id,
    name = name,
    profileType = profileType,
    profileState = profileState,
    platform = platform,
    uuid = uuid,
    bundleId = bundleId,
    createdDate = parseCoreDate(createdDate),
    expirationDate = parseCoreDate(expirationDate),
)

internal fun DeviceInfo.toModel() = DeviceModel(
    id = id,
    name = name,
    udid = udid,
    platform = platform,
    deviceClass = deviceClass,
    model = model,
    status = status,
    addedDate = parseCoreDate(addedDate),
)

internal fun BundleIdInfo.toModel() = BundleIdentifierModel(
    id = id,
    identifier = identifier,
    name = name,
    platform = platform,
    seedId = seedId,
)

internal fun UserInfo.toModel() = UserModel(
    id = id,
    firstName = firstName,
    lastName = lastName,
    email = email,
    roles = roles,
    allAppsVisible = allAppsVisible,
    provisioningAllowed = provisioningAllowed,
    isPending = isPending,
    expirationDate = parseCoreDate(expirationDate),
)

internal fun TeamMemberInfo.toModel() = TeamMemberModel(
    id = id,
    firstName = firstName,
    lastName = lastName,
    username = username,
    roles = roles,
)

internal fun BetaTesterInfo.toModel() = BetaTesterModel(
    id = id,
    firstName = firstName,
    lastName = lastName,
    email = email,
    inviteType = inviteType,
    state = state,
)

internal fun BetaGroupInfo.toModel() = BetaGroupModel(
    id = id,
    name = name.orEmpty(),
    isInternalGroup = isInternalGroup ?: false,
    createdDate = parseCoreDate(createdDate),
    hasAccessToAllBuilds = hasAccessToAllBuilds ?: false,
    isPublicLinkEnabled = publicLinkEnabled ?: false,
    publicLink = publicLink,
    isFeedbackEnabled = feedbackEnabled ?: false,
)

internal fun BetaBuildLocalizationInfo.toModel() = BetaBuildLocalizationModel(
    id = id,
    locale = locale,
    whatsNew = whatsNew,
)

internal fun BetaAppLocalizationInfo.toModel() = BetaAppLocalizationModel(
    id = id,
    locale = locale,
    feedbackEmail = feedbackEmail,
    description = description,
)

internal fun AppStoreLocalizationInfo.toModel() = AppStoreLocalizationModel(
    id = id,
    locale = locale,
    description = description,
    keywords = keywords,
    promotionalText = promotionalText,
    supportUrl = supportUrl,
    marketingUrl = marketingUrl,
    whatsNew = whatsNew,
)

/** Only what has a value is sent. An address cannot be empty on App Store Connect: it is removed. */
internal fun AppStoreLocalizationModel.toUpdate() = AppStoreLocalizationUpdate(
    description = description?.let(AttributeChange::Set),
    keywords = keywords?.let(AttributeChange::Set),
    promotionalText = promotionalText?.let(AttributeChange::Set),
    supportUrl = supportUrl?.setOrClear(),
    marketingUrl = marketingUrl?.setOrClear(),
    whatsNew = whatsNew?.let(AttributeChange::Set),
)

internal fun privacyUpdate(policyUrl: String?, choicesUrl: String?, policyText: String?) = AppInfoLocalizationPrivacyUpdate(
    privacyPolicyUrl = policyUrl?.setOrClear(),
    privacyChoicesUrl = choicesUrl?.setOrClear(),
    privacyPolicyText = policyText?.setOrClear(),
)

private fun String.setOrClear(): AttributeChange = if (isBlank()) AttributeChange.Clear else AttributeChange.Set(this)

internal fun ScreenshotInfo.toModel() = ScreenshotModel(
    id = id,
    imageUrl = imageUrl,
    fileName = fileName,
    fileSize = fileSize,
    width = width,
    height = height,
)

internal fun AppInfoLocalizationInfo.toModel() = AppInfoLocalizationModel(
    id = id,
    locale = locale,
    name = name,
    subtitle = subtitle,
    privacyPolicyUrl = privacyPolicyUrl,
    privacyChoicesUrl = privacyChoicesUrl,
    privacyPolicyText = privacyPolicyText,
)

internal fun AccessibilityDeclarationInfo.toModel() = AccessibilityDeclarationModel(
    id = id,
    deviceFamily = deviceFamily,
    state = state,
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

internal fun ReviewSubmission.toModel() = ReviewSubmissionModel(
    id = id,
    appId = appId,
    platform = platform,
    submittedDate = parseCoreDate(submittedDate),
    state = state,
    versionString = versionString,
    versionId = versionId,
    submittedByName = submittedByName,
    submittedByEmail = submittedByEmail,
)

internal fun AgeRatingDeclarationInfo.toModel() = AgeRatingDeclarationModel(
    id = id,
    alcoholTobaccoOrDrugUseOrReferences = alcoholTobaccoOrDrugUseOrReferences,
    contests = contests,
    gamblingSimulated = gamblingSimulated,
    gunsOrOtherWeapons = gunsOrOtherWeapons,
    medicalOrTreatmentInformation = medicalOrTreatmentInformation,
    profanityOrCrudeHumor = profanityOrCrudeHumor,
    sexualContentGraphicAndNudity = sexualContentGraphicAndNudity,
    sexualContentOrNudity = sexualContentOrNudity,
    horrorOrFearThemes = horrorOrFearThemes,
    matureOrSuggestiveThemes = matureOrSuggestiveThemes,
    violenceCartoonOrFantasy = violenceCartoonOrFantasy,
    violenceRealistic = violenceRealistic,
    violenceRealisticProlongedGraphicOrSadistic = violenceRealisticProlongedGraphicOrSadistic,
    isAdvertising = isAdvertising,
    isGambling = isGambling,
    isUnrestrictedWebAccess = isUnrestrictedWebAccess,
    isUserGeneratedContent = isUserGeneratedContent,
    ageRatingOverride = ageRatingOverrideV2,
)

internal fun AppInfo.toModel(accountId: String) = AppModel(
    id = id,
    name = name,
    bundleId = bundleId,
    platform = platform,
    accountId = accountId,
)

internal fun CustomerReview.toModel(appId: String) = CustomerReviewModel(
    id = id,
    rating = rating,
    title = title,
    body = body,
    reviewerNickname = reviewerNickname,
    createdDate = parseCoreDate(createdDate),
    territory = territory,
    appId = appId,
).withResponse(response?.toModel())

internal fun ReviewResponse.toModel() = CustomerReviewResponseModel(id, body, state, parseCoreDate(lastModifiedDate))

internal fun ScreenshotSetInfo.toModel() = ScreenshotSetModel(id, displayType, screenshots.map { it.toModel() })

internal fun BuildDetailInfo.toModel() = BuildDetailModel(
    build = build.toModel(),
    betaGroups = betaGroups.map { it.toModel() },
    localizations = localizations.map { it.toModel() },
)

internal fun AppReviewDetailInfo.toModel() = ReviewContactModel(
    id = id,
    firstName = contactFirstName,
    lastName = contactLastName,
    email = contactEmail,
    phone = contactPhone,
    demoAccountName = demoAccountName,
    demoAccountPassword = demoAccountPassword,
    isDemoAccountRequired = isDemoAccountRequired,
    notes = notes,
)

internal fun BetaAppReviewDetailInfo.toModel() = ReviewContactModel(
    id = id,
    firstName = contactFirstName,
    lastName = contactLastName,
    email = contactEmail,
    phone = contactPhone,
    demoAccountName = demoAccountName,
    demoAccountPassword = demoAccountPassword,
    isDemoAccountRequired = isDemoAccountRequired,
    notes = notes,
)

internal fun AppInfoDetails.toModel() = AppInformationModel(
    id = appInfoId,
    appId = appId,
    sku = sku,
    primaryLocale = primaryLocale,
    contentRightsDeclaration = contentRightsDeclaration,
    primaryCategoryId = primaryCategoryId,
    primarySubcategoryId = primarySubcategoryOneId,
    secondaryCategoryId = secondaryCategoryId,
    secondarySubcategoryId = secondarySubcategoryOneId,
    appStoreAgeRating = appStoreAgeRating,
    localizations = localizations.map { it.toModel() },
    ageRating = ageRating?.toModel(),
)

internal fun BetaScreenshotFeedbackInfo.toModel() = feedback.toModel(
    BetaFeedbackKind.SCREENSHOT,
    screenshots.map { BetaFeedbackScreenshotModel(it.url, it.width, it.height, parseCoreDate(it.expirationDate)) },
)

internal fun BetaFeedbackInfo.toModel(
    kind: BetaFeedbackKind,
    screenshots: List<BetaFeedbackScreenshotModel> = emptyList(),
) = BetaFeedbackModel(
    id = id,
    kind = kind,
    createdDate = parseCoreDate(createdDate),
    comment = comment,
    email = email,
    testerFirstName = testerFirstName,
    testerLastName = testerLastName,
    deviceModel = deviceModel,
    osVersion = osVersion,
    deviceFamily = deviceFamily,
    devicePlatform = devicePlatform,
    appPlatform = appPlatform,
    locale = locale,
    timeZone = timeZone,
    architecture = architecture,
    connectionType = connectionType,
    pairedAppleWatch = pairedAppleWatch,
    batteryPercentage = batteryPercentage,
    appUptimeMillis = appUptimeInMilliseconds,
    diskBytesAvailable = diskBytesAvailable,
    diskBytesTotal = diskBytesTotal,
    screenWidthInPoints = screenWidthInPoints,
    screenHeightInPoints = screenHeightInPoints,
    buildBundleId = buildBundleId,
    buildId = buildId,
    buildNumber = buildNumber,
    buildUploadedDate = parseCoreDate(buildUploadedDate),
    screenshots = screenshots,
)

/** The declaration is sent whole: an answer that was never given goes as "none". */
internal suspend fun AppMetadata.updateAgeRating(rating: AgeRatingDeclarationModel) = updateAgeRating(
    id = rating.id,
    alcoholTobacco = rating.alcoholTobaccoOrDrugUseOrReferences.orNone(),
    contests = rating.contests.orNone(),
    gamblingSimulated = rating.gamblingSimulated.orNone(),
    gunsOrOtherWeapons = rating.gunsOrOtherWeapons.orNone(),
    medicalInformation = rating.medicalOrTreatmentInformation.orNone(),
    profanity = rating.profanityOrCrudeHumor.orNone(),
    sexualContentGraphic = rating.sexualContentGraphicAndNudity.orNone(),
    sexualContentOrNudity = rating.sexualContentOrNudity.orNone(),
    horrorOrFear = rating.horrorOrFearThemes.orNone(),
    matureOrSuggestive = rating.matureOrSuggestiveThemes.orNone(),
    violenceCartoon = rating.violenceCartoonOrFantasy.orNone(),
    violenceRealistic = rating.violenceRealistic.orNone(),
    violenceGraphic = rating.violenceRealisticProlongedGraphicOrSadistic.orNone(),
    isAdvertising = rating.isAdvertising == true,
    isGambling = rating.isGambling == true,
    isUnrestrictedWebAccess = rating.isUnrestrictedWebAccess == true,
    isUserGeneratedContent = rating.isUserGeneratedContent == true,
    ageRatingOverride = rating.ageRatingOverride.orNone(),
)

private fun String?.orNone(): String = this ?: "NONE"
