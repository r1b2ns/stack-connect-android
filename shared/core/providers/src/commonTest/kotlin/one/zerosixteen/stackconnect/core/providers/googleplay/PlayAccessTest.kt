package one.zerosixteen.stackconnect.core.providers.googleplay

import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess.Refusal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class PlayAccessTest {
    private val app = "com.example.app"
    private val account = AccountModel("play", "Play", ProviderType.GOOGLE_PLAY, Instant.DISTANT_PAST, AccountRules.full)
    private val scoped = account.copy(appsBundles = listOf(app))
    private val self = GooglePlayUserModel("sa@x.iam.gserviceaccount.com", accessStateRaw = "ACCESS_GRANTED")
    private val user =
        GooglePlayUserModel("dana@example.com", accessStateRaw = "ACCESS_GRANTED", grants = listOf(GooglePlayGrantModel(app)))

    private fun flags(isOn: Boolean) = FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(isOn, FlagSource.DEFAULT) })

    @Test
    fun releasesNeedTheFlagTheAppAndThePermission() {
        val viewer = account.copy(rules = AccountRules(version = listOf(AccountPermission.EDIT)))
        assertNull(playReleaseWriteDenial(PlayReleaseWrite.ADD, account, app, flags(true)))
        assertNotNull(playReleaseWriteDenial(PlayReleaseWrite.EDIT, account, app, flags(false)))
        assertNotNull(playReleaseWriteDenial(PlayReleaseWrite.EDIT, scoped, "com.example.other", flags(true)))
        assertNull(playReleaseWriteDenial(PlayReleaseWrite.EDIT, viewer, app, flags(true)))
        assertNotNull(playReleaseWriteDenial(PlayReleaseWrite.ADD, viewer, app, flags(true)))
    }

    @Test
    fun nobodyRemovesTheLoginTheAppUses() {
        val access = PlayUsersAccess(account, "SA@x.iam.gserviceaccount.com")
        assertEquals(Refusal.SELF_PROTECTED, access.refusalToRemove(self))
        assertEquals(Refusal.SELF_PROTECTED, access.refusalToRemoveAdmin(self))
        assertNull(access.refusalToEdit(self))
        assertNull(access.refusalToRemove(user))
    }

    @Test
    fun aSharedAccountStaysInsideItsApps() {
        val access = PlayUsersAccess(scoped, null)
        assertNull(access.refusalToRemove(user))
        assertNull(access.refusalToGrant(user, app))
        assertEquals(Refusal.OUTSIDE_SCOPE, access.refusalToGrant(user, "com.example.other"))
        assertEquals(Refusal.OUTSIDE_SCOPE, access.refusalToEditAccountPermissions(user))
        assertEquals(Refusal.OUTSIDE_SCOPE, access.refusalToRemove(user.copy(partial = true)))
        assertEquals(Refusal.OUTSIDE_SCOPE, access.refusalToRemove(user.copy(developerAccountPermissions = listOf("X"))))
        assertEquals(Refusal.OUTSIDE_SCOPE, access.refusalToRemove(user.copy(grants = listOf(GooglePlayGrantModel("com.example.other")))))
    }

    @Test
    fun onlyAnExpiredInvitationIsSentAgain() {
        val access = PlayUsersAccess(account, null)
        assertEquals(Refusal.NOT_PERMITTED, access.refusalToResend(user))
        assertNull(access.refusalToResend(user.copy(accessStateRaw = "INVITATION_EXPIRED")))
    }

    @Test
    fun permissionsContainEachOther() {
        val catalog = PlayPermissionCatalog
        val reply = assertNotNull(catalog.find("CAN_REPLY_TO_REVIEWS"))
        assertEquals(PlayPermissionState.IMPLIED, catalog.accountState(reply, listOf(GOOGLE_PLAY_ADMIN_PERMISSION)))
        assertEquals(PlayPermissionState.ON, catalog.accountState(reply, listOf("CAN_REPLY_TO_REVIEWS_GLOBAL")))
        assertEquals(PlayPermissionState.IMPLIED, catalog.accountState(catalog.viewAppInformation, listOf("CAN_REPLY_TO_REVIEWS_GLOBAL")))
        assertEquals(PlayPermissionState.IMPLIED, catalog.appState(reply, emptyList(), listOf("CAN_REPLY_TO_REVIEWS_GLOBAL")))
        assertEquals(PlayPermissionState.IMPLIED, catalog.appState(reply, listOf(PlayPermissionCatalog.APP_ADMIN), emptyList()))
        assertEquals(PlayPermissionState.ON, catalog.appState(catalog.manageUsers, listOf(PlayPermissionCatalog.APP_ADMIN), emptyList()))
        assertEquals(PlayPermissionState.OFF, catalog.appState(reply, emptyList(), emptyList()))
    }

    @Test
    fun editingKeepsWhatIsNotKnown() {
        val catalog = PlayPermissionCatalog
        val level = PlayPermissionLevel.ACCOUNT
        val values = listOf("CAN_SEE_ALL_APPS", "CAN_DO_NEW_THINGS_GLOBAL")
        assertEquals(listOf("CAN_DO_NEW_THINGS_GLOBAL"), catalog.unknownValues(values))
        assertEquals("Do new things", PlayPermissionCatalog.readable("CAN_DO_NEW_THINGS_GLOBAL"))
        assertEquals(values.drop(1), catalog.set(catalog.viewAppInformation, false, values, level))
        assertEquals(
            listOf("CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL", "CAN_MANAGE_ORDERS_GLOBAL"),
            catalog.normalized(listOf("CAN_MANAGE_ORDERS_GLOBAL", "CAN_MANAGE_ORDERS_GLOBAL"), level),
        )
        assertTrue(
            catalog
                .grouped(PlayPermissionLevel.APP)
                .values
                .flatten()
                .none { it.appValue == null },
        )
    }

    @Test
    fun presetsAreRecognized() {
        PlayPermissionPreset.entries.forEach { preset ->
            preset.accountPermissions?.let { assertEquals(preset, PlayPermissionPreset.matching(it.reversed())) }
        }
        assertEquals(PlayPermissionPreset.SUPPORT, PlayPermissionPreset.matching(listOf("CAN_REPLY_TO_REVIEWS_GLOBAL")))
        assertEquals(PlayPermissionPreset.CUSTOM, PlayPermissionPreset.matching(listOf("CAN_EDIT_GAMES_GLOBAL")))
    }
}
