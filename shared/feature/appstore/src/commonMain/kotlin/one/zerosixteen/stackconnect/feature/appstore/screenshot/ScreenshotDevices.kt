package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_imessage_app
import one.zerosixteen.stackconnect.core.resources.apple_vision_pro
import one.zerosixteen.stackconnect.core.resources.apple_watch
import one.zerosixteen.stackconnect.core.resources.mac
import one.zerosixteen.stackconnect.core.resources.other
import org.jetbrains.compose.resources.DrawableResource

/** The devices of the screenshots, in the order they are listed. */
enum class ScreenshotDevice(val title: UiText, val icon: DrawableResource, private vararg val prefixes: String) {
    IPHONE(UiText.Plain("iPhone"), StackIcons.Smartphone, "APP_IPHONE_"),
    IPAD(UiText.Plain("iPad"), StackIcons.Tablet, "APP_IPAD_"),
    WATCH(UiText.of(Res.string.apple_watch), StackIcons.Watch, "APP_WATCH_"),
    MESSAGES(UiText.of(Res.string.android_imessage_app), StackIcons.ChatFilled, "IMESSAGE_"),
    MAC(UiText.of(Res.string.mac), StackIcons.LaptopMac, "APP_DESKTOP"),
    TV(UiText.Plain("Apple TV"), StackIcons.Tv, "APP_APPLE_TV"),
    VISION(UiText.of(Res.string.apple_vision_pro), StackIcons.HeadMountedDevice, "APP_APPLE_VISION"),

    /** A display Apple added later. */
    OTHER(UiText.of(Res.string.other), StackIcons.Image),
    ;

    companion object {
        fun of(displayType: String?): ScreenshotDevice =
            entries.firstOrNull { device -> device.prefixes.any { displayType.orEmpty().startsWith(it) } } ?: OTHER

        /** Those a version of [platform] can have. Without a known platform, all of them. */
        fun of(platform: AppPlatform?): List<ScreenshotDevice> = when (platform) {
            AppPlatform.IOS -> listOf(IPHONE, IPAD, WATCH, MESSAGES)
            AppPlatform.MAC_OS -> listOf(MAC)
            AppPlatform.TV_OS -> listOf(TV)
            AppPlatform.VISION_OS -> listOf(VISION)
            AppPlatform.UNKNOWN, null -> entries - OTHER
        }
    }
}

@Immutable
data class DeviceScreenshots(val device: ScreenshotDevice, val sets: List<ScreenshotSetModel>) {
    val count: Int get() = sets.sumOf { it.screenshots.size }
}

/** Every device of the platform, and any other that has screenshots all the same. */
internal fun devices(platform: AppPlatform?, sets: List<ScreenshotSetModel>): List<DeviceScreenshots> {
    val filled = sets.filter { it.screenshots.isNotEmpty() }.groupBy { ScreenshotDevice.of(it.displayType) }
    val shown = (ScreenshotDevice.of(platform) + filled.keys).distinct().sorted()
    return shown.map { DeviceScreenshots(it, filled[it].orEmpty()) }
}
