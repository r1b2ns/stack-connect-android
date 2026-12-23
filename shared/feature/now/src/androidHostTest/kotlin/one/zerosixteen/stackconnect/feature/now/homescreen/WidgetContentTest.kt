package one.zerosixteen.stackconnect.feature.now.homescreen

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.assertHasClickAction
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasText
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class WidgetContentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val app = HomeScreenApp("a", "1", iconUrl = null)
    private val release = ReleaseItem(
        app,
        "Trailhead",
        PlatformGlyph.APPLE,
        "Rolling out",
        StatusTone.INFO,
        "4.3.0",
        ProgressItem(3f / 7, ProgressItem.Kind.PHASED, "Day 3 of 7"),
        HomeScreenTap.Open(DeepLink.App("a", "1")),
    )
    private val review = ReviewItem(
        app,
        "Pulse Timer",
        PlatformGlyph.ANDROID,
        stars = 4,
        rating = "4 out of 5 stars",
        text = "Great",
        reply = "Replied",
        open = HomeScreenTap.Open(DeepLink.Review("a", "1", "r")),
    )

    private fun draw(card: HomeScreenCard, size: DpSize, test: GlanceAppWidgetUnitTest.() -> Unit) = runGlanceAppWidgetUnitTest(
        20.seconds,
    ) {
        setContext(context)
        setAppWidgetSize(size)
        provideComposable { WidgetContent(card, emptyMap(), actionStartActivity(WidgetSettingsActivity.intent(context, 7))) }
        test()
    }

    private fun card(kind: HomeWidgetKind, body: HomeScreenBody, tap: HomeScreenTap = HomeScreenTap.Open(DeepLink.Home)) =
        HomeScreenCard(kind, "Title", body, count = "3 apps", updated = "Updated 9:41 AM", tap = tap)

    @Test
    fun aRowIsHeardAsOneThing() = draw(
        card(HomeWidgetKind.IN_REVIEW, HomeScreenBody.Releases(listOf(release), "+2 more")),
        WidgetSizes.large,
    ) {
        onNode(hasContentDescriptionEqualTo("Trailhead, iOS, Rolling out (4.3.0), Day 3 of 7")).assertExists().assertHasClickAction()
        onNode(hasText("3 apps")).assertExists()
        onNode(hasText("+2 more")).assertHasClickAction()
        onNode(hasText("Updated 9:41 AM")).assertExists()
    }

    @Test
    fun aMediumListLeavesItsRoomToTheRows() =
        draw(card(HomeWidgetKind.RECENT_REVIEWS, HomeScreenBody.Reviews(listOf(review))), WidgetSizes.medium) {
            onNode(hasContentDescriptionEqualTo("Pulse Timer, Android, 4 out of 5 stars, Great, Replied")).assertHasClickAction()
            onNode(hasText("Updated 9:41 AM")).assertDoesNotExist()
        }

    @Test
    fun theSizeDecidesWhatOfTheActiveUsersShows() {
        val users = HomeScreenBody.ActiveUsers(
            "1,436",
            "Daily active users",
            "7d 6.2K · 28d 15.9K",
            listOf("Daily" to "1.4K", "Weekly" to "6.2K", "Monthly" to "15.9K"),
            listOf(1, 3, 2),
        )
        draw(card(HomeWidgetKind.FIREBASE_ACTIVE_USERS, users), WidgetSizes.small) {
            onNode(hasText("1,436")).assertExists()
            onNode(hasText("7d 6.2K · 28d 15.9K")).assertExists()
        }
        draw(card(HomeWidgetKind.FIREBASE_ACTIVE_USERS, users), WidgetSizes.medium) {
            onNode(hasContentDescriptionEqualTo("Weekly, 6.2K")).assertExists()
            onNode(hasText("1,436")).assertDoesNotExist()
        }
    }

    @Test
    fun aHealthyRateAndAnEmptyChartDraw() {
        val realtime = HomeScreenBody.Realtime("0", "Users in last 30 minutes", emptyList())
        for (size in listOf(WidgetSizes.small, WidgetSizes.medium)) {
            draw(card(HomeWidgetKind.FIREBASE_REALTIME, realtime), size) { onNode(hasTextEqualTo("0")).assertExists() }
            draw(
                card(HomeWidgetKind.FIREBASE_REALTIME, realtime.copy(perMinute = List(30) { 0 })),
                size,
            ) { onNode(hasTextEqualTo("0")).assertExists() }
            val stability = HomeScreenBody.Stability("99.62%", "Crash-free users", "Healthy", StatusTone.SUCCESS)
            draw(card(HomeWidgetKind.FIREBASE_STABILITY, stability), size) { onNode(hasText("Healthy")).assertExists() }
        }
    }

    @Test
    fun withoutAProjectATapOpensTheSettingsOfTheWidget() {
        val message = HomeScreenBody.Message(HomeScreenBody.Message.Icon.CHOOSE, "Tap to choose a project")
        draw(card(HomeWidgetKind.FIREBASE_REALTIME, message, HomeScreenTap.ChooseProject), WidgetSizes.small) {
            onNode(hasText("Tap to choose a project")).assertExists()
            onNode(hasStartActivityClickAction(WidgetSettingsActivity.intent(context, 7))).assertExists()
        }
    }

    @Test
    fun aTapOpensTheAppWithTheSourceInTheLink() {
        val message = HomeScreenBody.Message(HomeScreenBody.Message.Icon.CONNECT, "Connect")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("stackconnect://home?source=widget_connect_account"),
        ).setPackage(context.packageName)
        draw(card(HomeWidgetKind.IN_REVIEW, message, HomeScreenTap.Open(DeepLink.Home, connects = true)), WidgetSizes.medium) {
            onNode(hasStartActivityClickAction(intent)).assertExists()
        }
    }
}
