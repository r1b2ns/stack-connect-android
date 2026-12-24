package one.zerosixteen.stackconnect.feature.googleplay

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionPreset
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cant_make_this_change
import one.zerosixteen.stackconnect.core.resources.this_person_already_has_access_to_this
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.feature.googleplay.users.InviteViewModel
import one.zerosixteen.stackconnect.feature.googleplay.users.UserViewModel
import one.zerosixteen.stackconnect.feature.googleplay.users.UsersViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UsersTest {
    private fun Demo.users() = keep(UsersViewModel(NORTHWIND, koin.get(), tracker))

    private suspend fun UsersViewModel.loaded() = state.until { it.users.isNotEmpty() && !it.isSyncing }

    private suspend fun UsersViewModel.row(name: String) = loaded().users.first { it.email.startsWith(name) }

    private suspend fun Demo.stored() = koin
        .get<PlayUserRepository>()
        .observe(NORTHWIND)
        .first()
        ?.users
        .orEmpty()

    @Test
    fun theDeveloperIdIsAskedForOnce() = demoTest(FakeDataMode(isEnabled = true, playDeveloperId = "")) {
        val model = users()
        val asked = model.state.until { it.developerId != null }
        assertFalse(asked.canInvite)
        model.developerId.setTextAndPlaceCursorAtEnd("developers/12ab")
        model.saveDeveloperId()
        assertFalse(model.state.until { it.developerId?.fieldError != null }.canInvite)
        model.developerId.setTextAndPlaceCursorAtEnd("https://play.google.com/console/u/0/developers/4829103756618820931/app-list")
        model.saveDeveloperId()
        val _ = model.state.until { it.developerId == null && it.users.isNotEmpty() }
    }

    @Test
    fun theAppNeverLocksItselfOut() = demoTest {
        val model = users()
        val own = model.row("play-publisher")
        var isAsked = false
        model.refuses(PlayUsersAccess::refusalToRemove, own) { isAsked = true }
        val problem = model.problem.until { it != null }
        assertEquals(UiText.of(Res.string.cant_make_this_change), problem?.title)
        assertFalse(isAsked)
    }

    @Test
    fun somebodyIsRemovedOnce() = demoTest {
        var deletes = 0
        answer { real ->
            object : PlayConnection by real {
                override suspend fun deleteUser(developerId: String, email: String): Outcome<Unit> {
                    deletes++
                    return real.deleteUser(developerId, email)
                }
            }
        }
        val model = users()
        val omar = model.row("omar")
        model.remove(omar)
        model.remove(omar)
        val _ = model.state.until { state -> state.users.none { it.email == omar.email } }
        val _ = model.isWriting.until { !it }
        // The row was still on its way out.
        model.remove(omar)
        val _ = model.isWriting.until { !it }
        assertEquals(1, deletes)
    }

    @Test
    fun anExpiredInvitationIsSentAgain() = demoTest {
        val model = users()
        val joana = model.row("joana")
        assertTrue(joana.canResend)
        model.resend(joana)
        val _ = model.state.until { state -> state.users.any { it.email == joana.email && !it.canResend } }
    }

    @Test
    fun anInvitationNeedsAnAddressAndSomethingToDo() = demoTest {
        val list = users()
        val dana = list.row("dana").email
        val model = keep(InviteViewModel(NORTHWIND, koin.get(), tracker))
        model.send()
        assertTrue(model.state.value.emailError != null)
        assertTrue(model.state.value.isAccessMissing)

        model.choose(PlayPermissionPreset.SUPPORT)
        assertEquals(PlayPermissionPreset.SUPPORT, model.state.value.preset)
        model.email.setTextAndPlaceCursorAtEnd(dana)
        model.send()
        val refused = model.state.until { it.failure != null }
        assertEquals(UiText.of(Res.string.this_person_already_has_access_to_this), refused.failure?.text)
        val _ = model.isWriting.until { !it }

        model.email.setTextAndPlaceCursorAtEnd("noor@northwind.example")
        model.send()
        val _ = model.state.until { it.done != null }
        assertTrue(stored().any { it.email == "noor@northwind.example" })
    }

    @Test
    fun permissionsAreSavedTogetherAndAppsOneByOne() = demoTest {
        val list = users()
        val omar = list.row("omar").email
        val model = keep(UserViewModel(NORTHWIND, omar, koin.get(), tracker))
        val before = model.state.until { it.user != null }
        assertTrue(before.canEdit)
        assertFalse(model.hasChanges)
        model.allow(listOf("CAN_REPLY_TO_REVIEWS_GLOBAL"))
        assertTrue(model.hasChanges)
        model.save()
        val _ = model.isWriting.until { !it }
        assertFalse(model.hasChanges)
        assertTrue("CAN_REPLY_TO_REVIEWS_GLOBAL" in stored().first { it.email == omar }.developerAccountPermissions)

        var isDone = false
        model.saveGrant(GooglePlayGrantModel(LEDGER, listOf("CAN_MANAGE_TRACK_APKS"))) { isDone = true }
        val _ = model.state.until { state -> state.user?.grants?.any { it.packageName == LEDGER } == true }
        val _ = model.isWriting.until { !it }
        assertTrue(isDone)
        model.removeGrant(LEDGER)
        val _ = model.state.until { state -> state.user?.grants?.none { it.packageName == LEDGER } == true }
    }
}
