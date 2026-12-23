package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.BetaFeedbackInfo
import io.github.r1b2ns.stackcore.BetaFeedbackScreenshotInfo
import io.github.r1b2ns.stackcore.BetaScreenshotFeedbackInfo
import io.github.r1b2ns.stackcore.BuildInfo
import one.zerosixteen.stackconnect.core.fakedata.AscAppSeed
import one.zerosixteen.stackconnect.core.fakedata.fakeScreenshotUrl
import one.zerosixteen.stackconnect.core.fakedata.slug

// What the external testers sent from TestFlight: crashes with their log, and screenshots.

private class FeedbackDevice(
    val model: String,
    val family: String,
    val os: String,
    val width: Int,
    val height: Int,
    val diskGigabytes: Long,
    val watch: String? = null,
)

private val phones = listOf(
    FeedbackDevice("iPhone 17 Pro", "IPHONE", "26.1", 402, 874, 256, "Apple Watch Series 11"),
    FeedbackDevice("iPhone 16", "IPHONE", "26.0.1", 393, 852, 128),
    FeedbackDevice("iPhone 15 Pro Max", "IPHONE", "18.6.2", 430, 932, 512, "Apple Watch Ultra 2"),
    FeedbackDevice("iPad Pro 13-inch (M4)", "IPAD", "26.1", 1032, 1376, 512),
    FeedbackDevice("iPhone 13 mini", "IPHONE", "18.5", 375, 812, 128),
)

private val macs = listOf(
    FeedbackDevice("MacBook Pro (14-inch, M4)", "MAC", "26.1", 1512, 982, 1000),
    FeedbackDevice("Mac mini (M2)", "MAC", "15.6", 2560, 1440, 512),
)

private val crashComments = listOf(
    "App closed as soon as I opened the map offline.",
    "Crashed while syncing after waking the phone. Was on a train with spotty signal.",
    null,
    "Tapped Share on a long list and it quit. Happens every time.",
    "Background refresh crashed it overnight, noticed this morning.",
    "Rotated the iPad during the onboarding animation and it crashed.",
)

private val screenshotComments = listOf(
    "The button text is cut off in German.",
    "Dark mode: this label is almost invisible.",
    "Love the new layout! Small nit: the spacing under the header looks off.",
    "This shows yesterday's data even after pulling to refresh.",
    "The keyboard covers the Save button on the smaller phone.",
)

private val locales = listOf("en_US", "de_DE", "pt_BR", "ja_JP", "fr_FR", "es_ES")
private val timeZones =
    listOf("America/Los_Angeles", "Europe/Berlin", "America/Sao_Paulo", "Asia/Tokyo", "Europe/Paris", "Europe/Madrid")
private val connections = listOf("WIFI", "MOBILE_DATA", "WIFI", "WIFI", "MOBILE_DATA", "NONE")

internal fun AscState.addFeedback(app: AscAppSeed, platform: String) {
    val recent = builds
        .of(app.id)
        .filter { it.processingState == "VALID" && it.platform == platform }
        .sortedByDescending { it.uploadedDate }
        .take(3)
    if (recent.isEmpty()) return
    val slug = slug(app.name)
    crashes[app.id] = crashComments.mapIndexed { index, comment ->
        feedback(app, platform, recent, "crash-$slug-$index", index, comment, hoursAgo = 1.5 + index * 9.25)
            .also { crashLogs[it.id] = crashLog(it, app.name.replace(" ", ""), index) }
    }
    screenshots[app.id] = screenshotComments.mapIndexed { index, comment ->
        val info = feedback(app, platform, recent, "screenshot-$slug-$index", index + 2, comment, hoursAgo = 3 + index * 11.5)
        BetaScreenshotFeedbackInfo(info, pictures(app, info, comment, count = if (index == 0) 3 else 1 + index % 2))
    }
}

/** Real addresses are signed and expire; these last for the session. */
private fun AscState.pictures(app: AscAppSeed, info: BetaFeedbackInfo, comment: String, count: Int) = List(count) { page ->
    val width = (info.screenWidthInPoints ?: 393) * 3
    val height = (info.screenHeightInPoints ?: 852) * 3
    val caption = if (count > 1) "${comment.take(28)}… ${page + 1}/$count" else comment.take(36)
    BetaFeedbackScreenshotInfo(fakeScreenshotUrl(app, caption, width, height), width, height, clock.daysFromNow(1.0).iso)
}

@Suppress("LongParameterList")
private fun AscState.feedback(
    app: AscAppSeed,
    platform: String,
    builds: List<BuildInfo>,
    id: String,
    index: Int,
    comment: String?,
    hoursAgo: Double,
): BetaFeedbackInfo {
    val isMac = platform == "MAC_OS"
    val devices = if (isMac) macs else phones
    val device = devices[index % devices.size]
    val tester = externalTesters[(index * 3 + app.name.length) % externalTesters.size]
    val build = builds[index % builds.size]
    val disk = device.diskGigabytes * 1_000_000_000
    return BetaFeedbackInfo(
        id = id,
        createdDate = clock.hoursAgo(hoursAgo).iso,
        comment = comment,
        email = tester.email,
        testerId = "tester-${slug(app.name)}-ext-${index % externalTesters.size}",
        testerFirstName = tester.first,
        testerLastName = tester.last,
        deviceModel = device.model,
        osVersion = device.os,
        deviceFamily = device.family,
        devicePlatform = if (isMac) "MAC_OS" else "IOS",
        appPlatform = platform,
        locale = locales[index % locales.size],
        timeZone = timeZones[index % timeZones.size],
        architecture = if (isMac) "arm64" else "arm64e",
        connectionType = connections[index % connections.size],
        pairedAppleWatch = device.watch,
        batteryPercentage = 18 + (index * 23) % 80,
        appUptimeInMilliseconds = 4_000L + index * 97_350,
        diskBytesAvailable = disk / (3 + index % 5),
        diskBytesTotal = disk,
        screenWidthInPoints = device.width,
        screenHeightInPoints = device.height,
        buildBundleId = app.bundleId,
        buildId = build.id,
        buildNumber = build.version,
        buildUploadedDate = build.uploadedDate,
    )
}

private class CrashReason(val type: String, val codes: String, val signal: String, val number: Int, val frame: String)

private val reasons = listOf(
    CrashReason(
        "EXC_BREAKPOINT",
        "0x0000000000000001, 0x00000001a2b4c8d0",
        "SIGTRAP",
        5,
        "Swift runtime failure: Unexpectedly found nil while unwrapping an Optional value",
    ),
    CrashReason("EXC_BAD_ACCESS", "KERN_INVALID_ADDRESS at 0x0000000000000010", "SIGSEGV", 11, "objc_msgSend + 32"),
    CrashReason("EXC_CRASH", "0x0000000000000000, 0x0000000000000000", "SIGABRT", 6, "__pthread_kill + 8"),
)

private fun crashLog(info: BetaFeedbackInfo, process: String, index: Int): String {
    val reason = reasons[index % reasons.size]
    val name = process.padEnd(24)
    val pid = 4_200 + index * 17
    val system = if (info.devicePlatform == "MAC_OS") "macOS" else "iOS"
    return """
        Incident Identifier: 6F1C2E3A-0000-4000-8000-${(index + 1).toString().padStart(12, '0')}
        Hardware Model:      ${info.deviceModel}
        Process:             $process [$pid]
        Path:                /private/var/containers/Bundle/Application/$process.app/$process
        Identifier:          ${info.buildBundleId}
        Version:             ${info.buildNumber} (${info.buildNumber})
        AppStoreTools:       16F7
        Beta:                YES
        Code Type:           ARM-64 (Native)
        Role:                Foreground
        Parent Process:      launchd [1]

        Date/Time:           ${info.createdDate}
        Launch Time:         ${info.createdDate}
        OS Version:          $system ${info.osVersion}
        Release Type:        User
        Report Version:      104

        Exception Type:  ${reason.type} (${reason.signal})
        Exception Codes: ${reason.codes}
        Termination Reason: SIGNAL ${reason.number} ${reason.signal}
        Terminating Process: exc handler [$pid]

        Triggered by Thread:  0

        Thread 0 name:   Dispatch queue: com.apple.main-thread
        Thread 0 Crashed:
        0   $name 0x0000000102f4a1c8 ${reason.frame} (SyncCoordinator.swift:214)
        1   $name 0x0000000102f49e30 SyncCoordinator.apply(_:) + 412 (SyncCoordinator.swift:198)
        2   $name 0x0000000102f3b7a4 closure #1 in MapStore.reload() + 96 (MapStore.swift:87)
        3   libswift_Concurrency.dylib 0x00000001a8c1d2f0 completeTaskWithClosure(swift::AsyncContext*, swift::SwiftError*) + 1
        4   libdispatch.dylib          0x00000001a3b0a1a4 _dispatch_call_block_and_release + 32
        5   libdispatch.dylib          0x00000001a3b17ad0 _dispatch_main_queue_drain + 984
        6   CoreFoundation             0x00000001a5c37a10 __CFRunLoopRun + 1996
        7   UIKitCore                  0x00000001a7e7914c UIApplicationMain + 340
        8   $name 0x0000000102e81f58 main + 64 (App.swift:12)
        9   dyld                       0x00000001cd2a3ec8 start + 2724

        Thread 1:
        0   libsystem_pthread.dylib    0x00000001f6c0b0c4 start_wqthread + 0

        Thread 2 name:   com.apple.uikit.eventfetch-thread
        Thread 2:
        0   libsystem_kernel.dylib     0x00000001eb7f1a58 mach_msg2_trap + 8
        1   libsystem_kernel.dylib     0x00000001eb7f5b14 mach_msg2_internal + 80
        2   CoreFoundation             0x00000001a5c39d4c __CFRunLoopServiceMachPort + 160

        EOF
        """.trimIndent()
}
