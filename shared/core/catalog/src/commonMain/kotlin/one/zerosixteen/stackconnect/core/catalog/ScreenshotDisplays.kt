package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.display
import one.zerosixteen.stackconnect.core.resources.imessage
import one.zerosixteen.stackconnect.core.resources.ipad_pro_2nd_generation
import one.zerosixteen.stackconnect.core.resources.unknown

/** The sizes of screenshots, with the names App Store Connect gives them: `APP_IPHONE_67` is "iPhone 6.7" Display". */
object ScreenshotDisplays {
    private const val MESSAGES = "IMESSAGE_APP_"

    /** [formatInches] writes a size for the locale, with one decimal only when it has one. */
    fun name(raw: String?, formatInches: (Double) -> String = ::plainInches): UiText {
        if (raw.isNullOrEmpty()) return UiText.of(Res.string.unknown)
        val key = raw.removePrefix(MESSAGES).removePrefix("APP_")
        val display = displays[key]
        val name = when {
            display != null -> UiText.of(Res.string.display, display.first, formatInches(display.second))
            else -> UiText.Plain(products[key] ?: readable(key))
        }
        return if (raw.startsWith(MESSAGES)) UiText.of(Res.string.imessage, name) else name
    }

    private fun plainInches(inches: Double) = inches.toString().removeSuffix(".0")

    private val displays: Map<String, Pair<Any, Double>> = mapOf(
        "IPHONE_67" to ("iPhone" to 6.7),
        "IPHONE_65" to ("iPhone" to 6.5),
        "IPHONE_61" to ("iPhone" to 6.1),
        "IPHONE_58" to ("iPhone" to 5.8),
        "IPHONE_55" to ("iPhone" to 5.5),
        "IPHONE_47" to ("iPhone" to 4.7),
        "IPHONE_40" to ("iPhone" to 4.0),
        "IPHONE_35" to ("iPhone" to 3.5),
        "IPAD_PRO_3GEN_129" to ("iPad Pro" to 12.9),
        "IPAD_PRO_3GEN_11" to ("iPad Pro" to 11.0),
        "IPAD_PRO_129" to (UiText.of(Res.string.ipad_pro_2nd_generation) to 12.9),
        "IPAD_105" to ("iPad" to 10.5),
        "IPAD_97" to ("iPad" to 9.7),
    )

    private val products = mapOf(
        "DESKTOP" to "Mac",
        "APPLE_TV" to "Apple TV",
        "APPLE_VISION_PRO" to "Apple Vision Pro",
        "WATCH_ULTRA" to "Apple Watch Ultra",
        "WATCH_SERIES_10" to "Apple Watch Series 10",
        "WATCH_SERIES_7" to "Apple Watch Series 7",
        "WATCH_SERIES_4" to "Apple Watch Series 4",
        "WATCH_SERIES_3" to "Apple Watch Series 3",
    )

    private val brands = mapOf("IPHONE" to "iPhone", "IPAD" to "iPad", "IMESSAGE" to "iMessage", "TV" to "TV", "DESKTOP" to "Mac")

    private fun readable(key: String) = key.split('_').filter(String::isNotEmpty).joinToString(" ") { brands[it] ?: readableRaw(it) }
}
