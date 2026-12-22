package one.zerosixteen.stackconnect.core.fakedata

/** A Firebase project of the demo: what the provider of the Firebase account answers with. */
data class FakeFirebaseProject(
    val projectId: String,
    val projectNumber: String,
    val displayName: String,
    val locationId: String,
    val analyticsPropertyId: String,
    val dailyUsers: Int,
    val apps: List<FakeFirebaseApp>,
)

data class FakeFirebaseApp(
    val appId: String,
    val platform: Platform,
    val displayName: String,
    /** Bundle id or package name; `null` for the web. */
    val identifier: String?,
    val appStoreId: String? = null,
    val sha1: List<String> = emptyList(),
    val urls: List<String> = emptyList(),
) {
    enum class Platform { IOS, ANDROID, WEB }
}

internal object FirebaseCatalog {
    const val CLIENT_EMAIL = "firebase-adminsdk-x7k2p@northwind-labs.iam.example"

    val trailhead = FakeFirebaseProject(
        projectId = "trailhead-prod-4f2a1",
        projectNumber = "483920175624",
        displayName = "Trailhead",
        locationId = "us-central",
        analyticsPropertyId = "412903871",
        dailyUsers = 21_400,
        apps = listOf(
            FakeFirebaseApp(
                "1:483920175624:ios:8c1b2f3a4d5e6f70",
                FakeFirebaseApp.Platform.IOS,
                "Trailhead iOS",
                "com.northwind.trailhead",
                appStoreId = "6479201101",
            ),
            FakeFirebaseApp(
                "1:483920175624:android:3e9d7c1b5a2f4e60",
                FakeFirebaseApp.Platform.ANDROID,
                "Trailhead Android",
                "com.northwind.trailhead",
                sha1 = listOf("5e:8f:16:06:2e:a3:cd:2c:4a:0d:54:78:76:ba:a6:f3:8c:ab:f6:25"),
            ),
            FakeFirebaseApp(
                "1:483920175624:android:9a4c2e7f1d6b3a80",
                FakeFirebaseApp.Platform.ANDROID,
                "Trailhead Wear OS",
                "com.northwind.trailhead.wear",
            ),
            FakeFirebaseApp(
                "1:483920175624:web:b7e1d4c9a2f05e31",
                FakeFirebaseApp.Platform.WEB,
                "Trailhead Planner (Web)",
                identifier = null,
                urls = listOf("https://plan.trailhead.northwind.example"),
            ),
        ),
    )

    private val mosaic = FakeFirebaseProject(
        projectId = "mosaic-notes-91c0e",
        projectNumber = "719305846211",
        displayName = "Mosaic Notes",
        locationId = "europe-west",
        analyticsPropertyId = "398177420",
        dailyUsers = 35_800,
        apps = listOf(
            FakeFirebaseApp(
                "1:719305846211:ios:1f6a9c3e7b2d4f05",
                FakeFirebaseApp.Platform.IOS,
                "Mosaic Notes iOS",
                "com.northwind.mosaic",
                appStoreId = "6479201103",
            ),
            FakeFirebaseApp(
                "1:719305846211:ios:6d2b8e4a1c9f7e33",
                FakeFirebaseApp.Platform.IOS,
                "Mosaic Notes visionOS",
                "com.northwind.mosaic.vision",
            ),
            FakeFirebaseApp(
                "1:719305846211:android:c4a7e2b9d1f63a58",
                FakeFirebaseApp.Platform.ANDROID,
                "Mosaic Notes Android",
                "com.northwind.mosaic",
            ),
            FakeFirebaseApp(
                "1:719305846211:web:2e8b5d1a7c4f9b62",
                FakeFirebaseApp.Platform.WEB,
                "Mosaic Web",
                identifier = null,
                urls = listOf("https://app.mosaic.northwind.example"),
            ),
        ),
    )

    val projects = listOf(trailhead, mosaic)
}
