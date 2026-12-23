package one.zerosixteen.stackconnect.feature.appstore.info

import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.adapts_to_dynamic_type_font_sizes
import one.zerosixteen.stackconnect.core.resources.android_short_audio_descriptions
import one.zerosixteen.stackconnect.core.resources.android_short_contrast
import one.zerosixteen.stackconnect.core.resources.android_short_no_color_alone
import one.zerosixteen.stackconnect.core.resources.apple_tv
import one.zerosixteen.stackconnect.core.resources.apple_vision_pro
import one.zerosixteen.stackconnect.core.resources.apple_watch
import one.zerosixteen.stackconnect.core.resources.audio_descriptions
import one.zerosixteen.stackconnect.core.resources.captions
import one.zerosixteen.stackconnect.core.resources.dark_mode
import one.zerosixteen.stackconnect.core.resources.differentiate_without_color
import one.zerosixteen.stackconnect.core.resources.information_is_conveyed_without_relying
import one.zerosixteen.stackconnect.core.resources.input
import one.zerosixteen.stackconnect.core.resources.ipad
import one.zerosixteen.stackconnect.core.resources.iphone
import one.zerosixteen.stackconnect.core.resources.larger_text
import one.zerosixteen.stackconnect.core.resources.mac
import one.zerosixteen.stackconnect.core.resources.media
import one.zerosixteen.stackconnect.core.resources.meets_minimum_contrast_ratio
import one.zerosixteen.stackconnect.core.resources.narrated_descriptions_of_visual_elements
import one.zerosixteen.stackconnect.core.resources.navigate_and_interact_using_voice
import one.zerosixteen.stackconnect.core.resources.reduce_motion
import one.zerosixteen.stackconnect.core.resources.respects_the_reduce_motion_accessibility
import one.zerosixteen.stackconnect.core.resources.screen_reader_support_for_blind_and_low
import one.zerosixteen.stackconnect.core.resources.subtitles_and_closed_captions_for_audio
import one.zerosixteen.stackconnect.core.resources.sufficient_contrast
import one.zerosixteen.stackconnect.core.resources.supports_dark_interface_appearance
import one.zerosixteen.stackconnect.core.resources.visual
import one.zerosixteen.stackconnect.core.resources.voice_control
import one.zerosixteen.stackconnect.core.resources.voiceover
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** The kinds of device of a declaration. The names are Apple's. */
enum class DeviceFamily(val title: StringResource, val icon: DrawableResource) {
    IPHONE(Res.string.iphone, StackIcons.Smartphone),
    IPAD(Res.string.ipad, StackIcons.Tablet),
    APPLE_TV(Res.string.apple_tv, StackIcons.Tv),
    APPLE_WATCH(Res.string.apple_watch, StackIcons.Watch),
    MAC(Res.string.mac, StackIcons.LaptopMac),
    VISION(Res.string.apple_vision_pro, StackIcons.HeadMountedDevice),
    ;

    companion object {
        fun of(name: String): DeviceFamily? = entries.firstOrNull { it.name == name }
    }
}

object AccessibilityStates {
    const val DRAFT = "DRAFT"
    const val PUBLISHED = "PUBLISHED"
}

enum class FeatureGroup(val title: StringResource) {
    INPUT(Res.string.input),
    MEDIA(Res.string.media),
    VISUAL(Res.string.visual),
}

/** What a declaration can say. The words are about the app in the store: its features have Apple's names. */
enum class AccessibilityFeature(
    val group: FeatureGroup,
    val title: StringResource,
    val text: StringResource,
    val icon: DrawableResource,
    val shortTitle: StringResource = title,
    val isOn: (AccessibilityDeclarationModel) -> Boolean,
    val set: AccessibilityDeclarationModel.(Boolean) -> AccessibilityDeclarationModel,
) {
    VOICE_OVER(
        FeatureGroup.INPUT,
        Res.string.voiceover,
        Res.string.screen_reader_support_for_blind_and_low,
        StackIcons.RecordVoiceOver,
        isOn = { it.supportsVoiceover },
        set = { copy(supportsVoiceover = it) },
    ),
    VOICE_CONTROL(
        FeatureGroup.INPUT,
        Res.string.voice_control,
        Res.string.navigate_and_interact_using_voice,
        StackIcons.Mic,
        isOn = { it.supportsVoiceControl },
        set = { copy(supportsVoiceControl = it) },
    ),
    CAPTIONS(
        FeatureGroup.MEDIA,
        Res.string.captions,
        Res.string.subtitles_and_closed_captions_for_audio,
        StackIcons.ClosedCaption,
        isOn = { it.supportsCaptions },
        set = { copy(supportsCaptions = it) },
    ),
    AUDIO_DESCRIPTIONS(
        FeatureGroup.MEDIA,
        Res.string.audio_descriptions,
        Res.string.narrated_descriptions_of_visual_elements,
        StackIcons.DescriptionFilled,
        Res.string.android_short_audio_descriptions,
        isOn = { it.supportsAudioDescriptions },
        set = { copy(supportsAudioDescriptions = it) },
    ),
    DARK_MODE(
        FeatureGroup.VISUAL,
        Res.string.dark_mode,
        Res.string.supports_dark_interface_appearance,
        StackIcons.DarkMode,
        isOn = { it.supportsDarkInterface },
        set = { copy(supportsDarkInterface = it) },
    ),
    LARGER_TEXT(
        FeatureGroup.VISUAL,
        Res.string.larger_text,
        Res.string.adapts_to_dynamic_type_font_sizes,
        StackIcons.FormatSize,
        isOn = { it.supportsLargerText },
        set = { copy(supportsLargerText = it) },
    ),
    SUFFICIENT_CONTRAST(
        FeatureGroup.VISUAL,
        Res.string.sufficient_contrast,
        Res.string.meets_minimum_contrast_ratio,
        StackIcons.Contrast,
        Res.string.android_short_contrast,
        isOn = { it.supportsSufficientContrast },
        set = { copy(supportsSufficientContrast = it) },
    ),
    REDUCE_MOTION(
        FeatureGroup.VISUAL,
        Res.string.reduce_motion,
        Res.string.respects_the_reduce_motion_accessibility,
        StackIcons.MotionPhotosOff,
        isOn = { it.supportsReducedMotion },
        set = { copy(supportsReducedMotion = it) },
    ),
    WITHOUT_COLOR(
        FeatureGroup.VISUAL,
        Res.string.differentiate_without_color,
        Res.string.information_is_conveyed_without_relying,
        StackIcons.PaletteFilled,
        Res.string.android_short_no_color_alone,
        isOn = { it.supportsDifferentiateWithoutColor },
        set = { copy(supportsDifferentiateWithoutColor = it) },
    ),
}
