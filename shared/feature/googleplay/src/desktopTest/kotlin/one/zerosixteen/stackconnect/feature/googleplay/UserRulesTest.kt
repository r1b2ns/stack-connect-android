package one.zerosixteen.stackconnect.feature.googleplay

import one.zerosixteen.stackconnect.core.model.GOOGLE_PLAY_ADMIN_PERMISSION
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionGroup
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_two_and_more
import one.zerosixteen.stackconnect.core.resources.reply_to_reviews
import one.zerosixteen.stackconnect.feature.googleplay.list.Opened
import one.zerosixteen.stackconnect.feature.googleplay.users.UserFilter
import one.zerosixteen.stackconnect.feature.googleplay.users.firstExpiry
import one.zerosixteen.stackconnect.feature.googleplay.users.inOrder
import one.zerosixteen.stackconnect.feature.googleplay.users.isEmail
import one.zerosixteen.stackconnect.feature.googleplay.users.permissionWords
import one.zerosixteen.stackconnect.feature.googleplay.users.pickerMillis
import one.zerosixteen.stackconnect.feature.googleplay.users.startOfDay
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What the list and the forms about people say. */
class UserRulesTest {
    private fun user(email: String, state: String = "ACCESS_GRANTED", vararg permissions: String) =
        GooglePlayUserModel(email, accessStateRaw = state, developerAccountPermissions = permissions.toList())

    @Test
    fun peopleComeBeforeInvitationsAndServiceAccounts() {
        val users = listOf(
            user("ci@demo.iam.example"),
            user("zoe@example.com", "INVITATION_EXPIRED"),
            user("kai@example.com", "INVITED"),
            user("omar@example.com"),
            user("dana@example.com"),
        )
        assertEquals(listOf("dana", "omar", "kai", "zoe", "ci"), users.inOrder().map { it.email.substringBefore('@') })
    }

    @Test
    fun aFilterShowsItsPeople() {
        val admin = user("dana@example.com", "ACCESS_GRANTED", GOOGLE_PLAY_ADMIN_PERMISSION)
        val expired = user("lena@example.com", "ACCESS_EXPIRED")
        assertEquals(listOf(UserFilter.ALL, UserFilter.ADMINS), UserFilter.entries.filter { it.shows(admin) })
        assertEquals(listOf(UserFilter.ALL, UserFilter.EXPIRED), UserFilter.entries.filter { it.shows(expired) })
    }

    @Test
    fun permissionsAreToldShortly() {
        fun words(vararg values: String) = permissionWords(values.toList(), PlayPermissionLevel.ACCOUNT)
        assertNull(words())
        assertEquals(PlayPermissionCatalog.adminName, words(GOOGLE_PLAY_ADMIN_PERMISSION, "CAN_MANAGE_ORDERS_GLOBAL"))
        // Seeing the app comes with everything else.
        assertEquals(
            UiText.of(Res.string.reply_to_reviews),
            words("CAN_VIEW_NON_FINANCIAL_DATA_GLOBAL", "CAN_REPLY_TO_REVIEWS_GLOBAL"),
        )
        assertEquals(
            UiText.of(
                Res.string.android_play_two_and_more,
                PlayPermissionGroup.RELEASES.title,
                PlayPermissionGroup.STORE_PRESENCE.title,
                1,
            ),
            words("CAN_MANAGE_ORDERS_GLOBAL", "CAN_MANAGE_PUBLIC_LISTING_GLOBAL", "CAN_MANAGE_PUBLIC_APKS_GLOBAL"),
        )
        assertEquals(UiText.Plain("Do new things"), words("CAN_DO_NEW_THINGS_GLOBAL"))
    }

    @Test
    fun anExpiryIsTheStartOfTheDayHere() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val picked = Instant.parse("2027-03-10T00:00:00Z").toEpochMilliseconds()
        assertEquals(Instant.parse("2027-03-10T03:00:00Z"), startOfDay(picked, zone))
        assertEquals(picked, pickerMillis(startOfDay(picked, zone), zone))
        assertEquals(Instant.parse("2027-03-23T03:00:00Z"), firstExpiry(Instant.parse("2026-12-23T23:30:00Z"), zone))
    }

    @Test
    fun anAddressNeedsANameAndADomain() {
        assertTrue(isEmail("kai@example.com"))
        listOf("", "kai", "kai@example", "kai @example.com", "kai@example.", "a@b@c.com").forEach { assertFalse(isEmail(it), it) }
    }

    @Test
    fun thePaneRemembersWhatItShows() {
        listOf(Opened.App("com.example.app"), Opened.User("kai@example.com")).forEach { assertEquals(it, Opened.of(it.key)) }
    }
}
