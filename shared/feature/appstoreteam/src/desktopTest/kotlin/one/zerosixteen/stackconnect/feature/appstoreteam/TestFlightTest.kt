package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreTestFlightRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.AddTesterViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildsViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.EditGroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.GroupBuildPickerViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.GroupSheet
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.GroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.MembersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.NewGroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.SubmitBuildViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestInformationViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TesterCsv
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TesterRow
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.byVersion
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TestFlightTest {
    private suspend fun Demo.home() = keep(koin.get<TestFlightViewModel> { parametersOf(STUDIO, TRAILHEAD) }).also { home ->
        home.state.until { it.load.hasContent }
    }

    private suspend fun Demo.group(id: String) = keep(koin.get<GroupViewModel> { parametersOf(STUDIO, TRAILHEAD, id) }).also { group ->
        group.state.until { it.load.hasContent && it.group != null }
    }

    private suspend fun Demo.testers(id: String) = keep(koin.get<TestersViewModel> { parametersOf(STUDIO, TRAILHEAD, id) }).also { list ->
        list.state.until { it.load.hasContent }
    }

    private suspend fun Demo.newTester(id: String): AddTesterViewModel {
        testers(id)
        return keep(koin.get<AddTesterViewModel> { parametersOf(STUDIO, id) })
    }

    private suspend fun Demo.builds(platform: AppPlatform? = null) =
        keep(koin.get<BuildsViewModel> { parametersOf(STUDIO, TRAILHEAD, platform) }).also { list ->
            list.state.until { it.load.hasContent }
        }

    // Groups

    @Test
    fun theGroupsComeWithTheirTesters() = demoTest {
        val state = home().state.until { state -> state.groups.isNotEmpty() && state.groups.all { it.testerCount != null } }
        assertEquals(1, state.internalGroups.size)
        assertEquals(2, state.externalGroups.size)
    }

    @Test
    fun aGroupIsDeletedOnceAfterAYes() = demoTest {
        val home = home()
        home.askToDelete(
            home.state.value.groups
                .first { it.id == PARTNERS },
        )
        home.confirmDeletion()
        home.confirmDeletion()
        home.state.until { state -> state.groups.none { it.id == PARTNERS } }
        home.isWriting.until { !it }
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_BETA_GROUP))
    }

    @Test
    fun aNewGroupNeedsAName() = demoTest {
        val home = home()
        val form = keep(koin.get<NewGroupViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        form.create()
        assertNotNull(form.name.error)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_BETA_GROUP))
        form.name.state.setTextAndPlaceCursorAtEnd("Night hikers")
        form.create()
        form.state.until { it.isDone }
        form.isWriting.until { !it }
        form.create()
        assertFalse(form.isWriting.value)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_BETA_GROUP))
        home.state.until { state -> state.groups.any { it.name == "Night hikers" && !it.isInternalGroup } }
    }

    @Test
    fun theLimitOfALinkHasToBeInRange() = demoTest {
        val external = home()
            .state.value.groups
            .first { it.id == EXTERNAL }
        val form = keep(koin.get<EditGroupViewModel> { parametersOf(STUDIO, external) })
        listOf("0", "10001", "many").forEach { text ->
            form.limit.state.setTextAndPlaceCursorAtEnd(text)
            form.save()
            assertNotNull(form.limit.error, text)
        }
        assertEquals(0, tracker.count(AnalyticsAction.UPDATE_BETA_GROUP))
        form.limit.state.setTextAndPlaceCursorAtEnd("500")
        form.save()
        form.state.until { it.isDone }
    }

    @Test
    fun whoOnlyLooksChangesNothing() = demoTest {
        setRules { it.copy(testFlight = listOf(AccountPermission.VIEW)) }
        val home = home().state.value
        assertFalse(home.canAdd || home.canDelete)
        val group = group(EXTERNAL).state.value
        assertFalse(group.canEdit || group.canDelete)
        val testers = testers(EXTERNAL).state.value
        assertFalse(testers.canAdd || testers.canRemove || testers.canResend)
    }

    // Builds of a group

    @Test
    fun aBuildLeavesAndComesBack() = demoTest {
        val group = group(EXTERNAL)
        val build = group.state.value.builds
            .first()
        group.askToRemove(build)
        group.confirmRemoval()
        group.state.until { state -> state.builds.none { it.id == build.id } && state.busyId == null }

        val picker = keep(koin.get<GroupBuildPickerViewModel> { parametersOf(STUDIO, TRAILHEAD, EXTERNAL) })
        val offered = picker.state.until { !it.isLoading }.builds
        assertTrue(offered.any { it.id == build.id })
        assertTrue(offered.none { it.isExpired || it.processingState != "VALID" })
        picker.pick(build)
        picker.pick(build)
        picker.state.until { it.pickedId == build.id }
        group.state.until { state -> state.builds.count { it.id == build.id } == 1 }
        assertEquals(1, tracker.count(AnalyticsAction.ADD_BUILD_TO_GROUP))
    }

    @Test
    fun peopleOutsideTheTeamNeedTheInformationFirst() = demoTest {
        val group = group(EXTERNAL)
        group.state.until { it.isInformationComplete == true }
        group.addBuild()
        assertEquals(GroupSheet.AddBuild, group.state.until { it.sheet != null }.sheet)
        group.closeSheet()

        val texts = koin.get<AppStoreTestFlightRepository>()
        val account = assertNotNull(koin.get<AccountRepository>().find(STUDIO))
        val contact = texts.refreshInformation(STUDIO, TRAILHEAD).getOrThrow().contact
        texts.saveInformation(account, TRAILHEAD, contact?.copy(phone = ""), "beta@northwind.example", "A walk").getOrThrow()
        group.state.until { it.isInformationComplete == false }
        group.addBuild()
        assertEquals(GroupSheet.InformationRequired, group.state.until { it.sheet != null }.sheet)
    }

    @Test
    fun aBuildIsSentWithWhatToTest() = demoTest {
        val build = home()
            .state.value.builds
            .first { it.processingState == "VALID" && !it.isExpired }
        val form = keep(koin.get<SubmitBuildViewModel> { parametersOf(STUDIO, build.id) })
        form.state.until { !it.isLoading }
        form.text.state.setTextAndPlaceCursorAtEnd("")
        form.submit()
        assertNotNull(form.text.error)
        form.text.state.setTextAndPlaceCursorAtEnd("The new map")
        form.submit()
        form.submit()
        form.state.until { it.isDone }
        assertEquals(1, tracker.count(AnalyticsAction.SUBMIT_BUILD_FOR_BETA_REVIEW))
        val sent = koin.get<AppStoreTestFlightRepository>().build(STUDIO, build.id).getOrThrow()
        assertEquals("WAITING_FOR_BETA_REVIEW", sent.build.externalBuildState)
        assertEquals("The new map", sent.localizations.single { it.locale == "en-US" }.whatsNew)
    }

    // All builds

    @Test
    fun aBuildExpiresOnceEverywhere() = demoTest {
        val home = home()
        val build = home.state.value.builds
            .first { !it.isExpired }
        val all = builds()
        all.askToExpire(build)
        all.confirmExpiry()
        all.confirmExpiry()
        all.state.until { state -> state.builds.first { it.id == build.id }.isExpired }
        home.state.until { state -> state.builds.first { it.id == build.id }.isExpired }
        all.isWriting.until { !it }
        assertEquals(1, tracker.count(AnalyticsAction.EXPIRE_BUILD))
    }

    @Test
    fun theFilterKeepsOnePlatform() = demoTest {
        val list = builds(AppPlatform.IOS)
        assertTrue(
            list.state.value.builds
                .all { it.platform == "IOS" },
        )
        list.filter(null)
        val state = list.state.until { it.platform == null && it.load.hasContent }
        assertTrue(AppPlatform.IOS in state.platforms)
    }

    @Test
    fun versionsAreNumbersAndNotTexts() {
        val builds = listOf("2.9.0", null, "2.10.0", "2.9").mapIndexed { index, version ->
            BuildModel(id = "$index", version = "$index", marketingVersion = version)
        }
        assertEquals(listOf("2.10.0", "2.9.0", "2.9", null), builds.byVersion().map { it.version })
    }

    // Testers

    @Test
    fun aTesterNeedsAnAddress() = demoTest {
        val form = newTester(EXTERNAL)
        form.email.state.setTextAndPlaceCursorAtEnd("nora")
        form.invite()
        assertNotNull(form.email.error)
        form.email.state.setTextAndPlaceCursorAtEnd("nora@northwind.example")
        form.invite()
        form.state.until { it.result != null }
        testers(EXTERNAL).state.until { state -> state.testers.any { it.email == "nora@northwind.example" } }
    }

    @Test
    fun aTesterIsRemovedAfterAYes() = demoTest {
        val list = testers(PARTNERS)
        val tester = list.state.value.testers
            .first()
        list.askToRemove(tester)
        list.confirmRemoval()
        list.state.until { state -> state.testers.none { it.id == tester.id } }
    }

    @Test
    fun aFileInvitesOnlyWhoIsNew() = demoTest {
        val known = testers(PARTNERS)
            .state.value.testers
            .first()
            .email
            .orEmpty()
        val form = newTester(PARTNERS)
        form.open("First name,Last name,Email\nA,B,${known.uppercase()}\nNora,Vale,nora@northwind.example\n".encodeToByteArray())
        val import = assertNotNull(form.state.until { it.import != null }.import)
        assertEquals(2, import.rows.size)
        assertEquals(listOf("nora@northwind.example"), import.new.map { it.email })
        form.startImport()
        form.startImport()
        form.state.until { it.result != null }
        val people = testers(PARTNERS).state.value.testers
        assertEquals(1, people.count { it.email == "nora@northwind.example" })
        assertEquals(1, tracker.count(AnalyticsAction.IMPORT_TESTERS))
    }

    @Test
    fun aStoppedImportKeepsWhoWasInvited() = demoTest {
        val form = newTester(PARTNERS)
        val lines = (1..5).joinToString("\n") { "Person,$it,p$it@northwind.example" }
        form.open(lines.encodeToByteArray())
        form.state.until { it.import != null }
        form.startImport()
        form.state.until { (it.import?.done ?: 0) > 0 }
        form.stopImport()
        form.state.until { it.result != null }
        val invited = testers(PARTNERS)
            .state.value.testers
            .count { it.email.orEmpty().startsWith("p") && it.firstName == "Person" }
        assertTrue(invited in 1..4, "$invited")
    }

    @Test
    fun anUnreadableFileIsAProblem() = demoTest {
        val form = newTester(PARTNERS)
        form.open(null)
        assertNotNull(form.problem.value)
    }

    @Test
    fun aFileIsReadAsSpreadsheetsWriteIt() {
        val content = "\uFEFFfirst,last,E-mail\n\"Vale, Jr\",\"No \"\"N\"\" ra\",nora@northwind.example\n" +
            "x,y\n,,bad\nAgain,Again,NORA@northwind.example\n"
        assertEquals(
            listOf(TesterRow("Vale, Jr", "No \"N\" ra", "nora@northwind.example")),
            TesterCsv.parse(content.encodeToByteArray()),
        )
        val latin = "Jos\u00e9,Lima,jose@northwind.example".toByteArray(Charsets.ISO_8859_1)
        assertEquals("Jos\u00e9", TesterCsv.parse(latin).single().firstName)
    }

    @Test
    fun peopleOfTheTeamAreAddedOnce() = demoTest {
        testers(INTERNAL)
        val picker = keep(koin.get<MembersViewModel> { parametersOf(STUDIO, INTERNAL) })
        val state = picker.state.until { !it.isLoading }
        assertTrue(state.members.any { it.isInGroup })
        picker.invite()
        assertNotNull(picker.state.value.failure)
        val new = state.members.first { !it.isInGroup }.member
        picker.toggle(new.id)
        picker.invite()
        picker.state.until { it.result != null }
        testers(INTERNAL).state.until { list -> list.testers.count { it.email == new.username } == 1 }
    }

    // Test information

    @Test
    fun theInformationIsCheckedBeforeItIsSent() = demoTest {
        val editor = keep(koin.get<TestInformationViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        editor.state.until { !it.isLoading }
        val form = editor.form
        form.phone.state.setTextAndPlaceCursorAtEnd("555")
        form.password.state.setTextAndPlaceCursorAtEnd("")
        editor.save()
        assertNotNull(form.phone.error)
        assertNotNull(form.password.error)
        assertEquals(0, tracker.count(AnalyticsAction.UPDATE_BETA_APP_REVIEW_INFO))

        form.isSignInRequired = false
        form.phone.state.setTextAndPlaceCursorAtEnd("+1 (415) 555-0142")
        form.description.state.setTextAndPlaceCursorAtEnd("Walk")
        editor.save()
        editor.state.until { it.isSaved }
        val saved = koin.get<AppStoreTestFlightRepository>().refreshInformation(STUDIO, TRAILHEAD).getOrThrow()
        assertEquals("Walk", saved.texts?.description)
        assertEquals(false, saved.contact?.isDemoAccountRequired)
        assertTrue(
            saved.contact
                ?.notes
                .orEmpty()
                .isNotEmpty(),
            "the notes are not shown and stay",
        )
    }

    private companion object {
        const val INTERNAL = "group-trailhead-internal"
        const val EXTERNAL = "group-trailhead-external"
        const val PARTNERS = "group-trailhead-partners"
    }
}
