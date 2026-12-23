package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AnalyticsReport
import io.github.r1b2ns.stackcore.AnalyticsReportData
import io.github.r1b2ns.stackcore.AnalyticsReportInstance
import io.github.r1b2ns.stackcore.AnalyticsReportRequest
import io.github.r1b2ns.stackcore.AnalyticsReportSegment
import io.github.r1b2ns.stackcore.AppInfo
import one.zerosixteen.stackconnect.core.fakedata.slug
import one.zerosixteen.stackconnect.core.fakedata.stableHash

/** The names Apple gives its reports, by category. */
private val reportNames = mapOf(
    "APP_STORE_ENGAGEMENT" to listOf(DISCOVERY, "App Store Web Preview", "App Store Retention Messaging"),
    "COMMERCE" to listOf(
        DOWNLOADS,
        "App Store Pre-orders",
        "App Store Purchases",
        "App Store Subscription State",
        "App Store Subscription Event",
    ),
    "APP_USAGE" to listOf(
        "Shortcut App Usage",
        "App Store Installations and Deletions",
        SESSIONS,
        "App Clip Usage",
        CRASHES,
        "Platform App Installs",
        "Shortcuts Actions Usage",
        "App Store Opt-in",
        "CarPlay App Usage",
    ),
    "FRAMEWORK_USAGE" to listOf(
        "Photos Picker",
        "Photos Library Access",
        "Home Screen Widgets",
        "Home Screen Widget Usage",
        "Live Activity Use",
        "Notification Summary Engagement",
        "CarPlay Navigation",
        "Core Location Authorization Results",
        "ARKit World Tracking",
        "ShazamKit Usage",
        "SharePlay Usage by Activity Type",
        "Flashlight Usage",
    ),
)

/** Days before today of each report. */
private val schedule = mapOf(
    "DAILY" to listOf(1, 2, 3, 4, 5, 6, 7),
    "WEEKLY" to listOf(3, 10, 17, 24),
    "MONTHLY" to listOf(16, 46, 76),
)

/** A request with every report of the catalog, ready to download. */
internal fun AscState.addReportRequest(app: AppInfo, accessType: String): AnalyticsReportRequest {
    val id = "arr-${slug(app.name)}-${accessType.lowercase()}-${reportRequests.of(app.id).size}"
    val request = AnalyticsReportRequest(id, accessType, stoppedDueToInactivity = false)
    reportRequests.append(app.id, request)
    reports[id] = reportNames.flatMap { (category, names) -> names.map { AnalyticsReport("$id-${slug(it)}", it, category) } }
    reports.of(id).forEach { report ->
        reportInstances[report.id] = schedule.flatMap { (granularity, days) -> days.map { addInstance(app, report, granularity, it) } }
    }
    return request
}

private fun AscState.addInstance(app: AppInfo, report: AnalyticsReport, granularity: String, daysAgo: Int): AnalyticsReportInstance {
    val date = clock.daysAgo(daysAgo.toDouble()).day
    val id = "${report.id}-${granularity.lowercase()}-$date"
    val url = "https://analytics.fakedata.example/segments/$id.tsv.gz"
    val checksum = (stableHash(id) and 0xffffffffL).toString(16)
    reportSegments[id] = listOf(AnalyticsReportSegment("$id-seg", url, checksum, 4_096 + stableHash(url) % 60_000))
    segmentSources[url] = FakeReportSource(app.name, report.name, granularity, date)
    return AnalyticsReportInstance(id, granularity, date)
}

private val territories = listOf("US", "GB", "DE", "BR", "JP", "FR", "CA", "AU")
private val devices = listOf("iPhone", "iPad", "Desktop", "Apple TV", "Apple Vision Pro")

/** The rows of a report, the same on every download. */
internal fun FakeReportSource.data(): AnalyticsReportData {
    val random = FakeRandom("$appName|$report|$granularity|$date")
    val scale = when (granularity) {
        "DAILY" -> 1
        "WEEKLY" -> 7
        else -> 30
    }
    val (headers, cells) = when (report) {
        DOWNLOADS -> downloads(random, scale)
        SESSIONS -> sessions(random, scale)
        CRASHES -> crashes(random, scale)
        DISCOVERY -> discovery(random, scale)
        else -> usage(report, random, scale)
    }
    val rows = cells.map { row -> listOf(date, appName) + row.map(Any::toString) }
    return AnalyticsReportData(listOf("Date", "App Name") + headers, rows, rows.size.toUInt())
}

private fun downloads(random: FakeRandom, scale: Int): Pair<List<String>, List<List<Any>>> =
    listOf("Download Type", "App Version", "Device", "Territory", "Counts") to territories.flatMap { territory ->
        listOf("First-time download", "Redownload", "Auto-update").map { type ->
            listOf(type, VERSION, devices[random.int(0..1)], territory, random.int(20..900) * scale)
        }
    }

private fun sessions(random: FakeRandom, scale: Int): Pair<List<String>, List<List<Any>>> =
    listOf("App Version", "Device", "Territory", "Sessions", "Total Session Duration", "Unique Devices") to territories.map { territory ->
        val sessions = random.int(300..6_000) * scale
        val device = devices[random.int(0..1)]
        listOf(VERSION, device, territory, sessions, sessions.toLong() * random.int(180..600), sessions / random.int(2..5))
    }

private fun crashes(random: FakeRandom, scale: Int): Pair<List<String>, List<List<Any>>> =
    listOf("App Version", "Build", "Device", "Platform Version", "Crashes", "Unique Devices") to
        listOf("18.6", "26.0", "26.1").flatMap { system ->
            devices.take(2).map { device ->
                val crashes = random.int(0..40) * scale
                listOf(VERSION, "4210", device, system, crashes, (crashes - random.int(0..5)).coerceAtLeast(0))
            }
        }

private fun discovery(random: FakeRandom, scale: Int): Pair<List<String>, List<List<Any>>> {
    val sources = listOf("App Store search", "App Store browse", "Web referrer")
    val rows = territories.take(6).flatMap { territory ->
        listOf("Impression", "Page view", "Tap").map { event ->
            val counts = random.int(200..20_000) * scale
            listOf(event, "Product page", sources[random.int(0..2)], territory, counts, counts * 7 / 10)
        }
    }
    return listOf("Event", "Page Type", "Source Type", "Territory", "Counts", "Unique Counts") to rows
}

private fun usage(report: String, random: FakeRandom, scale: Int): Pair<List<String>, List<List<Any>>> =
    listOf("Event", "Device", "Territory", "Counts", "Unique Devices") to territories.take(5).map { territory ->
        val counts = random.int(10..2_500) * scale
        listOf(report, devices[random.int(0..2)], territory, counts, counts * 3 / 5)
    }

private const val DISCOVERY = "App Store Discovery and Engagement"
private const val DOWNLOADS = "App Store Downloads"
private const val SESSIONS = "App Sessions"
private const val CRASHES = "App Crashes"
private const val VERSION = "4.2.0"
