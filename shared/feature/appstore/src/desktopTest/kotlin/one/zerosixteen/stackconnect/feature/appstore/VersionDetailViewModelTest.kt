package one.zerosixteen.stackconnect.feature.appstore

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.catalog.ReleaseType
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_review_details_exist
import one.zerosixteen.stackconnect.core.resources.build_selection
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.feature.appstore.submit.MissingPiece
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionPrompt
import one.zerosixteen.stackconnect.feature.appstore.version.BuildPickerViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.ReviewContactViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.VersionDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.VersionSheet
import one.zerosixteen.stackconnect.feature.appstore.version.VersionText
import one.zerosixteen.stackconnect.feature.appstore.version.sheetTexts
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

class VersionDetailViewModelTest {
    private fun Demo.detail(appId: String, versionId: String) =
        keep(koin.get<VersionDetailViewModel> { parametersOf(STUDIO, appId, versionId) })

    private suspend fun Demo.newVersion(): AppStoreVersionModel {
        val account = checkNotNull(koin.get<AccountRepository>().find(STUDIO))
        return koin.get<AppStoreVersionWriter>().create(account, TRAILHEAD, AppPlatform.IOS, "9.0.0").getOrThrow()
    }

    @Test
    fun aVersionThatIsOutCanOnlyBeRead() = demoTest {
        val detail = detail(TRAILHEAD, version(TRAILHEAD, AppStoreState.READY_FOR_SALE).id)
        val state = detail.state.until { it.phased != null && it.texts.isNotEmpty() && it.build != null }
        assertFalse(state.isEditable)
        assertTrue(state.showsPhasedRelease)
        assertFalse(state.canRemovePhasedRelease)
        assertEquals(listOf(VersionAction.PAUSE, VersionAction.RELEASE_TO_ALL), state.actions)

        detail.openBuild()
        assertNull(detail.sheet.value)
        assertEquals(UiText.of(Res.string.build_selection), detail.problem.value?.title)
    }

    @Test
    fun aPhasedReleaseIsPausedAndResumedWithoutAQuestion() = demoTest {
        val version = version(TRAILHEAD, AppStoreState.READY_FOR_SALE)
        val detail = detail(TRAILHEAD, version.id)
        detail.state.until { it.phased?.state == PhasedReleaseStatus.ACTIVE && !it.isRefreshing }
        detail.ask(VersionAction.PAUSE, version)
        assertNull(detail.prompt.value)
        val paused = detail.state.until { it.phased?.state == PhasedReleaseStatus.PAUSED }
        assertEquals(listOf(VersionAction.RESUME, VersionAction.RELEASE_TO_ALL), paused.actions)
        detail.isWriting.until { !it }
        detail.ask(VersionAction.RESUME, version)
        detail.state.until { it.phased?.state == PhasedReleaseStatus.ACTIVE }
    }

    @Test
    fun onlyWhatChangedIsSavedAndTypingSurvivesARefresh() = demoTest {
        val version = newVersion()
        val detail = detail(TRAILHEAD, version.id)
        detail.state.until { it.isEditable && it.texts.isNotEmpty() && !it.isRefreshing }
        val language = detail.form.languages.first()
        language.keywords.state.setTextAndPlaceCursorAtEnd("trail,map")
        detail.form.copyright.state
            .setTextAndPlaceCursorAtEnd("2026 Northwind")
        detail.refresh()
        detail.state.until { !it.isRefreshing }
        assertEquals("trail,map", language.keywords.text)
        assertTrue(detail.form.hasChanges)

        detail.saveMetadata()

        detail.isWriting.until { !it }
        assertNull(detail.form.failure)
        detail.state.until { state -> state.version?.copyright == "2026 Northwind" && state.texts.any { it.keywords == "trail,map" } }
        assertFalse(detail.form.hasChanges)
    }

    @Test
    fun aTextBeingEditedOpensAgainAfterTheProcessEnded() = demoTest {
        val version = newVersion()
        val before = detail(TRAILHEAD, version.id)
        before.state.until { it.isEditable && it.texts.isNotEmpty() && !it.isRefreshing }
        before.openText(VersionText.DESCRIPTION)
        val languages = before.state.value.texts
        (before.sheet.value as? VersionSheet.Languages)?.let { val _ = before.onLanguagePicked(it.target, languages.last()) }
        val typed = assertIs<VersionSheet.Text>(before.sheet.value)
        assertNull(sheetTexts.read(typed))
        typed.editor.field.state
            .setTextAndPlaceCursorAtEnd("Walk further")
        val kept = assertNotNull(sheetTexts.read(typed))

        val after = detail(TRAILHEAD, version.id)
        after.state.until { it.texts.isNotEmpty() }
        after.reopen(sheetTexts.id(typed))
        val back = assertIs<VersionSheet.Text>(after.sheet.value)
        assertEquals(sheetTexts.id(typed), sheetTexts.id(back))
        sheetTexts.write(back, kept)
        assertEquals("Walk further", back.editor.field.change)
    }

    @Test
    fun whatAppleRefusesIsMarkedOnTheField() = demoTest {
        val detail = detail(TRAILHEAD, newVersion().id)
        detail.state.until { it.isEditable && it.texts.isNotEmpty() && !it.isRefreshing }
        detail.form.languages
            .first()
            .keywords.state
            .setTextAndPlaceCursorAtEnd("a".repeat(101))
        detail.saveMetadata()
        assertTrue(
            detail.form.languages
                .first()
                .hasError,
        )
        assertFalse(detail.isWriting.value)
    }

    @Test
    fun aVersionWithoutItsPiecesIsNotSubmitted() = demoTest {
        val version = newVersion()
        val detail = detail(TRAILHEAD, version.id)
        detail.state.until { it.version != null && !it.isRefreshing }
        detail.ask(VersionAction.SUBMIT, version)
        val prompt = detail.prompt.until { it != null && it != VersionPrompt.Checking }
        assertTrue(MissingPiece.BUILD in assertIs<VersionPrompt.Missing>(prompt).pieces)
        assertEquals(AppStoreState.PREPARE_FOR_SUBMISSION, versions(TRAILHEAD).first { it.id == version.id }.appStoreState)
    }

    @Test
    fun aScheduledReleaseHasToBeInTheFuture() = demoTest {
        val detail = detail(TRAILHEAD, newVersion().id)
        detail.state.until { it.isEditable && !it.isRefreshing }
        detail.openRelease()
        detail.choose(ReleaseType.SCHEDULED)
        detail.choose(Clock.System.now() - 1.hours)
        detail.saveRelease()
        assertTrue(assertIs<VersionSheet.Release>(detail.sheet.value).options.isDateInPast)
        detail.choose(Clock.System.now() + 48.hours)
        detail.saveRelease()
        detail.sheet.until { it == null }
        assertEquals(ReleaseType.SCHEDULED, detail.state.until { it.release == ReleaseType.SCHEDULED }.release)
    }

    @Test
    fun theSavedDateOfAScheduledReleaseIsShownAndChanged() = demoTest {
        val version = version(ORBIT, AppStoreState.PREPARE_FOR_SUBMISSION)
        val saved = assertNotNull(version.earliestReleaseDate)
        val detail = detail(ORBIT, version.id)
        assertEquals(saved, detail.state.until { it.isEditable && !it.isRefreshing }.releaseDate)
        detail.openRelease()
        val options = assertIs<VersionSheet.Release>(detail.sheet.value).options
        assertEquals(ReleaseType.SCHEDULED to saved, options.type to options.date)
        assertFalse(options.hasChanges || options.isDateInPast)
        detail.saveRelease()
        assertNull(detail.sheet.value)
        assertEquals(0, tracker.count(AnalyticsAction.UPDATE_RELEASE_TYPE), "Nothing changed, nothing is sent")

        detail.openRelease()
        detail.choose(saved + 24.hours)
        detail.saveRelease()
        detail.state.until { it.releaseDate == saved + 24.hours }
        detail.isWriting.until { !it }
        detail.openRelease()
        assertEquals(saved + 24.hours, assertIs<VersionSheet.Release>(detail.sheet.value).options.date)
        detail.choose(ReleaseType.MANUAL)
        detail.saveRelease()
        assertNull(detail.state.until { it.release == ReleaseType.MANUAL }.releaseDate)
    }

    @Test
    fun aPhasedReleaseIsTakenBackBeforeTheVersionIsOut() = demoTest {
        val detail = detail(TRAILHEAD, newVersion().id)
        detail.state.until { it.isEditable && !it.isRefreshing }
        detail.usePhasedRelease(true)
        assertTrue(detail.state.until { it.phased != null }.canRemovePhasedRelease)
        detail.isWriting.until { !it }
        detail.usePhasedRelease(false)
        detail.state.until { it.phased == null }
    }

    @Test
    fun aBuildIsChosenOnce() = demoTest {
        val version = version(MOSAIC, AppStoreState.REJECTED)
        val picker = keep(koin.get<BuildPickerViewModel> { parametersOf(STUDIO, version) })
        val builds = picker.state.until { !it.isLoading }.builds
        assertTrue(builds.isNotEmpty() && builds.all { it.platform == null || AppPlatform.fromRaw(it.platform) == version.platform })
        val build = builds.first { it.processingState == "VALID" }
        picker.pick(build)
        picker.pick(build)
        assertEquals(build.id, picker.state.until { it.pickedId != null || picker.problem.value != null }.pickedId)
        assertEquals(1, tracker.count(AnalyticsAction.SELECT_BUILD))
    }

    @Test
    fun anAddressOfOneLanguageIsRemovedAndTheRestStays() = demoTest {
        val detail = detail(TRAILHEAD, newVersion().id)
        val before = detail.state.until { it.isEditable && it.texts.isNotEmpty() && !it.isRefreshing }.texts
        val language = detail.form.languages.first()
        assertTrue(language.supportUrl.text.isNotEmpty() && language.marketingUrl.text.isNotEmpty())
        language.supportUrl.state.clearText()
        assertEquals(AppStoreLocalizationModel(language.id, supportUrl = ""), language.change())

        detail.saveMetadata()

        val after = detail.state.until { state -> state.texts.any { it.id == language.id && it.supportUrl == null } }.texts
        assertEquals(before.map { if (it.id == language.id) it.copy(supportUrl = null) else it }, after)
        detail.isWriting.until { !it }
        assertNull(detail.form.failure)
        assertFalse(detail.form.hasChanges)
    }

    private suspend fun Demo.versionWithoutContact(): AppStoreVersionModel {
        val account = checkNotNull(koin.get<AccountRepository>().find(STUDIO))
        return koin.get<AppStoreVersionWriter>().create(account, TRAILHEAD, AppPlatform.TV_OS, "1.0.0").getOrThrow()
    }

    private suspend fun Demo.contact(versionId: String) = keep(koin.get<ReviewContactViewModel> { parametersOf(STUDIO, versionId) })
        .also { model -> assertNull(model.state.until { !it.isLoading }.error) }

    @Test
    fun theFirstSaveCreatesTheContactOfAppReview() = demoTest {
        val version = versionWithoutContact()
        val contact = contact(version.id)
        assertFalse(contact.form.hasChanges)
        contact.form.email.state
            .setTextAndPlaceCursorAtEnd("review@example.com")
        contact.save()
        assertTrue(contact.state.until { it.isSaved || it.failure != null }.isSaved)

        val saved = koin.get<AppStoreMetadataRepository>().reviewContact(STUDIO, version.id).getOrThrow()
        assertEquals("review@example.com" to null, saved?.email to saved?.firstName)
    }

    @Test
    fun aContactThatWasMadeMeanwhileIsShownWithWhatTheUserTyped() = demoTest {
        val version = versionWithoutContact()
        val late = contact(version.id)
        val first = contact(version.id)
        first.form.firstName.state
            .setTextAndPlaceCursorAtEnd("Dana")
        first.form.email.state
            .setTextAndPlaceCursorAtEnd("dana@example.com")
        first.save()
        assertTrue(first.state.until { it.isSaved || it.failure != null }.isSaved)

        late.form.email.state
            .setTextAndPlaceCursorAtEnd("review@example.com")
        late.save()
        assertEquals(UiText.of(Res.string.android_review_details_exist), late.state.until { it.isSaved || it.failure != null }.failure)
        assertEquals("Dana" to "review@example.com", late.form.firstName.text to late.form.email.text)
        assertEquals("dana@example.com", late.form.email.saved)

        late.isWriting.until { !it }
        late.save()
        assertTrue(late.state.until { it.isSaved || it.failure != null }.isSaved)
        val saved = koin.get<AppStoreMetadataRepository>().reviewContact(STUDIO, version.id).getOrThrow()
        assertEquals("Dana" to "review@example.com", saved?.firstName to saved?.email)
    }

    @Test
    fun theContactOfAppReviewIsCheckedAndSaved() = demoTest {
        val version = version(MOSAIC, AppStoreState.REJECTED)
        val contact = keep(koin.get<ReviewContactViewModel> { parametersOf(STUDIO, version.id) })
        contact.state.until { !it.isLoading }
        contact.form.phone.state
            .setTextAndPlaceCursorAtEnd("555")
        contact.save()
        assertNotNull(contact.form.phone.error)
        contact.form.phone.state
            .setTextAndPlaceCursorAtEnd("+1 555 0100")
        contact.form.isDemoRequired = false
        contact.save()
        assertTrue(contact.state.until { it.isSaved || it.failure != null }.isSaved)
    }
}
