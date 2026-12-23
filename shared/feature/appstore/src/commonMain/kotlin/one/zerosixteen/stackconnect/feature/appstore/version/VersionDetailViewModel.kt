package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.catalog.ReleaseType
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_no_languages
import one.zerosixteen.stackconnect.core.resources.build_selected
import one.zerosixteen.stackconnect.core.resources.build_selection
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.core.resources.saved
import one.zerosixteen.stackconnect.core.resources.the_current_version_status_does_not
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_app
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_app_a044
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_phased
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionActionDependencies
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionActionsViewModel
import one.zerosixteen.stackconnect.feature.appstore.submit.versionActions
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@Immutable
data class VersionDetailState(
    val isLoading: Boolean = true,
    /** The version could not be read and none is stored. */
    val loadError: UiText? = null,
    val isGone: Boolean = false,
    val version: AppStoreVersionModel? = null,
    val status: StateLine? = null,
    val build: BuildModel? = null,
    val texts: List<AppStoreLocalizationModel> = emptyList(),
    val phased: PhasedReleaseModel? = null,
    val actions: List<VersionAction> = emptyList(),
    /** The state of the version and the rights of the account allow changing it. */
    val isEditable: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    val name: String? get() = version?.versionString
    val release: ReleaseType get() = ReleaseType.fromRaw(version?.releaseType)

    /** When a scheduled version goes out, `null` for the other ways. */
    val releaseDate: Instant? get() = version?.earliestReleaseDate?.takeIf { release == ReleaseType.SCHEDULED }

    /** Only a version that is out has something to follow. */
    val showsPhasedRelease: Boolean
        get() = version?.appStoreState == AppStoreState.READY_FOR_SALE &&
            phased?.state in setOf(PhasedReleaseStatus.ACTIVE, PhasedReleaseStatus.PAUSED, PhasedReleaseStatus.COMPLETE)

    /** Before the version is out, a phased release can still be taken back. */
    val canRemovePhasedRelease: Boolean
        get() = phased != null && version?.appStoreState != AppStoreState.READY_FOR_SALE && phased.state != PhasedReleaseStatus.COMPLETE
}

/** What is open above the version. */
sealed interface VersionSheet {
    data class Languages(val target: LanguageTarget) : VersionSheet

    data class Text(val editor: TextEditor) : VersionSheet

    data class Release(val options: ReleaseOptions) : VersionSheet

    data object Phased : VersionSheet

    data object Build : VersionSheet

    data object ReviewContact : VersionSheet
}

/** For when Android ends the app while the user types. The review contact keeps its own texts. */
internal val sheetTexts = FormTexts<VersionSheet>(
    id = { sheet ->
        when (sheet) {
            is VersionSheet.Text -> "${sheet.editor.text.name}/${sheet.editor.localization.id}"
            VersionSheet.ReviewContact -> REVIEW_CONTACT
            else -> ""
        }
    },
    read = { sheet ->
        when (sheet) {
            is VersionSheet.Text -> listOf(sheet.editor.field.text).takeIf { sheet.editor.field.isChanged }
            VersionSheet.ReviewContact -> emptyList()
            else -> null
        }
    },
    write = { sheet, texts ->
        if (sheet is VersionSheet.Text) {
            sheet.editor.field.state
                .setTextAndPlaceCursorAtEnd(texts.first())
        }
    },
)

private const val REVIEW_CONTACT = "contact"

@Immutable
data class ReleaseOptions(
    val type: ReleaseType,
    val date: Instant,
    val isDateInPast: Boolean = false,
    val failure: UiText? = null,
    val initialType: ReleaseType = type,
    /** The date App Store Connect has. Without one, a scheduled release always has something to save. */
    val savedDate: Instant? = null,
) {
    val hasChanges: Boolean get() = type != initialType || (type == ReleaseType.SCHEDULED && date != savedDate)
}

class VersionDetailViewModel(
    accountId: String,
    private val appId: String,
    private val versionId: String,
    actions: VersionActionDependencies,
    private val metadata: AppStoreMetadataRepository,
    private val clock: Clock,
    tracker: AnalyticsTracker,
) : VersionActionsViewModel(accountId, actions, tracker, AnalyticsScreen.VERSION_DETAIL) {
    private val load = MutableStateFlow(Load())
    private val account: StateFlow<AccountModel?> =
        actions.access.account(accountId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val openSheet = MutableStateFlow<VersionSheet?>(null)

    val sheet: StateFlow<VersionSheet?> = openSheet.asStateFlow()
    val form = MetadataForm()

    private val stored = combine(
        actions.apps.observeVersions(accountId, appId).map { all -> all.firstOrNull { it.id == versionId } },
        metadata.observeLocalizations(accountId, versionId),
        actions.apps.observeBuild(accountId, versionId),
        actions.apps.observePhasedRelease(accountId, versionId),
        ::Stored,
    ).onEach { stored ->
        stored.version?.let(form::load)
        stored.texts?.let(form::load)
    }

    val state: StateFlow<VersionDetailState> = combine(stored, account, load) { stored, account, load ->
        val version = stored.version ?: return@combine VersionDetailState(
            isLoading = !load.hasAnswer,
            loadError = load.error,
            isGone = load.hasAnswer && load.error == null,
        )
        VersionDetailState(
            isLoading = false,
            version = version,
            status = version.appStoreState?.label?.let { StateLine(it.text, it.tone) },
            build = stored.build,
            texts = stored.texts.orEmpty(),
            phased = stored.phased,
            // Deleting is where the version is one of several.
            actions = versionActions(version.appStoreState, stored.phased?.state, account) - VersionAction.DELETE,
            isEditable = account?.canEdit(AccountRuleResource.VERSION) == true && version.appStoreState in editable,
            isRefreshing = load.isRunning,
        )
    }.stateIn(viewModelScope, whileShown, VersionDetailState())

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<Unit>? {
        if (load.value.isRunning) return null
        load.update { it.copy(isRunning = true) }
        val outcome = outcomeOf {
            coroutineScope {
                val version = async { loadVersion() }
                val texts = async { metadata.refreshLocalizations(accountId, versionId) }
                val build = async { actions.apps.refreshBuild(accountId, versionId) }
                val phased = async { actions.apps.refreshPhasedRelease(accountId, versionId) }
                version.await().getOrThrow()
                texts.await().getOrThrow()
                val _ = build.await().getOrThrow()
                val _ = phased.await().getOrThrow()
            }
        }
        val isStored = findVersion() != null
        load.value = Load(hasAnswer = true, error = outcome.errorOrNull()?.takeIf { !isStored }?.let(AppStoreErrors::text))
        outcome.onFailure { if (isStored) tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    /** An old version is not among the newest ones: then all are read. */
    private suspend fun loadVersion(): Outcome<Unit> {
        val isNew = findVersion() == null
        return if (isNew) {
            actions.apps.refreshVersions(accountId, appId, AppStoreAppRepository.ALL_VERSIONS)
        } else {
            actions.apps.refreshVersions(accountId, appId)
        }
    }

    private suspend fun findVersion() = actions.apps
        .observeVersions(accountId, appId)
        .first()
        .firstOrNull { it.id == versionId }

    override suspend fun onActionDone(action: VersionAction) = Unit

    // What opens above the version

    fun closeSheet() {
        openSheet.value = null
    }

    fun openBuild() {
        tap(AnalyticsButton.BUILD)
        if (state.value.isEditable) {
            openSheet.value = VersionSheet.Build
        } else {
            show(Problem(UiText.of(Res.string.the_current_version_status_does_not), title = UiText.of(Res.string.build_selection)))
        }
    }

    fun onBuildPicked(isNew: Boolean) {
        closeSheet()
        if (isNew) tell(Res.string.build_selected)
    }

    /** Asks for the language when there are several. @return the language when nothing has to be asked. */
    fun openScreenshots(): AppStoreLocalizationModel? {
        tap(AnalyticsButton.SCREENSHOTS)
        return pickLanguage(LanguageTarget.Screenshots)
    }

    fun openText(text: VersionText) {
        tap(text.button)
        pickLanguage(LanguageTarget.Text(text))?.let { edit(text, it) }
    }

    /** @return `true` when the screenshots in this language are to be opened. */
    fun onLanguagePicked(target: LanguageTarget, localization: AppStoreLocalizationModel): Boolean {
        tap(AnalyticsButton.LOCALIZATION, AnalyticsScreen.LOCALIZATION_PICKER)
        closeSheet()
        if (target is LanguageTarget.Text) edit(target.text, localization)
        return target is LanguageTarget.Screenshots
    }

    private fun pickLanguage(target: LanguageTarget): AppStoreLocalizationModel? {
        val texts = state.value.texts
        if (texts.size > 1) openSheet.value = VersionSheet.Languages(target)
        if (texts.isEmpty()) tell(Res.string.android_no_languages)
        return texts.singleOrNull()
    }

    private fun edit(text: VersionText, localization: AppStoreLocalizationModel) {
        openSheet.value = VersionSheet.Text(TextEditor(text, localization, isReadOnly = !state.value.isEditable))
    }

    /** @param id of [sheetTexts] */
    fun reopen(id: String) {
        if (id == REVIEW_CONTACT) openSheet.value = VersionSheet.ReviewContact
        val text = VersionText.entries.find { id.startsWith("${it.name}/") } ?: return
        state.value.texts
            .find { it.id == id.substringAfter('/') }
            ?.let { edit(text, it) }
    }

    fun saveText(editor: TextEditor) {
        if (!editor.field.checkLimit(editor.text.limit)) return
        val change = editor.field.change
        if (change == null) {
            closeSheet()
            return
        }
        editor.failure = null
        write(
            editor.text.action,
            onFailure = { editor.failure = AppStoreErrors.text(it) },
            change = {
                actions.access.withAccount(accountId) {
                    metadata.updateLocalization(it, versionId, editor.text.change(editor.localization.id, change))
                }
            },
        ) {
            closeSheet()
            tell(Res.string.saved)
        }
    }

    /** Sends what changed in every language, then the version itself. What was saved before a failure stays saved. */
    fun saveMetadata() {
        if (!form.check()) return
        val version = state.value.version ?: return
        form.failure = null
        write(
            AnalyticsAction.SAVE_VERSION_METADATA,
            onFailure = { form.failure = AppStoreErrors.text(it) },
            change = {
                actions.access.withAccount(accountId) { account ->
                    outcomeOf {
                        form.languages.filter { it.isChanged }.forEach { language ->
                            metadata.updateLocalization(account, versionId, language.change()).getOrThrow()
                        }
                        if (form.version.isChanged || form.copyright.isChanged) {
                            actions.writer
                                .update(account, version, form.version.change?.trim(), form.copyright.change?.trim())
                                .getOrThrow()
                        }
                    }
                }
            },
        ) { tell(Res.string.saved) }
    }

    // How the version goes out

    fun openRelease() {
        tap(AnalyticsButton.RELEASE_OPTIONS)
        if (!mayEdit(Res.string.you_dont_have_permission_to_edit_app_a044)) return
        val now = clock.now()
        val saved = state.value.releaseDate
        // Without a saved date the next full hour is a start.
        val hour = 1.hours.inWholeMilliseconds
        val date = saved ?: Instant.fromEpochMilliseconds((now.toEpochMilliseconds() / hour + 1) * hour)
        openSheet.value = VersionSheet.Release(ReleaseOptions(state.value.release, date, isDateInPast = date <= now, savedDate = saved))
    }

    fun choose(type: ReleaseType) {
        tap(AnalyticsButton.RELEASE_TYPE, AnalyticsScreen.VERSION_RELEASE)
        changeRelease { it.copy(type = type) }
    }

    fun choose(date: Instant) = changeRelease { it.copy(date = date, isDateInPast = date <= clock.now()) }

    fun saveRelease() {
        val options = (openSheet.value as? VersionSheet.Release)?.options ?: return
        val version = state.value.version ?: return
        val isScheduled = options.type == ReleaseType.SCHEDULED
        if (!options.hasChanges) {
            closeSheet()
            return
        }
        if (isScheduled && options.date <= clock.now()) {
            changeRelease { it.copy(isDateInPast = true) }
            return
        }
        changeRelease { it.copy(failure = null) }
        write(
            AnalyticsAction.UPDATE_RELEASE_TYPE,
            mapOf(AnalyticsParameterKey.KIND to options.type.kind.analytics),
            onFailure = { error -> changeRelease { it.copy(failure = AppStoreErrors.text(error)) } },
            change = {
                actions.access.withAccount(accountId) { account ->
                    actions.writer.update(
                        account,
                        version,
                        releaseType = options.type.raw,
                        earliestReleaseDate = options.date.takeIf { isScheduled },
                    )
                }
            },
        ) {
            closeSheet()
            tell(Res.string.saved)
        }
    }

    private fun changeRelease(change: (ReleaseOptions) -> ReleaseOptions) = openSheet.update {
        if (it is VersionSheet.Release) VersionSheet.Release(change(it.options)) else it
    }

    fun openPhasedRelease() {
        tap(AnalyticsButton.PHASED_RELEASE)
        if (mayEdit(Res.string.you_dont_have_permission_to_edit_phased)) openSheet.value = VersionSheet.Phased
    }

    fun usePhasedRelease(isOn: Boolean) {
        val phased = state.value.phased
        if (isOn == (phased != null)) return
        val button = if (isOn) AnalyticsButton.USE_PHASED_RELEASE else AnalyticsButton.RELEASE_IMMEDIATELY
        tap(button, AnalyticsScreen.PHASED_RELEASE)
        write(
            AnalyticsAction.UPDATE_PHASED_RELEASE,
            mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics),
            change = {
                actions.access.withAccount(accountId) { account ->
                    if (isOn) {
                        actions.writer.setPhasedRelease(account, versionId, PhasedReleaseStatus.ACTIVE)
                    } else {
                        actions.writer.removePhasedRelease(account, versionId)
                    }
                }
            },
        ) { }
    }

    fun openReviewContact() {
        tap(AnalyticsButton.APP_REVIEW_INFO)
        if (mayEdit(Res.string.you_dont_have_permission_to_edit_app)) openSheet.value = VersionSheet.ReviewContact
    }

    fun onReviewContactSaved() {
        closeSheet()
        tell(Res.string.saved)
    }

    private fun mayEdit(denied: StringResource): Boolean {
        if (account.value?.canEdit(AccountRuleResource.VERSION) == true) return true
        show(Problem(UiText.of(denied), title = UiText.of(Res.string.permission_denied)))
        return false
    }

    private class Stored(
        val version: AppStoreVersionModel?,
        val texts: List<AppStoreLocalizationModel>?,
        val build: BuildModel?,
        val phased: PhasedReleaseModel?,
    )

    private data class Load(val isRunning: Boolean = false, val hasAnswer: Boolean = false, val error: UiText? = null)

    private companion object {
        val editable = setOf(
            AppStoreState.PREPARE_FOR_SUBMISSION,
            AppStoreState.REJECTED,
            AppStoreState.DEVELOPER_REJECTED,
            AppStoreState.WAITING_FOR_REVIEW,
            AppStoreState.READY_FOR_REVIEW,
            AppStoreState.INVALID_BINARY,
        )

        val ReleaseType.kind: String
            get() = when (this) {
                ReleaseType.MANUAL -> "manual"
                ReleaseType.AFTER_APPROVAL -> "afterApproval"
                ReleaseType.SCHEDULED -> "scheduled"
            }
    }
}
