package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.error
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.preview_and_screenshots
import one.zerosixteen.stackconnect.core.resources.promotional_text
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.whats_new
import one.zerosixteen.stackconnect.feature.appstore.common.DraftField
import org.jetbrains.compose.resources.StringResource

/** The long texts of a version, each with its own editor. */
enum class VersionText(
    val title: StringResource,
    val limit: Int,
    val screen: AnalyticsScreen,
    val button: AnalyticsButton,
    val action: AnalyticsAction,
) {
    PROMOTIONAL(
        Res.string.promotional_text,
        170,
        AnalyticsScreen.VERSION_PROMOTIONAL_TEXT,
        AnalyticsButton.PROMOTIONAL_TEXT,
        AnalyticsAction.UPDATE_PROMOTIONAL_TEXT,
    ),
    DESCRIPTION(
        Res.string.description,
        4000,
        AnalyticsScreen.VERSION_DESCRIPTION,
        AnalyticsButton.APP_DESCRIPTION,
        AnalyticsAction.UPDATE_DESCRIPTION,
    ),
    WHATS_NEW(
        Res.string.whats_new,
        4000,
        AnalyticsScreen.VERSION_WHATS_NEW,
        AnalyticsButton.WHATS_NEW,
        AnalyticsAction.UPDATE_WHATS_NEW,
    ),
    ;

    fun of(texts: AppStoreLocalizationModel): String? = when (this) {
        PROMOTIONAL -> texts.promotionalText
        DESCRIPTION -> texts.description
        WHATS_NEW -> texts.whatsNew
    }

    fun change(id: String, text: String) = when (this) {
        PROMOTIONAL -> AppStoreLocalizationModel(id, promotionalText = text)
        DESCRIPTION -> AppStoreLocalizationModel(id, description = text)
        WHATS_NEW -> AppStoreLocalizationModel(id, whatsNew = text)
    }
}

/** What the languages of a version are asked for. */
sealed interface LanguageTarget {
    val title: StringResource

    data class Text(val text: VersionText) : LanguageTarget {
        override val title: StringResource get() = text.title
    }

    data object Screenshots : LanguageTarget {
        override val title: StringResource get() = Res.string.preview_and_screenshots
    }
}

/** One text in one language, open to be read or changed. */
@Stable
class TextEditor(val text: VersionText, val localization: AppStoreLocalizationModel, val isReadOnly: Boolean) {
    val field = DraftField(text.of(localization))
    var failure: UiText? by mutableStateOf(null)
        internal set
}

/** The short texts of one language. */
@Stable
class LanguageDraft(localization: AppStoreLocalizationModel) {
    val id = localization.id
    val keywords = DraftField(localization.keywords)
    val supportUrl = DraftField(localization.supportUrl)
    val marketingUrl = DraftField(localization.marketingUrl)

    val isChanged: Boolean get() = keywords.isChanged || supportUrl.isChanged || marketingUrl.isChanged

    val hasError: Boolean get() = listOf(keywords, supportUrl, marketingUrl).any { it.error != null }

    fun load(localization: AppStoreLocalizationModel) {
        keywords.load(localization.keywords)
        supportUrl.load(localization.supportUrl)
        marketingUrl.load(localization.marketingUrl)
    }

    fun check(): Boolean = listOf(
        keywords.checkLimit(KEYWORDS_LIMIT),
        supportUrl.checkNotCleared(),
        marketingUrl.checkNotCleared(),
    ).all { it }

    fun change() = AppStoreLocalizationModel(
        id,
        keywords = keywords.change,
        supportUrl = supportUrl.change?.trim(),
        marketingUrl = marketingUrl.change?.trim(),
    )

    fun discard() = listOf(keywords, supportUrl, marketingUrl).forEach(DraftField::discard)

    companion object {
        const val KEYWORDS_LIMIT = 100
    }
}

/** The short texts of a version in all its languages, with what the user changed and did not save yet. */
@Stable
class MetadataForm {
    var languages: List<LanguageDraft> by mutableStateOf(emptyList())
        private set
    val version = DraftField()
    val copyright = DraftField()
    var failure: UiText? by mutableStateOf(null)
        internal set

    val hasChanges: Boolean get() = version.isChanged || copyright.isChanged || languages.any { it.isChanged }

    fun load(texts: List<AppStoreLocalizationModel>) {
        val known = languages.associateBy { it.id }
        languages = texts.map { text -> known[text.id]?.also { it.load(text) } ?: LanguageDraft(text) }
    }

    fun load(stored: AppStoreVersionModel) {
        version.load(stored.versionString)
        copyright.load(stored.copyright)
    }

    /** Marks what cannot be sent, in every language. */
    fun check(): Boolean {
        version.error = UiText.of(Res.string.required).takeIf { version.text.isBlank() && version.saved.isNotBlank() }
        val areTextsRight = languages.map { it.check() }.all { it }
        return areTextsRight && version.error == null && copyright.checkNotCleared()
    }

    fun discard() {
        version.discard()
        copyright.discard()
        languages.forEach(LanguageDraft::discard)
        failure = null
    }
}
