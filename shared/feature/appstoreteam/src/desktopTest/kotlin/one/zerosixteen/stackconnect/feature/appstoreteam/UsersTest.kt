package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.semantics.role
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.feature.appstoreteam.users.AccessDraft
import one.zerosixteen.stackconnect.feature.appstoreteam.users.InviteViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserSheet
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.toUserProblem
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UsersTest {
    private fun Demo.list() = keep(koin.get<UsersViewModel> { parametersOf(STUDIO) })

    private suspend fun Demo.user(firstName: String): UserModel =
        list()
            .state
            .until { it.users.isNotEmpty() }
            .users
            .first { it.firstName == firstName }

    private suspend fun Demo.detail(firstName: String): UserDetailViewModel {
        val id = user(firstName).id
        return keep(koin.get<UserDetailViewModel> { parametersOf(STUDIO, id) }).also { it.state.until { state -> state.user != null } }
    }

    @Test
    fun theFilterFindsEveryRoleOfAPerson() = demoTest {
        val list = list()
        val all = list.state.until { it.users.isNotEmpty() }
        assertEquals(all.users.sortedBy { it.displayName.lowercase() }, all.users)
        list.filter("ACCESS_TO_REPORTS")
        val shown = list.state.until { it.role != null }.shown
        assertTrue(shown.any { it.firstName == "Priya" }, "the second role counts too")
        assertTrue(shown.size < all.users.size)
    }

    @Test
    fun aPersonIsRemovedOnceAfterAYes() = demoTest {
        val list = list()
        val omar = user("Omar")
        list.askToRemove(omar)
        list.confirmRemoval()
        list.confirmRemoval()
        list.state.until { state -> state.users.none { it.id == omar.id } }
        list.isWriting.until { !it }
        assertEquals(1, tracker.count(AnalyticsAction.DELETE_USER))
    }

    @Test
    fun whoOnlyLooksChangesNothing() = demoTest {
        setRules { it.copy(users = listOf(AccountPermission.VIEW)) }
        val state = list().state.until { it.users.isNotEmpty() }
        assertFalse(state.canInvite || state.canRemove)
        val detail = detail("Priya").state.until { it.user != null }
        assertFalse(detail.canEdit || detail.canEditRole || detail.canRemove)
    }

    @Test
    fun theAccountHolderKeepsTheRoleAndStays() = demoTest {
        val state = detail("Avery").state.value
        assertTrue(state.canEdit)
        assertFalse(state.canEditRole || state.canRemove)
    }

    @Test
    fun anInvitationIsOnlyCancelled() = demoTest {
        val state = detail("Elena").state.value
        assertFalse(state.canEdit || state.canEditRole)
        assertTrue(state.canRemove)
        assertNull(state.visibleApps)
    }

    @Test
    fun aClosedSheetChangesNothing() = demoTest {
        val detail = detail("Lukas")
        detail.open(UserSheet.ROLE)
        detail.pick("FINANCE")
        detail.closeSheet()
        detail.open(UserSheet.ACCESS)
        val draft = detail.state.until { it.sheet == UserSheet.ACCESS }.draft
        assertEquals("DEVELOPER", draft.role)
        assertTrue(draft.isProvisioningAllowed)
    }

    @Test
    fun theAccessOfAPersonKeepsTheirOtherRoles() = demoTest {
        val detail = detail("Priya")
        detail.open(UserSheet.ACCESS)
        detail.change { it.toggle("CREATE_APPS") }
        detail.saveAccess()
        val user = detail.state.until { "CREATE_APPS" in it.user?.roles.orEmpty() && it.sheet == null }.user
        assertEquals(setOf("APP_MANAGER", "ACCESS_TO_REPORTS", "CREATE_APPS"), user?.roles?.toSet())
    }

    @Test
    fun aRoleTheAppDoesNotKnowIsNotTakenAway() {
        val user = UserModel("u1", roles = listOf("SOME_NEW_ROLE"), allAppsVisible = true)
        assertEquals(listOf("SOME_NEW_ROLE"), AccessDraft.of(user).copy(seesAllApps = false).compose())
    }

    @Test
    fun aNewRoleDropsWhatItCannotHave() = demoTest {
        val detail = detail("Priya")
        detail.open(UserSheet.ROLE)
        assertTrue(
            detail.state
                .until { it.sheet != null }
                .draft.hasSeveralRoles,
        )
        detail.pick("FINANCE")
        detail.saveRole()
        val user = detail.state.until { it.user?.roles == listOf("FINANCE") }.user
        assertEquals(false, user?.provisioningAllowed)
    }

    @Test
    fun theAppsOfAPersonAreReplaced() = demoTest {
        val detail = detail("Lukas")
        val before = detail.state.until { it.visibleApps?.isLoading == false }.visibleApps
        assertEquals(setOf(LEDGER, "6479201105"), before?.selected)
        detail.open(UserSheet.APPS)
        detail.toggleApp(TRAILHEAD)
        detail.toggleApp(LEDGER)
        detail.saveApps()
        detail.state.until { it.visibleApps?.selected == setOf(TRAILHEAD, "6479201105") }
    }

    @Test
    fun anInvitationNeedsAPersonAndARole() = demoTest {
        val invite = keep(koin.get<InviteViewModel> { parametersOf(STUDIO) })
        invite.email.state.setTextAndPlaceCursorAtEnd("nora")
        invite.send()
        assertNotNull(invite.email.error)
        assertNotNull(invite.firstName.error)
        assertNotNull(invite.state.value.roleError)
        assertEquals(0, tracker.count(AnalyticsAction.INVITE_USER))

        invite.email.state.setTextAndPlaceCursorAtEnd("nora@northwind.example")
        invite.firstName.state.setTextAndPlaceCursorAtEnd("Nora")
        invite.lastName.state.setTextAndPlaceCursorAtEnd("Vale")
        invite.pick("DEVELOPER")
        invite.send()
        assertTrue(invite.state.until { it.isDone || it.error != null }.isDone)
        invite.isWriting.until { !it }
        invite.send()
        assertFalse(invite.isWriting.value)
        assertEquals(1, tracker.count(AnalyticsAction.INVITE_USER))
        val list = list()
        list.refresh()
        list.state.until { state -> state.users.any { it.email == "nora@northwind.example" && it.isPending } }
    }

    @Test
    fun aRefusedInvitationStaysInTheForm() = demoTest {
        val invite = keep(koin.get<InviteViewModel> { parametersOf(STUDIO) })
        listOf(invite.email to "mateus.rocha@northwind.example", invite.firstName to "M", invite.lastName to "R")
            .forEach { (field, text) -> field.state.setTextAndPlaceCursorAtEnd(text) }
        invite.pick("SALES")
        invite.send()
        assertNotNull(invite.state.until { it.error != null }.error)
    }

    @Test
    fun aKeyWithoutTheRightsLeadsToAnAdmin() {
        assertTrue(AppError.Forbidden().toUserProblem(isRemoval = true).asksAdmin)
        assertFalse(AppError.Offline().toUserProblem().asksAdmin)
    }
}
