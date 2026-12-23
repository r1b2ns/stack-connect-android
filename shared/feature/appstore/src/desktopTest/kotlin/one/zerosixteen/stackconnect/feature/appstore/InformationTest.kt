package one.zerosixteen.stackconnect.feature.appstore

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.semantics.error
import androidx.datastore.preferences.core.edit
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.appstore.info.AgeFeature
import one.zerosixteen.stackconnect.feature.appstore.info.AgeQuestion
import one.zerosixteen.stackconnect.feature.appstore.info.AgeRatingViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AppInformationViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AppPrivacyViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.CategoryViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.InformationViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.LocalizationsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InformationTest {
    private suspend fun InformationViewModel.ready() = state.until { it.information != null && !it.isRefreshing }

    @Test
    fun theContentRightsAreSavedWithATap() = demoTest {
        val model = keep(koin.get<AppInformationViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val before = model.ready()
        assertEquals(before.primaryLocale, before.localizations.first().locale)
        val raw = listOf("DOES_NOT_USE_THIRD_PARTY_CONTENT", "USES_THIRD_PARTY_CONTENT")
            .first { it != before.information?.contentRightsDeclaration }
        var isDone = false
        model.setContentRights(raw) { isDone = true }
        model.state.until { it.information?.contentRightsDeclaration == raw }
        model.isWriting.until { !it }
        assertTrue(isDone)
    }

    @Test
    fun aRoleThatOnlyLooksChangesNothing() = demoTest {
        setRules { it.copy(apps = listOf(AccountPermission.VIEW)) }
        val state = keep(koin.get<AppInformationViewModel> { parametersOf(STUDIO, TRAILHEAD) }).ready()
        assertFalse(state.canEdit || state.canDelete)
    }

    @Test
    fun anotherCategoryLosesTheSubcategoryAndARepeatedOneIsRefused() = demoTest {
        val model = keep(koin.get<CategoryViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        model.state.until { !it.isLoading }
        model.choosePrimary("GAMES")
        model.choosePrimarySubcategory("GAMES_PUZZLE")
        model.chooseSecondary("GAMES")
        model.save()
        assertTrue(model.state.value.isRepeated)
        assertFalse(model.isWriting.value)
        model.choosePrimary("MUSIC")
        assertNull(model.state.value.selection.primarySubcategoryId)
        model.save()
        assertNull(model.state.until { it.isSaved || it.failure != null }.failure)
    }

    @Test
    fun everyAgeQuestionIsAnsweredAndSaved() = demoTest {
        val model = keep(koin.get<AgeRatingViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val rating = assertNotNull(model.state.until { !it.isLoading }.rating)
        assertTrue(AgeQuestion.entries.all { it.answer(rating) != null } && AgeFeature.entries.all { it.answer(rating) != null })
        val changed = AgeQuestion.entries.fold(rating) { all, question -> question.change(all, "FREQUENT_OR_INTENSE") }
        assertTrue(AgeQuestion.entries.all { it.answer(changed) == "FREQUENT_OR_INTENSE" }, "Each question has its own field")
        model.answer(AgeQuestion.HORROR, "INFREQUENT_OR_MILD")
        assertTrue(model.state.value.hasChanges)
        model.save()
        assertTrue(model.state.until { it.isSaved || it.failure != null }.isSaved)
    }

    @Test
    fun aLanguageIsAddedChangedAndRemovedAfterAYes() = demoTest {
        val model = keep(koin.get<LocalizationsViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val before = model.ready().localizations.size
        val locale = model.missingLocales().first()
        model.add()
        model.save()
        assertTrue(assertNotNull(model.form.value).isLocaleMissing)
        model.form.value?.apply {
            this.locale = locale
            name.state.setTextAndPlaceCursorAtEnd("x".repeat(31))
        }
        model.save()
        assertNotNull(
            model.form.value
                ?.name
                ?.error,
        )
        model.form.value
            ?.name
            ?.state
            ?.setTextAndPlaceCursorAtEnd("Trail")
        model.save()
        model.save()
        model.form.until { it == null }
        val added = model.state
            .until { it.localizations.size == before + 1 }
            .localizations
            .first { it.locale == locale }
        assertFalse(locale in model.missingLocales())
        model.isWriting.until { !it }

        model.askToRemove(added)
        assertEquals(before + 1, model.state.value.localizations.size)
        model.remove()
        model.state.until { it.localizations.size == before }
    }

    @Test
    fun aPrivacyAddressHasToBeAnAddress() = demoTest {
        val model = keep(koin.get<AppPrivacyViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val text = model.ready().localizations.first()
        model.edit(text)
        val form = assertNotNull(model.form.value)
        form.choicesUrl.state.setTextAndPlaceCursorAtEnd("example.com")
        model.save()
        assertNotNull(form.choicesUrl.error)
        form.choicesUrl.state.setTextAndPlaceCursorAtEnd("https://example.com/choices")
        model.save()
        model.form.until { it == null || form.failure != null }
        assertNull(form.failure)
        model.state.until { state -> state.localizations.any { it.privacyChoicesUrl == "https://example.com/choices" } }
    }

    @Test
    fun aPrivacyAddressIsRemovedAndTheOtherValuesStay() = demoTest {
        val model = keep(koin.get<AppPrivacyViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val text = model.ready().localizations.first { !it.privacyPolicyUrl.isNullOrEmpty() }
        model.edit(text)
        model.save()
        assertNull(model.form.value)
        assertEquals(0, tracker.count(AnalyticsAction.UPDATE_APP_PRIVACY), "Nothing changed, nothing is sent")

        model.edit(text)
        val form = assertNotNull(model.form.value)
        form.policyUrl.state.clearText()
        model.save()
        model.form.until { it == null || form.failure != null }
        assertNull(form.failure)
        val saved = model.state.until { state -> state.localizations.any { it.id == text.id && it.privacyPolicyUrl == null } }
        assertEquals(text.copy(privacyPolicyUrl = null), saved.localizations.first { it.id == text.id })
    }
}
