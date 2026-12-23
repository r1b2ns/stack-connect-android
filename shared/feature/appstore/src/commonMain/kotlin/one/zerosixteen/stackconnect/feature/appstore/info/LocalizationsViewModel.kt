package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.error
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.localization_added
import one.zerosixteen.stackconnect.core.resources.localization_removed
import one.zerosixteen.stackconnect.core.resources.localization_updated
import one.zerosixteen.stackconnect.core.resources.required

/** The name and the subtitle of the app in one language, or in a new one. */
@Stable
class LocalizationForm(val localization: AppInfoLocalizationModel?) {
    val name = DraftField(localization?.name)
    val subtitle = DraftField(localization?.subtitle)
    var locale by mutableStateOf(localization?.locale)
    var isLocaleMissing by mutableStateOf(false)
        internal set
    var failure: UiText? by mutableStateOf(null)
        internal set

    val isNew: Boolean get() = localization == null
    val hasChanges: Boolean get() = name.isChanged || subtitle.isChanged || locale != localization?.locale

    fun check(): Boolean {
        isLocaleMissing = locale == null
        val isShort = name.checkLimit(LIMIT)
        if (name.text.isBlank()) name.error = UiText.of(Res.string.required)
        val isSubtitleRight = subtitle.checkLimit(LIMIT) && subtitle.checkNotCleared()
        return !isLocaleMissing && isShort && name.error == null && isSubtitleRight
    }

    companion object {
        const val LIMIT = 30

        /** For when Android ends the app while the user types. */
        internal val texts = FormTexts<LocalizationForm>(
            id = { it.localization?.id.orEmpty() },
            read = { form -> listOf(form.name.text, form.subtitle.text, form.locale.orEmpty()).takeIf { form.hasChanges } },
            write = { form, (name, subtitle, locale) ->
                form.name.state.setTextAndPlaceCursorAtEnd(name)
                form.subtitle.state.setTextAndPlaceCursorAtEnd(subtitle)
                form.locale = locale.ifEmpty { null }
            },
        )
    }
}

class LocalizationsViewModel(accountId: String, appId: String, dependencies: InformationDependencies, tracker: AnalyticsTracker) :
    InformationViewModel(accountId, appId, dependencies, tracker, AnalyticsScreen.MANAGE_LOCALIZATIONS) {
    private val openForm = MutableStateFlow<LocalizationForm?>(null)
    private val removal = MutableStateFlow<AppInfoLocalizationModel?>(null)

    val form: StateFlow<LocalizationForm?> = openForm.asStateFlow()

    /** The language that waits for a yes before it is removed. */
    val removing: StateFlow<AppInfoLocalizationModel?> = removal.asStateFlow()

    /** The languages of the App Store the app does not have yet. */
    fun missingLocales(): List<String> {
        val present = state.value.localizations
            .map { it.locale }
            .toSet()
        return storeLocales.filter { it !in present }.sortedBy(::languageName)
    }

    fun edit(localization: AppInfoLocalizationModel) {
        tap(AnalyticsButton.LOCALIZATION)
        openForm.value = LocalizationForm(localization)
    }

    fun add() {
        tap(AnalyticsButton.ADD)
        openForm.value = LocalizationForm(null)
    }

    fun reopen(id: String) {
        val localization = state.value.localizations.find { it.id == id }
        if (localization != null || id.isEmpty()) openForm.value = LocalizationForm(localization)
    }

    fun closeForm() {
        tap(AnalyticsButton.CANCEL, formScreen)
        openForm.value = null
    }

    private val formScreen: AnalyticsScreen
        get() = if (openForm.value?.isNew == true) AnalyticsScreen.ADD_LOCALIZATION else AnalyticsScreen.EDIT_LOCALIZATION

    fun save() {
        val form = openForm.value ?: return
        val information = state.value.information ?: return
        tap(if (form.isNew) AnalyticsButton.ADD else AnalyticsButton.SAVE, formScreen)
        if (!form.check()) return
        form.failure = null
        val name = form.name.text.trim()
        val subtitle = form.subtitle.text
            .trim()
            .ifEmpty { null }
        write(
            if (form.isNew) AnalyticsAction.CREATE_LOCALIZATION else AnalyticsAction.UPDATE_LOCALIZATION,
            onFailure = { form.failure = AppStoreErrors.text(it) },
            change = {
                dependencies.access.withAccount(accountId) { account ->
                    val old = form.localization
                    if (old == null) {
                        dependencies.metadata.addLocalization(account, information, form.locale.orEmpty(), name, subtitle)
                    } else {
                        dependencies.metadata.updateLocalization(account, appId, old, name, subtitle)
                    }
                }
            },
        ) {
            openForm.value = null
            tell(if (form.isNew) Res.string.localization_added else Res.string.localization_updated)
        }
    }

    fun askToRemove(localization: AppInfoLocalizationModel) {
        tap(AnalyticsButton.DELETE)
        removal.value = localization
    }

    fun closeRemoval() {
        removal.value = null
    }

    fun remove() {
        val localization = removal.value ?: return
        removal.value = null
        write(AnalyticsAction.DELETE_LOCALIZATION, change = {
            dependencies.access.withAccount(accountId) { dependencies.metadata.removeLocalization(it, appId, localization.id) }
        }) { tell(Res.string.localization_removed) }
    }

    private companion object {
        val storeLocales = (
            "ar-SA ca cs da de-DE el en-AU en-CA en-GB en-US es-ES es-MX fi fr-CA fr-FR he hi hr hu id it ja ko ms nl-NL no pl " +
                "pt-BR pt-PT ro ru sk sv th tr uk vi zh-Hans zh-Hant"
        ).split(' ')
    }
}
