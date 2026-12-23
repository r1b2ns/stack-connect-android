package one.zerosixteen.stackconnect.feature.now.homescreen

import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.HomeWidgetGroup
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.PlayAppReleases
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import java.util.Locale
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class HomeScreenCardsTest {
    private val language = Locale.getDefault()
    private val zone = TimeZone.getDefault()
    private val now = Instant.parse("2026-01-15T12:00:00Z")
    private val apple = AccountModel("a", "Northwind Labs", ProviderType.APPLE, createdAt = now)
    private val firebase = AccountModel("f", "Northwind Labs", ProviderType.FIREBASE, createdAt = now)

    @BeforeTest
    fun inEnglish() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @AfterTest
    fun backToTheLanguage() {
        Locale.setDefault(language)
        TimeZone.setDefault(zone)
    }

    private fun card(kind: HomeWidgetKind, data: NowData, project: ChosenProject? = null, syncedAt: Instant? = now) =
        runBlocking { cardOf(kind, HomeScreenData(data, syncedAt), project) }

    private fun data(vararg accounts: AccountModel) = NowData(now, accounts.associateBy { it.id })

    private fun app(index: Int, state: AppStoreState = AppStoreState.IN_REVIEW, name: String = "App $index") = AppModel(
        id = "$index",
        name = name,
        bundleId = "com.northwind.app$index",
        accountId = apple.id,
        platformVersions = listOf(AppPlatformVersion("IOS", state, "1.$index", id = "v$index")),
    )

    private val HomeScreenCard.message get() = (body as HomeScreenBody.Message).text

    @Test
    fun withoutAnAccountAWidgetAsksForOneAndTheTapIsCountedApart() {
        for (kind in HomeWidgetGroup.STORES.kinds) {
            val card = card(kind, data())
            assertEquals("Open StackConnect to connect your account", card.message)
            assertEquals("stackconnect://home?source=widget_connect_account", (card.tap as HomeScreenTap.Open).url)
        }
        val card = card(HomeWidgetKind.FIREBASE_STABILITY, data(apple))
        assertEquals("Connect a Firebase account in StackConnect", card.message)
        assertEquals("stackconnect://home?source=widget_connect_account", (card.tap as HomeScreenTap.Open).url)
    }

    @Test
    fun anAccountWithNothingToShowIsNotAMissingAccount() {
        assertEquals("No apps in review", card(HomeWidgetKind.IN_REVIEW, data(apple)).message)
        assertEquals("Nothing awaiting release", card(HomeWidgetKind.AWAITING_RELEASE, data(apple)).message)
        val reviews = card(HomeWidgetKind.RECENT_REVIEWS, data(apple))
        assertEquals("Reviews will appear after the next sync", reviews.message)
        assertEquals("stackconnect://reviews?source=widget", (reviews.tap as HomeScreenTap.Open).url)
    }

    @Test
    fun aListKeepsTwelveRowsAndSaysHowManyAreLeft() {
        val card = card(HomeWidgetKind.IN_REVIEW, data(apple).copy(apps = List(14, ::app)))
        val body = card.body as HomeScreenBody.Releases
        assertEquals(12, body.rows.size)
        assertEquals("+2 more", body.more)
        assertEquals("14 apps", card.count)
        assertEquals(
            "stackconnect://app/a/0?source=widget",
            body.rows
                .first()
                .open.url,
        )
        val short = card(HomeWidgetKind.IN_REVIEW, data(apple).copy(apps = List(12, ::app)))
        assertNull((short.body as HomeScreenBody.Releases).more)
    }

    @Test
    fun aReleaseThatGoesOutSaysHowFarItIs() {
        val apps = listOf(app(1, AppStoreState.READY_FOR_SALE), app(2, AppStoreState.READY_FOR_SALE))
        val releases = mapOf(
            "v1" to PhasedReleaseModel("p1", PhasedReleaseStatus.ACTIVE, currentDayNumber = 3),
            "v2" to PhasedReleaseModel("p2", PhasedReleaseStatus.PAUSED, currentDayNumber = 5),
        )
        val card = card(HomeWidgetKind.AWAITING_RELEASE, data(apple).copy(apps = apps, phasedReleases = releases))
        val (active, paused) = (card.body as HomeScreenBody.Releases).rows
        assertEquals(ProgressItem(3f / 7, ProgressItem.Kind.PHASED, "Day 3 of 7"), active.progress)
        assertEquals(ProgressItem(5f / 7, ProgressItem.Kind.STOPPED, "Day 5 of 7"), paused.progress)
        assertEquals(PlatformGlyph.APPLE, active.platform)
        assertEquals("1.1", active.version)
    }

    @Test
    fun fiveReviewsShowEachWithItsTitleOrElseItsText() {
        fun review(id: Int, title: String?, reply: String?) = ReviewEntry(
            CustomerReviewModel("$id", rating = 4, title = title, body = "Body", responseBody = reply, appId = "1"),
            ProviderType.APPLE,
            apple.id,
            "1",
            "Trailhead",
            iconUrl = null,
            NowPlatform.IOS,
        )
        val reviews = listOf(review(0, "Title", "Thanks"), review(1, " ", null)) + List(5) { review(it + 2, null, null) }
        val rows = (card(HomeWidgetKind.RECENT_REVIEWS, data(apple).copy(reviews = reviews)).body as HomeScreenBody.Reviews).rows
        assertEquals(5, rows.size)
        assertEquals(listOf("Title", "Body"), rows.take(2).map { it.text })
        assertEquals(listOf("Replied", null), rows.take(2).map { it.reply })
        assertEquals("4 out of 5 stars", rows.first().rating)
        assertEquals("stackconnect://review/a/1/0?source=widget", rows.first().open.url)
    }

    private val metrics = FirebaseMetrics(
        updatedAt = now - 1.hours,
        realtimeTotal = 1_234,
        realtimePerMinute = List(30) { it.toLong() },
        daily = 1_436,
        monthly = 15_870,
        dailySeries = listOf(1, 2),
        crashFreeRate = 0.99999,
    )
    private val projects = listOf(
        FirebaseProjectNumbers(firebase.id, "alpha", "Alpha", firebase.name, metrics),
        FirebaseProjectNumbers(firebase.id, "beta", "Beta", firebase.name),
        FirebaseProjectNumbers(firebase.id, "gamma", "Gamma", firebase.name, needsAccess = true),
        FirebaseProjectNumbers(firebase.id, "delta", "Delta", firebase.name, FirebaseMetrics(now - 3.days)),
    )
    private val google = data(firebase).copy(firebaseProjects = projects)

    @Test
    fun aFirebaseWidgetShowsTheFirstProjectUntilOneIsChosen() {
        val realtime = card(HomeWidgetKind.FIREBASE_REALTIME, google)
        assertEquals("Alpha", realtime.subject)
        assertEquals("1,234", (realtime.body as HomeScreenBody.Realtime).total)
        assertEquals("stackconnect://analytics/f/alpha?source=widget", (realtime.tap as HomeScreenTap.Open).url)
        val none = card(HomeWidgetKind.FIREBASE_REALTIME, data(firebase))
        assertEquals("Tap to choose a project", none.message)
        assertEquals(HomeScreenTap.ChooseProject, none.tap)
    }

    @Test
    fun aFirebaseWidgetSaysWhyItHasNoNumber() {
        fun chosen(id: String) = card(HomeWidgetKind.FIREBASE_STABILITY, google, ChosenProject(firebase.id, id, "Old name"))
        assertEquals("No data yet — open the app", chosen("beta").message)
        assertEquals("Open StackConnect to grant access", chosen("gamma").message)
        assertEquals("No data available", chosen("delta").message)
        val gone = chosen("omega")
        assertEquals("Project not available", gone.message)
        assertEquals("Old name", gone.subject)
        assertEquals("stackconnect://home?source=widget", (gone.tap as HomeScreenTap.Open).url)
    }

    @Test
    fun theNumbersOfAProjectAreWrittenShortAndNeverBetterThanTheyAre() {
        val users = card(HomeWidgetKind.FIREBASE_ACTIVE_USERS, google).body as HomeScreenBody.ActiveUsers
        assertEquals("1,436", users.daily)
        assertEquals("7d – · 28d 16K", users.others.replace("15.9K", "16K"))
        assertEquals(listOf("Daily", "Weekly", "Monthly"), users.columns.map { it.first })
        assertEquals(2, users.series.size)
        val oneDay = runBlocking { numbers(HomeWidgetKind.FIREBASE_ACTIVE_USERS, metrics.copy(dailySeries = listOf(1))) }
        assertEquals(emptyList(), (oneDay as HomeScreenBody.ActiveUsers).series)
        val stability = card(HomeWidgetKind.FIREBASE_STABILITY, google).body as HomeScreenBody.Stability
        assertEquals("99.99%", stability.rate)
        assertEquals("Healthy", stability.level)
    }

    @Test
    fun oldNumbersCarryADateNotATimeThatLooksLikeToday() {
        fun updated(at: Instant) = runBlocking { updatedText(at, now) }.replace('\u202F', ' ')
        assertEquals("Updated 9:00 AM", updated(now - 3.hours))
        assertEquals("Updated Jan 14, 2026", updated(now - 13.hours))
        assertNull(card(HomeWidgetKind.IN_REVIEW, data(apple), syncedAt = null).updated)
    }

    @Test
    fun dataThatCannotBeReadIsNotAMissingAccount() {
        val card = runBlocking { unreadableCard(HomeWidgetKind.IN_REVIEW) }
        assertEquals("Open the app to refresh", card.message)
        assertEquals("stackconnect://home?source=widget", (card.tap as HomeScreenTap.Open).url)
    }

    @Test
    fun thePickerShowsASampleOfEveryWidget() = runBlocking {
        for (kind in homeScreenKinds) assertFalse(sampleCard(kind).body is HomeScreenBody.Message, "$kind")
    }

    @Test
    fun theLauncherOffersTheFavoritesThenWhatChangedLast() {
        val limited = apple.copy(id = "b", appsBundles = listOf("com.northwind.app9"))
        val apps = listOf(
            app(1).copy(lastModifiedDate = now - 3.days),
            app(2).copy(lastModifiedDate = now - 1.days),
            app(3),
            app(4).copy(isFavorite = true, lastModifiedDate = now - 9.days),
            // The same app through another account, and one outside what that account may see.
            app(2).copy(accountId = "b", bundleId = "com.northwind.app9"),
            app(5).copy(accountId = "b", isFavorite = true),
        )
        val play = PlayAppReleases("p", GooglePlayAppItem("p1", "com.northwind.pulse", title = "Pulse", isFavorite = true))
        val google = AccountModel("p", "Northwind Labs", ProviderType.GOOGLE_PLAY, createdAt = now)
        val data = data(apple, limited, google).copy(apps = apps, playApps = listOf(play))
        assertEquals(listOf("4", "com.northwind.pulse", "2", "1"), appShortcuts(data).map { it.app.appId })
        assertEquals("app/p/com.northwind.pulse", appShortcuts(data)[1].id)
        assertEquals(6, knownShortcuts(data).size)
        assertFalse("app/b/5" in knownShortcuts(data))
    }
}
