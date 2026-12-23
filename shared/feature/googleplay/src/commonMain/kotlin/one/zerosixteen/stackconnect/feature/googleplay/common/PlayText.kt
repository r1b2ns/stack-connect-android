package one.zerosixteen.stackconnect.feature.googleplay.common

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.catalog.untitledRelease
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.model.shortName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.halted_at_of_users
import one.zerosixteen.stackconnect.core.resources.staged_rollout_of_users
import one.zerosixteen.stackconnect.core.resources.version_code
import one.zerosixteen.stackconnect.core.resources.version_codes
import org.jetbrains.compose.resources.DrawableResource
import java.text.NumberFormat

internal const val PLAY_CONSOLE = "https://play.google.com/console"

/** `0.2` is "20%", `0.125` is "12.5%", as the language writes it. */
internal fun percentText(fraction: Double): String =
    NumberFormat.getPercentInstance().apply { maximumFractionDigits = 2 }.format(fraction)

internal val GooglePlayReleaseModel.releaseTitle: UiText get() = shortName?.let(UiText::Plain) ?: untitledRelease

/** "Version code 4210", or "Version codes 4200, 4201". */
internal fun versionCodes(codes: List<String>): UiText = when (codes.size) {
    0 -> UiText.Plain(MISSING)
    1 -> UiText.of(Res.string.version_code, codes.single())
    else -> UiText.of(Res.string.version_codes, codes.joinToString(", "))
}

/** How far a rollout is: "Staged rollout: 20% of users". `null` when there is none. */
internal fun rolloutText(release: GooglePlayReleaseModel): UiText? {
    val fraction = release.rolloutFraction ?: return null
    val isHalted = release.status == GooglePlayReleaseStatus.HALTED
    return UiText.of(if (isHalted) Res.string.halted_at_of_users else Res.string.staged_rollout_of_users, percentText(fraction))
}

internal val GooglePlayTrackKind.icon: DrawableResource
    get() = when (this) {
        GooglePlayTrackKind.Production -> StackIcons.Language
        GooglePlayTrackKind.OpenTesting -> StackIcons.Group
        GooglePlayTrackKind.ClosedTesting -> StackIcons.Lock
        GooglePlayTrackKind.InternalTesting -> StackIcons.HandymanFilled
        is GooglePlayTrackKind.Custom -> StackIcons.Sell
    }

internal val GooglePlayReleaseAction.icon: DrawableResource
    get() = when (this) {
        GooglePlayReleaseAction.ROLL_OUT -> StackIcons.Send
        GooglePlayReleaseAction.INCREASE_ROLLOUT -> StackIcons.BarChartFilled
        GooglePlayReleaseAction.HALT -> StackIcons.PauseCircle
        GooglePlayReleaseAction.RESUME -> StackIcons.PlayCircle
        GooglePlayReleaseAction.RELEASE_TO_ALL -> StackIcons.Group
        GooglePlayReleaseAction.PROMOTE -> StackIcons.ArrowUpward
    }

internal val GooglePlayReleaseAction.button: AnalyticsButton
    get() = when (this) {
        GooglePlayReleaseAction.ROLL_OUT -> AnalyticsButton.ROLL_OUT
        GooglePlayReleaseAction.INCREASE_ROLLOUT -> AnalyticsButton.INCREASE_ROLLOUT
        GooglePlayReleaseAction.HALT -> AnalyticsButton.HALT_ROLLOUT
        GooglePlayReleaseAction.RESUME -> AnalyticsButton.RESUME_ROLLOUT
        GooglePlayReleaseAction.RELEASE_TO_ALL -> AnalyticsButton.RELEASE_TO_ALL
        GooglePlayReleaseAction.PROMOTE -> AnalyticsButton.PROMOTE
    }
