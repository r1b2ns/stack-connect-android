package one.zerosixteen.stackconnect.core.appstoreui

import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.model.AppPlatform

val AppPlatform.glyph: PlatformGlyph
    get() = when (this) {
        AppPlatform.MAC_OS -> PlatformGlyph.MAC
        AppPlatform.TV_OS -> PlatformGlyph.TV
        AppPlatform.VISION_OS -> PlatformGlyph.VISION
        AppPlatform.IOS, AppPlatform.UNKNOWN -> PlatformGlyph.APPLE
    }
