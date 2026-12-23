package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.resources.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class CatalogTest {
    @Test
    fun removedFromSaleReadsTheSameWhoeverDidIt() {
        assertEquals(AppStoreState.REMOVED_FROM_SALE.label, AppStoreState.DEVELOPER_REMOVED_FROM_SALE.label)
        assertEquals(StatusTone.ERROR, AppStoreState.INVALID_BINARY.label.tone)
        assertEquals(AppStoreState.ACCEPTED.label.text, AppStoreState.ACCEPTED.activity)
    }

    @Test
    fun unknownStatesShowWhatTheServiceSaid() {
        assertEquals(StatusLabel(UiText.Plain("NEW_STATE"), StatusTone.NEUTRAL), ReviewSubmissionStates.label("NEW_STATE"))
        assertEquals(UiText.Plain("–"), ReviewSubmissionStates.label(null).text)
        assertEquals(UiText.Plain("–"), BuildStates.processing("NEW").text)
        assertEquals(UiText.Plain("NEW"), BuildStates.beta("NEW").text)
    }

    @Test
    fun aBuildShowsWhatMattersMost() {
        val build = BuildModel(id = "1", processingState = "VALID", externalBuildState = "IN_BETA_REVIEW")
        assertEquals(BuildStates.beta("IN_BETA_REVIEW"), build.betaLabel)
        assertEquals(BuildStates.processing("VALID"), build.copy(externalBuildState = "NOT_APPLICABLE").betaLabel)
        assertEquals(BuildStates.processing("FAILED"), build.copy(processingState = "FAILED").betaLabel)
        assertEquals(BuildStates.beta("EXPIRED"), build.copy(isExpired = true).betaLabel)
    }

    @Test
    fun aPhasedReleaseShowsItsDayOnlyWhileItRuns() {
        val phased = PhasedReleaseModel(id = "1", state = PhasedReleaseStatus.PAUSED, currentDayNumber = 3)
        assertEquals(listOf<Any>(3), assertIs<UiText.Resource>(phased.runningText).arguments)
        assertNull(phased.copy(state = PhasedReleaseStatus.COMPLETE).runningText)
    }

    @Test
    fun ageRatings() {
        assertEquals(UiText.Plain("17+"), AgeRatings.rating("SEVENTEEN_PLUS"))
        assertEquals(UiText.Plain("9+"), AgeRatings.rating("9PLUS"))
        assertEquals(UiText.Plain("TWENTY_ONE_PLUS"), AgeRatings.rating("TWENTY_ONE_PLUS"))
        assertEquals(AgeRatings.frequency("NONE"), AgeRatings.rating("NONE"))
    }

    @Test
    fun rolesAreComposedTheWayAppleAccepts() {
        val current = listOf("CREATE_APPS", "APP_MANAGER", "CLOUD_MANAGED_DEVELOPER_ID")
        assertEquals("APP_MANAGER", UserRoles.primaryOf(current))
        val both = setOf("GENERATE_INDIVIDUAL_KEYS", "CREATE_APPS")
        assertEquals(
            listOf("APP_MANAGER", "CREATE_APPS", "GENERATE_INDIVIDUAL_KEYS", "CLOUD_MANAGED_DEVELOPER_ID"),
            UserRoles.compose("APP_MANAGER", both, current),
        )
        assertEquals(listOf("MARKETING", "CREATE_APPS"), UserRoles.compose("MARKETING", both, current))
        assertEquals(listOf("ADMIN"), UserRoles.compose("ADMIN", both, current))
        assertTrue(UserRoles.allowsProvisioning("DEVELOPER"))
        assertFalse(UserRoles.allowsProvisioning("ADMIN"))
        assertFalse(UserRoles.ACCOUNT_HOLDER in UserRoles.assignable)
        assertEquals(UiText.Plain("Some New Role"), UserRoles.name("SOME_NEW_ROLE"))
    }

    @Test
    fun aProfileAcceptsOnlyWhatFits() {
        fun certificate(type: String) = CertificateModel("1", "c", "c", type)

        fun device(platform: String?) = DeviceModel(id = "1", name = "d", platform = platform, status = "ENABLED")

        fun identifier(platform: String) = BundleIdentifierModel("1", "com.example", "App", platform)
        assertTrue(ProfileKind.IOS_DEVELOPMENT.accepts(certificate("DEVELOPMENT")))
        assertTrue(ProfileKind.TVOS_DEVELOPMENT.accepts(certificate("IOS_DEVELOPMENT")))
        assertFalse(ProfileKind.MAC_DEVELOPMENT.accepts(certificate("IOS_DEVELOPMENT")))
        assertTrue(ProfileKind.MAC_APP_STORE.accepts(certificate("MAC_INSTALLER_DISTRIBUTION")))
        assertFalse(ProfileKind.IOS_APP_STORE.accepts(certificate("DEVELOPMENT")))
        assertTrue(ProfileKind.CATALYST_DEVELOPMENT.accepts(device(null)))
        assertFalse(ProfileKind.MAC_DEVELOPMENT.accepts(device(null)))
        assertTrue(ProfileKind.MAC_DIRECT.accepts(identifier("UNIVERSAL")))
        assertFalse(ProfileKind.MAC_DIRECT.accepts(identifier("IOS")))
        assertEquals(14, ProfileKind.entries.size)
        for (kind in ProfileKind.entries) assertIs<UiText.Resource>(kind.label)
    }

    @Test
    fun anExpiredProfileIsNotActive() {
        val now = Instant.parse("2026-01-10T00:00:00Z")
        val profile = ProvisioningProfileModel("1", "p", "IOS_APP_STORE", "ACTIVE", expirationDate = now)
        assertEquals(StatusTone.SUCCESS, profile.label(now).tone)
        assertEquals(StatusTone.ERROR, profile.label(Instant.parse("2026-01-11T00:00:00Z")).tone)
    }

    @Test
    fun capabilities() {
        assertEquals(28, Capabilities.addable.size)
        assertEquals("APPLE_ID_AUTH", Capabilities.addable.last())
        assertEquals("Some New Type", Capabilities.name("SOME_NEW_TYPE"))
        assertEquals("DATA_PROTECTION" to "Data Protection", Capabilities.addable[14] to Capabilities.name("DATA_PROTECTION"))
    }

    @Test
    fun categoriesKeepWhatAnAppUses() {
        val all = AppStoreCategories.all
        assertEquals(26, all.size)
        assertEquals(16, all.first { it.id == "GAMES" }.subcategoryIds.size)
        assertEquals(UiText.Plain("Virtual & Reality"), AppStoreCategories.name("GAMES_VIRTUAL_AND_REALITY"))

        val some = listOf(AppCategoryModel("BOOKS"), AppCategoryModel("GAMES", listOf("GAMES_WORD")))
        assertEquals(some, AppStoreCategories.ensuring(listOf(null, "", "BOOKS", "GAMES_WORD"), some))
        assertEquals(
            listOf("GAMES_WORD", "GAMES_NEW"),
            AppStoreCategories.ensuring(listOf("GAMES_NEW"), some).last().subcategoryIds,
        )
        val withStickers = AppStoreCategories.ensuring(listOf("STICKERS_ART", "MUSIC", "FUTURE"), some)
        assertEquals(listOf("BOOKS", "GAMES", "STICKERS", "MUSIC", "FUTURE"), withStickers.map { it.id })
    }

    @Test
    fun screenshotSizes() {
        assertEquals(listOf<Any>("iPhone", "6.7"), assertIs<UiText.Resource>(ScreenshotDisplays.name("APP_IPHONE_67")).arguments)
        assertEquals(listOf<Any>("iPad Pro", "11"), assertIs<UiText.Resource>(ScreenshotDisplays.name("APP_IPAD_PRO_3GEN_11")).arguments)
        assertEquals(UiText.Plain("Apple TV"), ScreenshotDisplays.name("APP_APPLE_TV"))
        assertEquals(UiText.Plain("iPhone 99 Pro"), ScreenshotDisplays.name("APP_IPHONE_99_PRO"))
        val messages = assertIs<UiText.Resource>(ScreenshotDisplays.name("IMESSAGE_APP_IPAD_105"))
        assertEquals(ScreenshotDisplays.name("APP_IPAD_105"), messages.arguments.single())
    }

    @Test
    fun alertsNameTheTrackAndTheRelease() {
        val alert = GooglePlayReleaseAlert(
            "a",
            "com.example",
            "App",
            "production",
            null,
            GooglePlayReleaseAlert.Kind.RolloutChanged(0.1, 0.5),
        )
        val body = assertIs<UiText.Resource>(alert.body { "${(it * 100).toInt()}%" })
        assertEquals(listOf("10%", "50%", untitledRelease), body.arguments.drop(1))
        val review = alert.copy(kind = GooglePlayReleaseAlert.Kind.Lifecycle(GooglePlayReleaseLifecycleState.InReview))
        val halted = alert.copy(kind = GooglePlayReleaseAlert.Kind.RolloutHalted(null))
        assertEquals(3, setOf(review, halted, alert).map { it.body { "" } }.toSet().size)
    }
}
