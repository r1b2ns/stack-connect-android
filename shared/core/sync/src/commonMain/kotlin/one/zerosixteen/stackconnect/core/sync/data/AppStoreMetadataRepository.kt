package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppCategorySelection
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import one.zerosixteen.stackconnect.core.sync.appstore.require

/**
 * What an app and its versions say in the store: texts, categories, age rating, privacy, accessibility and screenshots.
 * The texts of a version and the information of an app are stored; the rest is read when its screen opens.
 */
class AppStoreMetadataRepository(private val caches: CacheStore, private val connections: AccountConnections) {
    private val locks = WriteLocks()

    // Texts of a version

    fun observeLocalizations(accountId: String, versionId: String): Flow<List<AppStoreLocalizationModel>?> =
        caches.observe(CacheTypes.appStoreLocalizations, CacheIds.appStoreLocalizations(accountId, versionId))

    suspend fun refreshLocalizations(accountId: String, versionId: String): Outcome<List<AppStoreLocalizationModel>> = storageOutcome {
        val texts = connection(accountId).localizations(versionId).getOrThrow()
        saveLocalizations(accountId, versionId, texts)
        texts
    }

    /** Sends only what has a value in [change], which carries the id of the localization. An empty address removes it. */
    suspend fun updateLocalization(account: AccountModel, versionId: String, change: AppStoreLocalizationModel): Outcome<Unit> =
        storageOutcome {
            account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
            connection(account.id).updateLocalization(change).getOrThrow()
            val id = CacheIds.appStoreLocalizations(account.id, versionId)
            val stored = caches.find(CacheTypes.appStoreLocalizations, id) ?: return@storageOutcome
            saveLocalizations(account.id, versionId, stored.map { if (it.id == change.id) it.with(change) else it })
        }

    private suspend fun saveLocalizations(accountId: String, versionId: String, texts: List<AppStoreLocalizationModel>) = saveUnlessGone {
        val _ =
            caches.save(CacheTypes.appStoreLocalizations, CacheIds.appStoreLocalizations(accountId, versionId), texts, accountId)
    }

    // Screenshots

    suspend fun screenshotSets(accountId: String, localizationId: String): Outcome<List<ScreenshotSetModel>> =
        outcomeOf { connection(accountId).screenshotSets(localizationId).getOrThrow() }

    suspend fun deleteScreenshotSet(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
        connection(account.id).deleteScreenshotSet(id).orGone()
    }

    suspend fun deleteScreenshot(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
        connection(account.id).deleteScreenshot(id).orGone()
    }

    // App information

    fun observeInformation(accountId: String, appId: String): Flow<AppInformationModel?> =
        caches.observe(CacheTypes.appStoreInformation, CacheIds.appStoreInformation(accountId, appId))

    suspend fun refreshInformation(accountId: String, appId: String): Outcome<AppInformationModel> = storageOutcome {
        val information = connection(accountId).appInformation(appId).getOrThrow()
        saveInformation(accountId, information)
        information
    }

    suspend fun updateContentRights(account: AccountModel, appId: String, declaration: String): Outcome<Unit> = edit(account, appId) {
        updateApp(appId, contentRightsDeclaration = declaration).map { { it.copy(contentRightsDeclaration = declaration) } }
    }

    suspend fun categories(accountId: String): Outcome<List<AppCategoryModel>> =
        outcomeOf { connection(accountId).categories().getOrThrow() }

    suspend fun updateCategories(account: AccountModel, information: AppInformationModel, selection: AppCategorySelection): Outcome<Unit> =
        edit(account, information.appId) {
            updateCategories(information.id, selection).map {
                {
                    it.copy(
                        primaryCategoryId = selection.primaryId ?: it.primaryCategoryId,
                        primarySubcategoryId = selection.primarySubcategoryId,
                        secondaryCategoryId = selection.secondaryId ?: it.secondaryCategoryId,
                        secondarySubcategoryId = selection.secondarySubcategoryId,
                    )
                }
            }
        }

    /** Apple computes the rating of the app: read the information again to know it. */
    suspend fun updateAgeRating(account: AccountModel, appId: String, rating: AgeRatingDeclarationModel): Outcome<Unit> =
        edit(account, appId) { updateAgeRating(rating).map { { it.copy(ageRating = rating) } } }

    /** The language that a lost answer had already added is found again instead of being added twice. */
    suspend fun addLocalization(
        account: AccountModel,
        information: AppInformationModel,
        locale: String,
        name: String,
        subtitle: String?,
    ): Outcome<Unit> = edit(account, information.appId) {
        val answer = createAppInfoLocalization(information.id, locale, name, subtitle)
        val added = answer.getOrNull()
            ?: answer
                .errorOrNull()
                ?.takeIf { it.isAmbiguous }
                ?.let { appInfoLocalizations(information.id).getOrNull() }
                ?.firstOrNull { it.locale == locale }
        val outcome: Outcome<AppInfoLocalizationModel> = if (added != null) Outcome.Success(added) else answer
        outcome.map { new -> { it.copy(localizations = it.localizations.filter { old -> old.id != new.id } + new) } }
    }

    suspend fun updateLocalization(
        account: AccountModel,
        appId: String,
        localization: AppInfoLocalizationModel,
        name: String,
        subtitle: String?,
    ): Outcome<Unit> = edit(account, appId) {
        updateAppInfoLocalization(localization.id, name, subtitle).map { saved ->
            { it.replacing(localization.copy(name = saved.name ?: name, subtitle = saved.subtitle ?: subtitle)) }
        }
    }

    /** `null` leaves a value as it is, an empty one removes it. */
    suspend fun updatePrivacy(
        account: AccountModel,
        appId: String,
        localization: AppInfoLocalizationModel,
        policyUrl: String?,
        choicesUrl: String?,
        policyText: String?,
    ): Outcome<Unit> =
        edit(account, appId) {
            updatePrivacy(localization.id, policyUrl, choicesUrl, policyText).map { saved ->
                {
                    it.replacing(
                        localization.copy(
                            privacyPolicyUrl = saved.privacyPolicyUrl,
                            privacyChoicesUrl = saved.privacyChoicesUrl,
                            privacyPolicyText = saved.privacyPolicyText,
                        ),
                    )
                }
            }
        }

    suspend fun removeLocalization(account: AccountModel, appId: String, id: String): Outcome<Unit> =
        edit(account, appId, AccountModel::canDelete) {
            val answer = deleteAppInfoLocalization(id)
            val outcome = if (answer.errorOrNull() is AppError.NotFound) Outcome.Success(Unit) else answer
            outcome.map { { it.copy(localizations = it.localizations.filter { old -> old.id != id }) } }
        }

    /** Sends a change of the app's information and then makes the same change in the stored copy. */
    private suspend fun edit(
        account: AccountModel,
        appId: String,
        isAllowed: AccountModel.(AccountRuleResource) -> Boolean = AccountModel::canEdit,
        write: suspend AppStoreConnection.() -> Outcome<(AppInformationModel) -> AppInformationModel>,
    ): Outcome<Unit> = storageOutcome {
        account.require(isAllowed, AccountRuleResource.APPS)
        locks.withLock(account.id, appId) {
            val change = connection(account.id).write().getOrThrow()
            caches.find(CacheTypes.appStoreInformation, CacheIds.appStoreInformation(account.id, appId))?.let {
                saveInformation(account.id, change(it))
            }
        }
    }

    private suspend fun saveInformation(accountId: String, information: AppInformationModel) = saveUnlessGone {
        val id = CacheIds.appStoreInformation(accountId, information.appId)
        val _ = caches.save(CacheTypes.appStoreInformation, id, information, accountId)
    }

    // What App Review receives

    suspend fun reviewContact(accountId: String, versionId: String): Outcome<ReviewContactModel?> =
        outcomeOf { connection(accountId).reviewContact(versionId).getOrThrow() }

    /** For a version without a record: App Store Connect refuses a second one with a 409. */
    suspend fun createReviewContact(account: AccountModel, versionId: String, contact: ReviewContactModel): Outcome<ReviewContactModel> =
        outcomeOf {
            account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
            connection(account.id).createReviewContact(versionId, contact).getOrThrow()
        }

    suspend fun updateReviewContact(account: AccountModel, contact: ReviewContactModel): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
        connection(account.id).updateReviewContact(contact).getOrThrow()
    }

    // Accessibility

    /** Without those a newer declaration replaced. */
    suspend fun accessibilityDeclarations(accountId: String, appId: String): Outcome<List<AccessibilityDeclarationModel>> = outcomeOf {
        connection(accountId).accessibilityDeclarations(appId).getOrThrow().filter { it.state != "REPLACED" }
    }

    /** One draft per device family: an existing one is the answer. */
    suspend fun addAccessibilityDeclaration(
        account: AccountModel,
        appId: String,
        deviceFamily: String,
    ): Outcome<AccessibilityDeclarationModel> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.APPS)
        locks.withLock(account.id, appId, deviceFamily) {
            accessibilityDeclarations(account.id, appId).getOrThrow().firstOrNull { it.deviceFamily == deviceFamily }
                ?: connection(account.id).createAccessibilityDeclaration(appId, deviceFamily).getOrThrow()
        }
    }

    suspend fun updateAccessibilityDeclaration(
        account: AccountModel,
        declaration: AccessibilityDeclarationModel,
        publishes: Boolean,
    ): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        connection(account.id).updateAccessibilityDeclaration(declaration, publishes).getOrThrow()
    }

    suspend fun deleteAccessibilityDeclaration(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.APPS)
        connection(account.id).deleteAccessibilityDeclaration(id).orGone()
    }

    private suspend fun connection(accountId: String): AppStoreConnection = connections.appStore(accountId).getOrThrow()

    /** What is already deleted counts as deleted. */
    private fun Outcome<Unit>.orGone() {
        errorOrNull()?.takeIf { it !is AppError.NotFound }?.let { throw it }
    }
}

private fun AppStoreLocalizationModel.with(change: AppStoreLocalizationModel) = copy(
    description = change.description ?: description,
    keywords = change.keywords ?: keywords,
    promotionalText = change.promotionalText ?: promotionalText,
    supportUrl = (change.supportUrl ?: supportUrl)?.ifBlank { null },
    marketingUrl = (change.marketingUrl ?: marketingUrl)?.ifBlank { null },
    whatsNew = change.whatsNew ?: whatsNew,
)

private fun AppInformationModel.replacing(new: AppInfoLocalizationModel) =
    copy(localizations = localizations.map { if (it.id == new.id) new else it })
