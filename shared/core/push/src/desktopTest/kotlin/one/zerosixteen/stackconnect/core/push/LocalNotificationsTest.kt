package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginStatus
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.local.AccountExpiryNotifications
import one.zerosixteen.stackconnect.core.push.local.LocalNotifications
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.channel
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class LocalNotificationsTest {
    private suspend fun PushDemo.endsIn(time: Duration?) {
        val account = account(APP_STORE).copy(expirationDate = time?.let { Clock.System.now() + it })
        koin.get<StackDatabase>().accountDao().save(account.toEntity())
    }

    private suspend fun PushDemo.sync(mode: SyncMode = SyncMode.LIGHTWEIGHT) =
        koin.get<AccountExpiryNotifications>().run(mode, SyncChange())

    @Test
    fun anAccountThatEndsIsToldOnceBeforeAndOnceAfter() = pushTest {
        endsIn(5.days)
        sync()
        assertTrue(notifier.shown.isEmpty())
        endsIn(5.hours)
        sync(SyncMode.FULL)
        assertTrue(notifier.shown.isEmpty(), "the open app has its own sheet")
        repeat(2) { sync() }
        assertEquals(listOf("Account expiring soon"), notifier.shown.map { it.title.resolve() })
        endsIn((-1).hours)
        repeat(2) { sync() }
        assertEquals(
            "Account expired",
            notifier.shown
                .last()
                .title
                .resolve(),
        )
        assertEquals(2, notifier.shown.size)
        assertEquals(PushChannel.ACCOUNTS, notifier.shown.last().channel)
        assertEquals(
            1,
            notifier.shown
                .map { it.tag }
                .distinct()
                .size,
        )
    }

    @Test
    fun aSignInThatExpiredIsToldOnceAndAgainAfterTheNextTime() = pushTest {
        val account = account(PLAY).copy(authMethod = AccountAuthMethod.GOOGLE_SIGN_IN)
        koin.get<StackDatabase>().accountDao().save(account.toEntity())
        koin.get<SecretStore>().writeObject(SecretKeys.credentials(PLAY), GooglePlayCredentials("", googleLoginId = "login"))
        val login = GoogleLoginStatus(koin.get())
        sync()
        assertTrue(notifier.shown.isEmpty())
        login.markExpired("login")
        repeat(2) { sync() }
        assertEquals(
            "The sign-in expired",
            notifier.shown
                .single()
                .title
                .resolve(),
        )
        login.markValid("login")
        sync()
        login.markExpired("login")
        sync()
        assertEquals(2, notifier.shown.size)
    }

    @Test
    fun whatThePushServiceTellsIsNotToldTwice() = pushTest {
        val changes = listOf("6479201102" to "Ledger", "6479201101" to "Trailhead").map { (id, name) ->
            SyncChange.StatusChange(APP_STORE, id, name, AppStoreState.IN_REVIEW)
        }
        koin.get<AppStorePush>().enable(account(APP_STORE), PushHookApp("6479201102", "Ledger"))
        val local = koin.get<LocalNotifications>()
        val left = local.withoutPushed(changes)
        assertEquals(listOf("6479201101"), left.map { it.appId })
        local.show(SyncChange(statusChanges = left))
        val shown = notifier.shown.single()
        assertEquals("Trailhead", shown.title.resolve())
        assertEquals(DeepLink.App(APP_STORE, "6479201101").url, shown.link)
    }

    @Test
    fun manyChangesAreOneNotification() = pushTest {
        val changes = List(7) { SyncChange.StatusChange(APP_STORE, "$it", "App $it", AppStoreState.IN_REVIEW) }
        val reviews = List(3) { SyncChange.NewReview(APP_STORE, "1", "App 1", "r$it") }
        koin.get<LocalNotifications>().show(SyncChange(statusChanges = changes, newReviews = reviews))
        assertEquals(2, notifier.shown.size)
        assertEquals(
            6,
            notifier.shown
                .first()
                .lines.size,
        )
        assertTrue(
            "2" in notifier.shown
                .first()
                .lines
                .last()
                .resolve(),
        )
        assertEquals(
            listOf("App 1 — 3 new reviews"),
            notifier.shown
                .last()
                .lines
                .map { it.resolve() },
        )
    }
}
