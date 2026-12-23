package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.AgeRatings
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.advertising
import one.zerosixteen.stackconnect.core.resources.age_rating
import one.zerosixteen.stackconnect.core.resources.age_rating_override
import one.zerosixteen.stackconnect.core.resources.alcohol_tobacco_or_drug_use
import one.zerosixteen.stackconnect.core.resources.android_other_content
import one.zerosixteen.stackconnect.core.resources.android_sexual_content
import one.zerosixteen.stackconnect.core.resources.android_violence
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cartoon_or_fantasy
import one.zerosixteen.stackconnect.core.resources.contests
import one.zerosixteen.stackconnect.core.resources.features
import one.zerosixteen.stackconnect.core.resources.gambling_and_contests
import one.zerosixteen.stackconnect.core.resources.gambling_simulated
import one.zerosixteen.stackconnect.core.resources.graphic_sexual_content_or_nudity
import one.zerosixteen.stackconnect.core.resources.guns_or_other_weapons
import one.zerosixteen.stackconnect.core.resources.horror_or_fear_themes
import one.zerosixteen.stackconnect.core.resources.mature_or_suggestive_themes
import one.zerosixteen.stackconnect.core.resources.medical_or_treatment_information
import one.zerosixteen.stackconnect.core.resources.override
import one.zerosixteen.stackconnect.core.resources.profanity_or_crude_humor
import one.zerosixteen.stackconnect.core.resources.prolonged_graphic_or_sadistic
import one.zerosixteen.stackconnect.core.resources.realistic
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.sexual_content_or_nudity
import one.zerosixteen.stackconnect.core.resources.unrestricted_web_access
import one.zerosixteen.stackconnect.core.resources.user_generated_content
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.OptionRow
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The questions with three possible answers, in the groups of Apple's form. */
enum class AgeQuestion(
    val group: StringResource,
    val title: StringResource,
    val answer: (AgeRatingDeclarationModel) -> String?,
    val change: (AgeRatingDeclarationModel, String) -> AgeRatingDeclarationModel,
) {
    CARTOON_VIOLENCE(
        Res.string.android_violence,
        Res.string.cartoon_or_fantasy,
        { it.violenceCartoonOrFantasy },
        { rating, value -> rating.copy(violenceCartoonOrFantasy = value) },
    ),
    REALISTIC_VIOLENCE(
        Res.string.android_violence,
        Res.string.realistic,
        { it.violenceRealistic },
        { rating, value -> rating.copy(violenceRealistic = value) },
    ),
    GRAPHIC_VIOLENCE(
        Res.string.android_violence,
        Res.string.prolonged_graphic_or_sadistic,
        { it.violenceRealisticProlongedGraphicOrSadistic },
        { rating, value -> rating.copy(violenceRealisticProlongedGraphicOrSadistic = value) },
    ),
    SEXUAL_CONTENT(
        Res.string.android_sexual_content,
        Res.string.sexual_content_or_nudity,
        { it.sexualContentOrNudity },
        { rating, value -> rating.copy(sexualContentOrNudity = value) },
    ),
    GRAPHIC_SEXUAL_CONTENT(
        Res.string.android_sexual_content,
        Res.string.graphic_sexual_content_or_nudity,
        { it.sexualContentGraphicAndNudity },
        { rating, value -> rating.copy(sexualContentGraphicAndNudity = value) },
    ),
    MATURE_THEMES(
        Res.string.android_sexual_content,
        Res.string.mature_or_suggestive_themes,
        { it.matureOrSuggestiveThemes },
        { rating, value -> rating.copy(matureOrSuggestiveThemes = value) },
    ),
    ALCOHOL(
        Res.string.android_other_content,
        Res.string.alcohol_tobacco_or_drug_use,
        { it.alcoholTobaccoOrDrugUseOrReferences },
        { rating, value -> rating.copy(alcoholTobaccoOrDrugUseOrReferences = value) },
    ),
    PROFANITY(
        Res.string.android_other_content,
        Res.string.profanity_or_crude_humor,
        { it.profanityOrCrudeHumor },
        { rating, value -> rating.copy(profanityOrCrudeHumor = value) },
    ),
    HORROR(
        Res.string.android_other_content,
        Res.string.horror_or_fear_themes,
        { it.horrorOrFearThemes },
        { rating, value -> rating.copy(horrorOrFearThemes = value) },
    ),
    MEDICAL(
        Res.string.android_other_content,
        Res.string.medical_or_treatment_information,
        { it.medicalOrTreatmentInformation },
        { rating, value -> rating.copy(medicalOrTreatmentInformation = value) },
    ),
    WEAPONS(
        Res.string.android_other_content,
        Res.string.guns_or_other_weapons,
        { it.gunsOrOtherWeapons },
        { rating, value -> rating.copy(gunsOrOtherWeapons = value) },
    ),
    SIMULATED_GAMBLING(
        Res.string.android_other_content,
        Res.string.gambling_simulated,
        { it.gamblingSimulated },
        { rating, value -> rating.copy(gamblingSimulated = value) },
    ),
    CONTESTS(
        Res.string.android_other_content,
        Res.string.contests,
        { it.contests },
        { rating, value -> rating.copy(contests = value) },
    ),
}

/** The questions with yes or no. */
enum class AgeFeature(
    val title: StringResource,
    val answer: (AgeRatingDeclarationModel) -> Boolean?,
    val change: (AgeRatingDeclarationModel, Boolean) -> AgeRatingDeclarationModel,
) {
    GAMBLING(Res.string.gambling_and_contests, { it.isGambling }, { rating, value -> rating.copy(isGambling = value) }),
    WEB(Res.string.unrestricted_web_access, { it.isUnrestrictedWebAccess }, {
        rating,
        value,
        ->
        rating.copy(isUnrestrictedWebAccess = value)
    }),
    USER_CONTENT(Res.string.user_generated_content, { it.isUserGeneratedContent }, {
        rating,
        value,
        ->
        rating.copy(isUserGeneratedContent = value)
    }),
    ADVERTISING(Res.string.advertising, { it.isAdvertising }, { rating, value -> rating.copy(isAdvertising = value) }),
}

/** Every question has an answer: what Apple does not know is "None" or off. */
internal fun AgeRatingDeclarationModel.answered(): AgeRatingDeclarationModel {
    val levels = AgeQuestion.entries.fold(this) { rating, question -> question.change(rating, question.answer(rating) ?: NONE) }
    val features = AgeFeature.entries.fold(levels) { rating, feature -> feature.change(rating, feature.answer(rating) ?: false) }
    return features.copy(ageRatingOverride = ageRatingOverride ?: NONE)
}

@Immutable
data class AgeRatingState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val saved: AgeRatingDeclarationModel? = null,
    val rating: AgeRatingDeclarationModel? = null,
    val failure: UiText? = null,
    val isSaved: Boolean = false,
) {
    val hasChanges: Boolean get() = rating != saved
}

class AgeRatingViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: InformationDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.AGE_RATING) {
    private val current = MutableStateFlow(AgeRatingState())

    val state: StateFlow<AgeRatingState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.value = AgeRatingState()
        viewModelScope.launch {
            val stored = dependencies.metadata
                .observeInformation(accountId, appId)
                .first()
                ?.ageRating
            val answer = if (stored == null) dependencies.metadata.refreshInformation(accountId, appId) else null
            val rating = (stored ?: answer?.getOrNull()?.ageRating)?.answered()
            val error = answer?.errorOrNull() ?: AppError.NotFound().takeIf { rating == null }
            current.value = AgeRatingState(isLoading = false, error = error?.let(AppStoreErrors::text), saved = rating, rating = rating)
        }
    }

    fun answer(question: AgeQuestion, value: String) = change { question.change(it, value) }

    fun answer(feature: AgeFeature, value: Boolean) = change { feature.change(it, value) }

    fun override(value: String) = change { it.copy(ageRatingOverride = value) }

    private fun change(change: (AgeRatingDeclarationModel) -> AgeRatingDeclarationModel) =
        current.update { it.copy(rating = it.rating?.let(change), failure = null) }

    fun save() {
        tap(AnalyticsButton.SAVE)
        val rating = current.value.rating ?: return
        if (!current.value.hasChanges) {
            current.update { it.copy(isSaved = true) }
            return
        }
        write(
            AnalyticsAction.UPDATE_AGE_RATING,
            onFailure = { error -> current.update { it.copy(failure = AppStoreErrors.text(error)) } },
            change = { dependencies.access.withAccount(accountId) { dependencies.metadata.updateAgeRating(it, appId, rating) } },
        ) { current.update { it.copy(isSaved = true) } }
    }
}

@Composable
internal fun AgeRatingForm(accountId: String, appId: String, onSaved: () -> Unit, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<AgeRatingViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    TrackedScreen(viewModel.screen) {
        AgeRatingDialog(
            state,
            isWriting,
            onLevel = viewModel::answer,
            onFeature = viewModel::answer,
            onOverride = viewModel::override,
            viewModel::save,
            viewModel::load,
            onClose,
        )
    }
}

@Composable
internal fun AgeRatingDialog(
    state: AgeRatingState,
    isSaving: Boolean,
    onLevel: (AgeQuestion, String) -> Unit,
    onFeature: (AgeFeature, Boolean) -> Unit,
    onOverride: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.age_rating),
    onClose,
    stringResource(Res.string.save).takeIf { state.rating != null },
    onSave,
    state.hasChanges && !state.isSaved,
    isSaving = isSaving,
) { padding ->
    val rating = state.rating
    when {
        rating != null -> StackFormColumn(padding) {
            state.failure?.let { StackInlineError(it.asString()) }
            AgeQuestion.entries.groupBy { it.group }.forEach { (group, questions) ->
                Column {
                    StackSectionHeader(stringResource(group))
                    questions.forEachIndexed { index, question ->
                        OptionRow(
                            stringResource(question.title),
                            AgeRatings.frequencies,
                            question.answer(rating),
                            { AgeRatings.frequency(it).asString() },
                            { onLevel(question, it) },
                            !isSaving,
                            RowPosition(index, questions.size),
                        )
                    }
                }
            }
            Column {
                StackSectionHeader(stringResource(Res.string.features))
                AgeFeature.entries.forEachIndexed { index, feature ->
                    StackToggleRow(
                        stringResource(feature.title),
                        feature.answer(rating) == true,
                        { onFeature(feature, it) },
                        enabled = !isSaving,
                        position = RowPosition(index, AgeFeature.entries.size),
                    )
                }
            }
            Column {
                StackSectionHeader(stringResource(Res.string.override))
                OptionRow(
                    stringResource(Res.string.age_rating_override),
                    AgeRatings.overrides,
                    rating.ageRatingOverride,
                    { AgeRatings.rating(it).asString() },
                    onOverride,
                    !isSaving,
                    RowPosition(0, 1),
                )
            }
        }

        state.isLoading -> StackLoading(Modifier.padding(padding))

        else -> StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), onRetry)
    }
}

private const val NONE = "NONE"

@StackScreenPreview
@Composable
private fun AgeRatingPreview() = PreviewTheme {
    val rating = AgeRatingDeclarationModel("1", isAdvertising = true).answered()
    AgeRatingDialog(AgeRatingState(isLoading = false, saved = rating, rating = rating), isSaving = false, { _, _ -> }, { _, _ -> }, {
    }, {}, {}, {})
}
