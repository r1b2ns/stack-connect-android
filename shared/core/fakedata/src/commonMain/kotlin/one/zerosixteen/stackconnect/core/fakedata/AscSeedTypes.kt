package one.zerosixteen.stackconnect.core.fakedata

// What the App Store Connect demo is written in. AscCatalog expands it into versions, builds and reviews that agree
// with each other. Ages are in days before the start of the demo.

internal data class AscTeamSeed(
    val issuerId: String,
    val name: String,
    val teamId: String,
    val apps: List<AscAppSeed>,
    val people: List<AscPersonSeed>,
    val devices: List<AscDeviceSeed>,
    val certificates: List<AscCertificateSeed>,
)

internal data class AscAppSeed(
    val id: String,
    val name: String,
    val bundleId: String,
    val sku: String,
    val symbol: String,
    val color: String,
    val primaryCategory: String,
    val primarySubcategory: String? = null,
    val secondaryCategory: String? = null,
    val appStoreAgeRating: String = "FOUR_PLUS",
    val ageRatingAnswers: Map<String, String> = emptyMap(),
    val hasIPad: Boolean = true,
    /** Newest first. */
    val versions: List<AscVersionSeed>,
    val texts: List<Pair<String, AscText>>,
    val screenshotCaptions: List<String>,
    val reviews: List<AscReviewSeed>,
    val testFlight: AscTestFlightSeed? = null,
    val capabilities: List<String> = emptyList(),
    val storefrontRatings: Map<String, Pair<Double, Int>> = emptyMap(),
) {
    val iconUrl: String get() = fakeIconUrl(name, symbol, color)
}

internal data class AscText(
    val name: String,
    val subtitle: String,
    val description: String,
    val keywords: String,
    val promotionalText: String,
    val whatsNew: String,
)

internal data class AscVersionSeed(
    val platform: String,
    val version: String,
    val state: String,
    val createdDaysAgo: Double,
    val build: String,
    val releaseType: String = "AFTER_APPROVAL",
    /** For the release type `SCHEDULED`. */
    val releasesInDays: Double? = null,
    /** The day of an active phased release. */
    val phasedDay: Int? = null,
    val submittedDaysAgo: Double? = null,
)

internal data class AscReviewSeed(
    val rating: Int,
    val title: String,
    val body: String,
    val nickname: String,
    val territory: String,
    val daysAgo: Double,
    val reply: String? = null,
    val replyPending: Boolean = false,
)

internal data class AscTestFlightSeed(
    val version: String,
    val builds: List<String>,
    val whatToTest: String,
    val externalGroupName: String,
    /** The only build came from a pipeline this long ago, and is processed. */
    val deliveredHoursAgo: Double? = null,
)

internal data class AscPersonSeed(
    val firstName: String,
    val lastName: String,
    val email: String,
    val roles: List<String>,
    val allAppsVisible: Boolean = true,
    val provisioningAllowed: Boolean = false,
    val isPending: Boolean = false,
    val visibleAppIds: List<String> = emptyList(),
    val isTester: Boolean = true,
)

internal data class AscDeviceSeed(
    val name: String,
    val platform: String,
    val deviceClass: String,
    val model: String,
    val status: String = "ENABLED",
    val addedDaysAgo: Double,
)

internal data class AscCertificateSeed(
    val type: String,
    val owner: String,
    val expiresInDays: Double,
)
