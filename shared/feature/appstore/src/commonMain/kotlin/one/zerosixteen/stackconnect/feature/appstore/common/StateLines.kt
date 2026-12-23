package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.runningText
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString

/** What one platform of an app is doing: "Ready for sale (4.2.0)", or how far its phased release is. */
@Immutable
data class StateLine(val text: UiText, val tone: StatusTone, val version: String? = null, val platform: AppPlatform? = null)

/** One line per platform, or the newest state when the platforms are not known. Empty without any state. */
internal fun AppModel.stateLines(phased: Map<String, PhasedReleaseModel>): List<StateLine> {
    val lines = platformVersions.orEmpty().mapNotNull { version ->
        stateLine(version.appStoreState, version.versionString, AppPlatform.fromRaw(version.platform), version.id?.let(phased::get))
    }
    return lines.sortedBy { linesOrder.indexOf(it.platform).takeIf { at -> at >= 0 } ?: linesOrder.size }.ifEmpty {
        listOfNotNull(stateLine(appStoreState, versionString, platform = null, phased = null))
    }
}

internal fun stateLine(state: AppStoreState?, version: String?, platform: AppPlatform?, phased: PhasedReleaseModel?): StateLine? {
    val running = phased?.takeIf { state == AppStoreState.READY_FOR_SALE }?.runningText
    if (running != null) {
        val tone = if (phased.state == PhasedReleaseStatus.PAUSED) StatusTone.WARNING else StatusTone.SUCCESS
        return StateLine(running, tone, version, platform)
    }
    return state?.label?.let { StateLine(it.text, it.tone, version, platform) }
}

private val linesOrder = listOf(AppPlatform.IOS, AppPlatform.TV_OS, AppPlatform.MAC_OS, AppPlatform.VISION_OS)

internal val AppPlatform.glyph: PlatformGlyph
    get() = when (this) {
        AppPlatform.MAC_OS -> PlatformGlyph.MAC
        AppPlatform.TV_OS -> PlatformGlyph.TV
        AppPlatform.VISION_OS -> PlatformGlyph.VISION
        AppPlatform.IOS, AppPlatform.UNKNOWN -> PlatformGlyph.APPLE
    }

@Composable
internal fun StateLines(lines: List<StateLine>, modifier: Modifier = Modifier) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        lines.forEach { line ->
            StackStatusLine(
                line.text.asString(),
                line.tone,
                detail = line.version?.let { "($it)" },
                trailing = line.platform?.let { platform -> { StackPlatformIcon(platform.glyph) } },
            )
        }
    }
