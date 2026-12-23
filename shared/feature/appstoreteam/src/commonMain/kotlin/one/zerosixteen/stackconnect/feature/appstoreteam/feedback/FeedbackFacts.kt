package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_disk_total
import one.zerosixteen.stackconnect.core.resources.app_uptime
import one.zerosixteen.stackconnect.core.resources.architecture
import one.zerosixteen.stackconnect.core.resources.battery
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.cellular
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.device_family
import one.zerosixteen.stackconnect.core.resources.disk_free
import one.zerosixteen.stackconnect.core.resources.locale
import one.zerosixteen.stackconnect.core.resources.model
import one.zerosixteen.stackconnect.core.resources.no_connection
import one.zerosixteen.stackconnect.core.resources.of
import one.zerosixteen.stackconnect.core.resources.os_version
import one.zerosixteen.stackconnect.core.resources.paired_apple_watch
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.screen_size
import one.zerosixteen.stackconnect.core.resources.time_zone
import one.zerosixteen.stackconnect.core.resources.uploaded
import one.zerosixteen.stackconnect.core.resources.wired
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.Fact
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.fact
import java.text.NumberFormat
import kotlin.time.Duration.Companion.milliseconds

internal fun buildFacts(feedback: BetaFeedbackModel): List<Fact> = listOfNotNull(
    fact(Res.string.build, feedback.buildNumber),
    fact(Res.string.bundle_id, feedback.buildBundleId),
    fact(Res.string.platform, feedback.appPlatform?.let(::systemName)),
    fact(Res.string.uploaded, feedback.buildUploadedDate?.asDateTime()),
)

internal fun deviceFacts(feedback: BetaFeedbackModel): List<Fact> = listOfNotNull(
    fact(Res.string.model, feedback.deviceModel),
    fact(Res.string.os_version, feedback.system),
    fact(Res.string.device_family, feedback.deviceFamily?.let { families[it] ?: it }),
    fact(Res.string.locale, feedback.locale?.let { languageName(it.replace('_', '-')) }),
    fact(Res.string.time_zone, feedback.timeZone),
    fact(Res.string.battery, feedback.batteryPercentage?.let { NumberFormat.getPercentInstance().format(it / 100.0) }),
    feedback.connectionType?.let { Fact(Res.string.connection, connectionName(it)) },
    fact(Res.string.architecture, feedback.architecture),
    diskText(feedback.diskBytesAvailable, feedback.diskBytesTotal)?.let { Fact(Res.string.disk_free, it) },
    fact(
        Res.string.screen_size,
        feedback.screenWidthInPoints?.let { width -> feedback.screenHeightInPoints?.let { "$width × $it pt" } },
    ),
    fact(Res.string.app_uptime, feedback.appUptimeMillis?.let(::uptimeText)),
    fact(Res.string.paired_apple_watch, feedback.pairedAppleWatch),
)

/** `iOS 26.1`. */
internal val BetaFeedbackModel.system: String?
    get() = osVersion?.let { version -> listOfNotNull(devicePlatform?.let(::systemName), version).joinToString(" ") }

/** App Store Connect writes them with and without the underscore. */
internal fun systemName(raw: String): String = when (raw.replace("_", "")) {
    "IOS" -> "iOS"
    "IPADOS" -> "iPadOS"
    "MACOS" -> "macOS"
    "TVOS" -> "tvOS"
    "WATCHOS" -> "watchOS"
    "VISIONOS" -> "visionOS"
    else -> raw
}

private val families = mapOf(
    "IPHONE" to "iPhone",
    "IPAD" to "iPad",
    "IPOD" to "iPod touch",
    "MAC" to "Mac",
    "APPLE_TV" to "Apple TV",
    "APPLE_WATCH" to "Apple Watch",
    "VISION" to "Apple Vision Pro",
)

private fun connectionName(raw: String): UiText = when (raw) {
    "WIFI" -> UiText.Plain("Wi-Fi")
    "MOBILE_DATA", "CELLULAR", "MOBILE" -> UiText.of(Res.string.cellular)
    "WIRED", "ETHERNET" -> UiText.of(Res.string.wired)
    "NONE", "OFFLINE" -> UiText.of(Res.string.no_connection)
    else -> UiText.Plain(raw)
}

private fun diskText(free: Long?, total: Long?): UiText? = when {
    free != null && total != null -> UiText.of(Res.string.of, gigabytes(free), gigabytes(total))
    free != null -> UiText.Plain(gigabytes(free))
    total != null -> UiText.of(Res.string.android_disk_total, gigabytes(total))
    else -> null
}

/** As the device says it: 1 GB is a billion bytes. */
private fun gigabytes(bytes: Long): String {
    val (amount, unit) = if (bytes < GIGA) bytes / MEGA to "MB" else bytes / GIGA to "GB"
    return "${NumberFormat.getNumberInstance().apply { maximumFractionDigits = 0 }.format(amount)} $unit"
}

private const val MEGA = 1e6
private const val GIGA = 1e9

/** The two largest units: `2h 14m`, `1m 41s`. */
internal fun uptimeText(millis: Long): String = millis.milliseconds.toComponents { days, hours, minutes, seconds, _ ->
    listOf(days to "d", hours.toLong() to "h", minutes.toLong() to "m", seconds.toLong() to "s")
        .dropWhile { it.first == 0L }
        .take(2)
        .filter { it.first > 0 }
        .joinToString(" ") { "${it.first}${it.second}" }
        .ifEmpty { "0s" }
}
