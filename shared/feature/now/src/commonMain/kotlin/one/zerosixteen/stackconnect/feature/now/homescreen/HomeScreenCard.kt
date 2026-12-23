package one.zerosixteen.stackconnect.feature.now.homescreen

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.now.HomeWidgetGroup

/** A Firebase project a widget of the home screen follows. The [name] stays on it after the project is gone. */
@Serializable
internal data class ChosenProject(val accountId: String, val projectId: String, val name: String) {
    val target: NowWidgetTarget.FirebaseProject get() = NowWidgetTarget.FirebaseProject(accountId, projectId)
}

/** The widgets of the home screen, in the order of the picker. */
internal val homeScreenKinds: List<HomeWidgetKind> = HomeWidgetGroup.STORES.kinds + HomeWidgetGroup.ANALYTICS.kinds

/** What a widget of the home screen shows: every text is ready, because a widget cannot look one up while it draws. */
@Immutable
internal data class HomeScreenCard(
    val kind: HomeWidgetKind,
    val title: String,
    val body: HomeScreenBody,
    /** `3 apps` */
    val count: String? = null,
    /** The Firebase project. */
    val subject: String? = null,
    /** `Updated 9:41 AM` */
    val updated: String? = null,
    /** Where a tap outside the rows goes. */
    val tap: HomeScreenTap = HomeScreenTap.Open(DeepLink.Home),
)

internal sealed interface HomeScreenTap {
    /** @param connects the widget waits for an account, which is counted apart */
    data class Open(val link: DeepLink, val connects: Boolean = false) : HomeScreenTap {
        /** With who sent it, as on iOS: it also keeps two taps to one place apart. */
        val url: String
            get() = "${link.url}?source=${(if (connects) DeepLinkSource.WIDGET_CONNECT_ACCOUNT else DeepLinkSource.WIDGET).value}"
    }

    data object ChooseProject : HomeScreenTap
}

internal sealed interface HomeScreenBody {
    data class Message(val icon: Icon, val text: String) : HomeScreenBody {
        enum class Icon { NOTHING, CONNECT, OPEN_APP, CHOOSE, MISSING, LOCKED, NO_DATA }
    }

    /** @param more what is not among the [rows]: "+3 more" */
    data class Releases(val rows: List<ReleaseItem>, val more: String?) : HomeScreenBody

    data class Reviews(val rows: List<ReviewItem>) : HomeScreenBody

    data class Realtime(val total: String, val caption: String, val perMinute: List<Long>) : HomeScreenBody

    /** @param series empty with less than two days: there is no line to draw */
    data class ActiveUsers(
        val daily: String,
        val caption: String,
        /** Those of the last 7 and 28 days, in one line. */
        val others: String,
        val columns: List<Pair<String, String>>,
        val series: List<Long>,
    ) : HomeScreenBody

    data class Stability(val rate: String, val caption: String, val level: String, val tone: StatusTone) : HomeScreenBody
}

/** The app a row is about, for its icon. */
internal data class HomeScreenApp(val accountId: String, val appId: String, val iconUrl: String?)

internal data class ReleaseItem(
    val app: HomeScreenApp,
    val name: String,
    val platform: PlatformGlyph?,
    val status: String,
    val tone: StatusTone,
    val version: String?,
    val progress: ProgressItem?,
    val open: HomeScreenTap.Open,
)

/** @param day `Day 3 of 7`, of a phased release */
internal data class ProgressItem(val share: Float, val kind: Kind, val day: String?) {
    enum class Kind { PHASED, ROLLOUT, STOPPED }
}

internal data class ReviewItem(
    val app: HomeScreenApp,
    val name: String,
    val platform: PlatformGlyph?,
    val stars: Int,
    /** `4 out of 5 stars` */
    val rating: String,
    val text: String?,
    /** `Replied`, `null` without a reply. */
    val reply: String?,
    val open: HomeScreenTap.Open,
)

internal val HomeScreenCard.apps: List<HomeScreenApp>
    get() = when (body) {
        is HomeScreenBody.Releases -> body.rows.map { it.app }
        is HomeScreenBody.Reviews -> body.rows.map { it.app }
        else -> emptyList()
    }.distinct()
