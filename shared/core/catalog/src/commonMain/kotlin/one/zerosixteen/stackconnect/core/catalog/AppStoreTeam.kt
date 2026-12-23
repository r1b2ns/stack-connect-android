package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_financial_reports_sales_and
import one.zerosixteen.stackconnect.core.resources.access_to_reports
import one.zerosixteen.stackconnect.core.resources.account_holder
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.admin
import one.zerosixteen.stackconnect.core.resources.app_manager
import one.zerosixteen.stackconnect.core.resources.apple_development
import one.zerosixteen.stackconnect.core.resources.apple_distribution
import one.zerosixteen.stackconnect.core.resources.apple_pay
import one.zerosixteen.stackconnect.core.resources.apple_pay_merchant_identity_certificate
import one.zerosixteen.stackconnect.core.resources.apple_pay_payment_processing_certificate
import one.zerosixteen.stackconnect.core.resources.apple_push_notification_service_ssl
import one.zerosixteen.stackconnect.core.resources.apple_push_notification_service_ssl_4cc4
import one.zerosixteen.stackconnect.core.resources.cloud_managed_app_distribution
import one.zerosixteen.stackconnect.core.resources.cloud_managed_developer_id
import one.zerosixteen.stackconnect.core.resources.create_apps
import one.zerosixteen.stackconnect.core.resources.create_individual_app_store_connect_api
import one.zerosixteen.stackconnect.core.resources.create_new_apps_and_bundle_identifiers
import one.zerosixteen.stackconnect.core.resources.customer_support
import one.zerosixteen.stackconnect.core.resources.developer
import one.zerosixteen.stackconnect.core.resources.developer_id_application
import one.zerosixteen.stackconnect.core.resources.developer_id_installer
import one.zerosixteen.stackconnect.core.resources.developer_id_kext
import one.zerosixteen.stackconnect.core.resources.development
import one.zerosixteen.stackconnect.core.resources.disabled
import one.zerosixteen.stackconnect.core.resources.distribution
import one.zerosixteen.stackconnect.core.resources.download_sales_finance_and_payment
import one.zerosixteen.stackconnect.core.resources.enabled
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.finance
import one.zerosixteen.stackconnect.core.resources.full_access_to_everything_including
import one.zerosixteen.stackconnect.core.resources.generate_individual_keys
import one.zerosixteen.stackconnect.core.resources.grants_additional_access_in_app_store
import one.zerosixteen.stackconnect.core.resources.identity_access
import one.zerosixteen.stackconnect.core.resources.invalid
import one.zerosixteen.stackconnect.core.resources.ios_ad_hoc
import one.zerosixteen.stackconnect.core.resources.ios_app_development
import one.zerosixteen.stackconnect.core.resources.ios_app_store
import one.zerosixteen.stackconnect.core.resources.ios_development
import one.zerosixteen.stackconnect.core.resources.ios_distribution
import one.zerosixteen.stackconnect.core.resources.ios_distribution_app_store_connect_and
import one.zerosixteen.stackconnect.core.resources.ios_in_house
import one.zerosixteen.stackconnect.core.resources.mac_app_distribution
import one.zerosixteen.stackconnect.core.resources.mac_app_store
import one.zerosixteen.stackconnect.core.resources.mac_catalyst_app_store
import one.zerosixteen.stackconnect.core.resources.mac_catalyst_development
import one.zerosixteen.stackconnect.core.resources.mac_catalyst_direct
import one.zerosixteen.stackconnect.core.resources.mac_development
import one.zerosixteen.stackconnect.core.resources.mac_direct
import one.zerosixteen.stackconnect.core.resources.mac_distribution
import one.zerosixteen.stackconnect.core.resources.mac_installer_distribution
import one.zerosixteen.stackconnect.core.resources.manage_apps_builds_testflight_and
import one.zerosixteen.stackconnect.core.resources.manage_builds_certificates_and
import one.zerosixteen.stackconnect.core.resources.manage_marketing_metadata_promotional
import one.zerosixteen.stackconnect.core.resources.manage_most_areas_including_users_apps
import one.zerosixteen.stackconnect.core.resources.marketing
import one.zerosixteen.stackconnect.core.resources.order_type_id_certificate
import one.zerosixteen.stackconnect.core.resources.pass_type_id
import one.zerosixteen.stackconnect.core.resources.pass_type_id_certificate
import one.zerosixteen.stackconnect.core.resources.read_only
import one.zerosixteen.stackconnect.core.resources.respond_to_customer_reviews_and_view_app
import one.zerosixteen.stackconnect.core.resources.sales_8de4
import one.zerosixteen.stackconnect.core.resources.swift_package_certificate
import one.zerosixteen.stackconnect.core.resources.swift_package_collection_certificate
import one.zerosixteen.stackconnect.core.resources.tvos_ad_hoc
import one.zerosixteen.stackconnect.core.resources.tvos_app_store
import one.zerosixteen.stackconnect.core.resources.tvos_development
import one.zerosixteen.stackconnect.core.resources.tvos_in_house
import one.zerosixteen.stackconnect.core.resources.use_cloud_managed_developer_id_signing
import one.zerosixteen.stackconnect.core.resources.use_xcode_cloud_to_sign_and_distribute
import one.zerosixteen.stackconnect.core.resources.view_only_access_to_app_store_connect
import one.zerosixteen.stackconnect.core.resources.view_sales_and_download_reports_read
import one.zerosixteen.stackconnect.core.resources.voip_services_certificate
import one.zerosixteen.stackconnect.core.resources.watchkit_services_certificate
import one.zerosixteen.stackconnect.core.resources.website_push_id_certificate
import kotlin.time.Instant

/** The roles of App Store Connect and the combinations it accepts: it refuses the others with a 409. */
object UserRoles {
    const val ACCOUNT_HOLDER = "ACCOUNT_HOLDER"
    const val CREATE_APPS = "CREATE_APPS"
    const val GENERATE_INDIVIDUAL_KEYS = "GENERATE_INDIVIDUAL_KEYS"

    /** The main roles a person can be given, in the order of the editor. The account holder is not one of them. */
    val assignable: List<String> = listOf(
        "ADMIN",
        "FINANCE",
        "SALES",
        "MARKETING",
        "APP_MANAGER",
        "DEVELOPER",
        "ACCESS_TO_REPORTS",
        "CUSTOMER_SUPPORT",
        "READ_ONLY",
    )

    private val primary = listOf(ACCOUNT_HOLDER) + assignable
    val addOns: List<String> = listOf(CREATE_APPS, GENERATE_INDIVIDUAL_KEYS)
    private val cloudManaged = listOf("CLOUD_MANAGED_APP_DISTRIBUTION", "CLOUD_MANAGED_DEVELOPER_ID")
    private val appManagement = setOf("APP_MANAGER", "DEVELOPER")

    fun primaryOf(roles: List<String>): String? = primary.firstOrNull { it in roles }

    /** Apple's website can give several main roles, the app one. */
    fun primariesOf(roles: List<String>): List<String> = primary.filter { it in roles }

    fun addOnsOf(role: String): List<String> = when (role) {
        "MARKETING" -> listOf(CREATE_APPS)
        in appManagement -> addOns
        else -> emptyList()
    }

    fun allowsProvisioning(role: String): Boolean = role in appManagement

    /** Apple gives and takes these: shown, never offered. */
    fun cloudManagedOf(roles: List<String>): List<String> = cloudManaged.filter { it in roles }

    /** What to send for a person who has [current]: the main role, the add-ons it allows, and what Apple manages when the role stays. */
    fun compose(primaryRole: String, selectedAddOns: Set<String>, current: List<String>): List<String> =
        listOf(primaryRole) + addOnsOf(primaryRole).filter { it in selectedAddOns } +
            if (primaryRole == primaryOf(current)) cloudManagedOf(current) else emptyList()

    @Suppress("CyclomaticComplexMethod")
    fun name(role: String): UiText = when (role) {
        ACCOUNT_HOLDER -> UiText.of(Res.string.account_holder)
        "ADMIN" -> UiText.of(Res.string.admin)
        "FINANCE" -> UiText.of(Res.string.finance)
        "SALES" -> UiText.of(Res.string.sales_8de4)
        "MARKETING" -> UiText.of(Res.string.marketing)
        "APP_MANAGER" -> UiText.of(Res.string.app_manager)
        "DEVELOPER" -> UiText.of(Res.string.developer)
        "ACCESS_TO_REPORTS" -> UiText.of(Res.string.access_to_reports)
        "CUSTOMER_SUPPORT" -> UiText.of(Res.string.customer_support)
        "READ_ONLY" -> UiText.of(Res.string.read_only)
        CREATE_APPS -> UiText.of(Res.string.create_apps)
        "CLOUD_MANAGED_APP_DISTRIBUTION" -> UiText.of(Res.string.cloud_managed_app_distribution)
        "CLOUD_MANAGED_DEVELOPER_ID" -> UiText.of(Res.string.cloud_managed_developer_id)
        GENERATE_INDIVIDUAL_KEYS -> UiText.of(Res.string.generate_individual_keys)
        else -> UiText.Plain(readableRaw(role))
    }

    @Suppress("CyclomaticComplexMethod")
    fun description(role: String): UiText = when (role) {
        ACCOUNT_HOLDER -> UiText.of(Res.string.full_access_to_everything_including)
        "ADMIN" -> UiText.of(Res.string.manage_most_areas_including_users_apps)
        "FINANCE" -> UiText.of(Res.string.access_financial_reports_sales_and)
        "SALES" -> UiText.of(Res.string.view_sales_and_download_reports_read)
        "MARKETING" -> UiText.of(Res.string.manage_marketing_metadata_promotional)
        "APP_MANAGER" -> UiText.of(Res.string.manage_apps_builds_testflight_and)
        "DEVELOPER" -> UiText.of(Res.string.manage_builds_certificates_and)
        "ACCESS_TO_REPORTS" -> UiText.of(Res.string.download_sales_finance_and_payment)
        "CUSTOMER_SUPPORT" -> UiText.of(Res.string.respond_to_customer_reviews_and_view_app)
        "READ_ONLY" -> UiText.of(Res.string.view_only_access_to_app_store_connect)
        CREATE_APPS -> UiText.of(Res.string.create_new_apps_and_bundle_identifiers)
        "CLOUD_MANAGED_APP_DISTRIBUTION" -> UiText.of(Res.string.use_xcode_cloud_to_sign_and_distribute)
        "CLOUD_MANAGED_DEVELOPER_ID" -> UiText.of(Res.string.use_cloud_managed_developer_id_signing)
        GENERATE_INDIVIDUAL_KEYS -> UiText.of(Res.string.create_individual_app_store_connect_api)
        else -> UiText.of(Res.string.grants_additional_access_in_app_store)
    }
}

/** A kind of certificate the wizard offers. */
data class CertificateKind(
    val name: UiText,
    /** `null`: only the website makes it. */
    val raw: String?,
    val needs: Requirement? = null,
) {
    enum class Requirement { PASS_TYPE_ID, MERCHANT_ID }
}

object CertificateTypes {
    fun name(raw: String): UiText = when (raw) {
        "IOS_DEVELOPMENT" -> UiText.of(Res.string.ios_development)
        "IOS_DISTRIBUTION" -> UiText.of(Res.string.ios_distribution)
        "MAC_APP_DEVELOPMENT" -> UiText.of(Res.string.mac_development)
        "MAC_APP_DISTRIBUTION" -> UiText.of(Res.string.mac_distribution)
        "MAC_INSTALLER_DISTRIBUTION" -> UiText.of(Res.string.mac_installer_distribution)
        "DEVELOPMENT" -> UiText.of(Res.string.development)
        "DISTRIBUTION" -> UiText.of(Res.string.distribution)
        "DEVELOPER_ID_APPLICATION", "DEVELOPER_ID_APPLICATION_G2" -> UiText.of(Res.string.developer_id_application)
        "DEVELOPER_ID_KEXT", "DEVELOPER_ID_KEXT_G2" -> UiText.of(Res.string.developer_id_kext)
        "PASS_TYPE_ID", "PASS_TYPE_ID_WITH_NFC" -> UiText.of(Res.string.pass_type_id)
        "APPLE_PAY", "APPLE_PAY_MERCHANT_IDENTITY", "APPLE_PAY_PSP_IDENTITY", "APPLE_PAY_RSA" -> UiText.of(Res.string.apple_pay)
        "IDENTITY_ACCESS" -> UiText.of(Res.string.identity_access)
        else -> UiText.Plain(raw)
    }

    val software: List<CertificateKind> = listOf(
        CertificateKind(UiText.of(Res.string.apple_development), "DEVELOPMENT"),
        CertificateKind(UiText.of(Res.string.apple_distribution), "DISTRIBUTION"),
        CertificateKind(UiText.of(Res.string.ios_app_development), "IOS_DEVELOPMENT"),
        CertificateKind(UiText.of(Res.string.ios_distribution_app_store_connect_and), "IOS_DISTRIBUTION"),
        CertificateKind(UiText.of(Res.string.mac_development), "MAC_APP_DEVELOPMENT"),
        CertificateKind(UiText.of(Res.string.mac_app_distribution), "MAC_APP_DISTRIBUTION"),
        CertificateKind(UiText.of(Res.string.mac_installer_distribution), "MAC_INSTALLER_DISTRIBUTION"),
        CertificateKind(UiText.of(Res.string.developer_id_installer), null),
        CertificateKind(UiText.of(Res.string.developer_id_application), "DEVELOPER_ID_APPLICATION_G2"),
    )

    val services: List<CertificateKind> = listOf(
        CertificateKind(UiText.of(Res.string.apple_push_notification_service_ssl_4cc4), null),
        CertificateKind(UiText.of(Res.string.apple_push_notification_service_ssl), null),
        CertificateKind(UiText.of(Res.string.pass_type_id_certificate), "PASS_TYPE_ID", CertificateKind.Requirement.PASS_TYPE_ID),
        CertificateKind(UiText.of(Res.string.order_type_id_certificate), null),
        CertificateKind(UiText.of(Res.string.website_push_id_certificate), null),
        CertificateKind(UiText.of(Res.string.swift_package_collection_certificate), null),
        CertificateKind(UiText.of(Res.string.swift_package_certificate), null),
        CertificateKind(UiText.of(Res.string.watchkit_services_certificate), null),
        CertificateKind(UiText.of(Res.string.voip_services_certificate), null),
        CertificateKind(UiText.of(Res.string.apple_pay_payment_processing_certificate), null),
        CertificateKind(
            UiText.of(Res.string.apple_pay_merchant_identity_certificate),
            "APPLE_PAY_MERCHANT_IDENTITY",
            CertificateKind.Requirement.MERCHANT_ID,
        ),
    )
}

/** A kind of provisioning profile, and what can go in one. */
enum class ProfileKind(val raw: String, val section: Section, val needsDevices: Boolean, val isDevelopment: Boolean = false) {
    IOS_DEVELOPMENT("IOS_APP_DEVELOPMENT", Section.IOS, needsDevices = true, isDevelopment = true),
    IOS_APP_STORE("IOS_APP_STORE", Section.IOS, needsDevices = false),
    IOS_AD_HOC("IOS_APP_ADHOC", Section.IOS, needsDevices = true),
    IOS_IN_HOUSE("IOS_APP_INHOUSE", Section.IOS, needsDevices = false),
    MAC_DEVELOPMENT("MAC_APP_DEVELOPMENT", Section.MAC_OS, needsDevices = true, isDevelopment = true),
    MAC_APP_STORE("MAC_APP_STORE", Section.MAC_OS, needsDevices = false),
    MAC_DIRECT("MAC_APP_DIRECT", Section.MAC_OS, needsDevices = false),
    TVOS_DEVELOPMENT("TVOS_APP_DEVELOPMENT", Section.TV_OS, needsDevices = true, isDevelopment = true),
    TVOS_APP_STORE("TVOS_APP_STORE", Section.TV_OS, needsDevices = false),
    TVOS_AD_HOC("TVOS_APP_ADHOC", Section.TV_OS, needsDevices = true),
    TVOS_IN_HOUSE("TVOS_APP_INHOUSE", Section.TV_OS, needsDevices = false),
    CATALYST_DEVELOPMENT("MAC_CATALYST_APP_DEVELOPMENT", Section.MAC_CATALYST, needsDevices = true, isDevelopment = true),
    CATALYST_APP_STORE("MAC_CATALYST_APP_STORE", Section.MAC_CATALYST, needsDevices = false),
    CATALYST_DIRECT("MAC_CATALYST_APP_DIRECT", Section.MAC_CATALYST, needsDevices = false),
    ;

    enum class Section { IOS, MAC_OS, TV_OS, MAC_CATALYST }

    val label: UiText get() = name(raw)

    fun accepts(identifier: BundleIdentifierModel): Boolean =
        identifier.platform == "UNIVERSAL" || identifier.platform == if (section == Section.MAC_OS) "MAC_OS" else "IOS"

    fun accepts(certificate: CertificateModel): Boolean = certificate.certificateType in when {
        isDevelopment && section == Section.MAC_OS -> setOf("DEVELOPMENT", "MAC_APP_DEVELOPMENT")

        isDevelopment -> setOf("DEVELOPMENT", "IOS_DEVELOPMENT")

        // Outside the store only a Developer ID works.
        this == MAC_DIRECT || this == CATALYST_DIRECT -> setOf("DEVELOPER_ID_APPLICATION", "DEVELOPER_ID_APPLICATION_G2")

        section == Section.MAC_OS -> setOf("DISTRIBUTION", "MAC_APP_DISTRIBUTION", "MAC_INSTALLER_DISTRIBUTION")

        else -> setOf("DISTRIBUTION", "IOS_DISTRIBUTION")
    }

    fun accepts(device: DeviceModel): Boolean =
        if (section == Section.MAC_OS) device.platform == "MAC_OS" else device.platform == "IOS" || device.platform == null

    companion object {
        fun name(raw: String): UiText = when (raw) {
            "IOS_APP_DEVELOPMENT" -> UiText.of(Res.string.ios_development)
            "IOS_APP_STORE" -> UiText.of(Res.string.ios_app_store)
            "IOS_APP_ADHOC" -> UiText.of(Res.string.ios_ad_hoc)
            "IOS_APP_INHOUSE" -> UiText.of(Res.string.ios_in_house)
            "MAC_APP_DEVELOPMENT" -> UiText.of(Res.string.mac_development)
            "MAC_APP_STORE" -> UiText.of(Res.string.mac_app_store)
            "MAC_APP_DIRECT" -> UiText.of(Res.string.mac_direct)
            "TVOS_APP_DEVELOPMENT" -> UiText.of(Res.string.tvos_development)
            "TVOS_APP_STORE" -> UiText.of(Res.string.tvos_app_store)
            "TVOS_APP_ADHOC" -> UiText.of(Res.string.tvos_ad_hoc)
            "TVOS_APP_INHOUSE" -> UiText.of(Res.string.tvos_in_house)
            "MAC_CATALYST_APP_DEVELOPMENT" -> UiText.of(Res.string.mac_catalyst_development)
            "MAC_CATALYST_APP_STORE" -> UiText.of(Res.string.mac_catalyst_app_store)
            "MAC_CATALYST_APP_DIRECT" -> UiText.of(Res.string.mac_catalyst_direct)
            else -> UiText.Plain(raw)
        }
    }
}

/** One word: that it expired counts more than what its state says. */
fun ProvisioningProfileModel.label(now: Instant): StatusLabel = when {
    isExpired(now) -> UiText.of(Res.string.expired) with StatusTone.ERROR
    profileState == "ACTIVE" -> UiText.of(Res.string.active) with StatusTone.SUCCESS
    else -> UiText.of(Res.string.invalid) with StatusTone.ERROR
}

val DeviceModel.label: StatusLabel
    get() = if (isEnabled) UiText.of(Res.string.enabled) with StatusTone.SUCCESS else UiText.of(Res.string.disabled) with StatusTone.NEUTRAL

/** Product names: not translated. */
fun deviceClassName(raw: String?): String = when (raw) {
    "IPHONE" -> "iPhone"
    "IPAD" -> "iPad"
    "IPOD" -> "iPod"
    "APPLE_TV" -> "Apple TV"
    "APPLE_WATCH" -> "Apple Watch"
    "APPLE_VISION_PRO" -> "Apple Vision Pro"
    "MAC" -> "Mac"
    null -> MISSING
    else -> raw
}

/** What an identifier can do. Names of technologies of Apple: not translated. */
object Capabilities {
    fun name(raw: String): String = names[raw] ?: readableRaw(raw)

    /** What the app can turn on. The others show when they already are. */
    val addable: List<String> get() = names.keys.take(ADDABLE)

    private const val ADDABLE = 28

    private val names = linkedMapOf(
        "ICLOUD" to "iCloud",
        "IN_APP_PURCHASE" to "In-App Purchase",
        "GAME_CENTER" to "Game Center",
        "PUSH_NOTIFICATIONS" to "Push Notifications",
        "WALLET" to "Wallet",
        "INTER_APP_AUDIO" to "Inter-App Audio",
        "MAPS" to "Maps",
        "ASSOCIATED_DOMAINS" to "Associated Domains",
        "PERSONAL_VPN" to "Personal VPN",
        "APP_GROUPS" to "App Groups",
        "HEALTHKIT" to "HealthKit",
        "HOMEKIT" to "HomeKit",
        "WIRELESS_ACCESSORY_CONFIGURATION" to "Wireless Accessory Configuration",
        "APPLE_PAY" to "Apple Pay",
        "DATA_PROTECTION" to "Data Protection",
        "SIRIKIT" to "SiriKit",
        "NETWORK_EXTENSIONS" to "Network Extensions",
        "MULTIPATH" to "Multipath",
        "HOT_SPOT" to "Hotspot",
        "NFC_TAG_READING" to "NFC Tag Reading",
        "CLASSKIT" to "ClassKit",
        "AUTOFILL_CREDENTIAL_PROVIDER" to "AutoFill Credential Provider",
        "ACCESS_WIFI_INFORMATION" to "Access Wi-Fi Information",
        "NETWORK_CUSTOM_PROTOCOL" to "Network Custom Protocol",
        "COREMEDIA_HLS_LOW_LATENCY" to "Low Latency HLS",
        "SYSTEM_EXTENSION_INSTALL" to "System Extension",
        "USER_MANAGEMENT" to "User Management",
        "APPLE_ID_AUTH" to "Sign in with Apple",
        "FONT_INSTALLATION" to "Font Installation",
        "CARPLAY_CHARGING" to "CarPlay (Charging)",
        "CARPLAY_AUDIO" to "CarPlay (Audio)",
        "CARPLAY_COMMUNICATION" to "CarPlay (Communication)",
        "CARPLAY_QUICK_ORDERING" to "CarPlay (Quick Ordering)",
        "CARPLAY_DRIVING_TASK" to "CarPlay (Driving Task)",
        "CARPLAY_PARKING" to "CarPlay (Parking)",
        "CARPLAY_PLAYABLE_CONTENT" to "CarPlay (Playable Content)",
        "FAMILY_CONTROLS" to "Family Controls",
        "DRIVERKIT" to "DriverKit",
        "FILE_PROVIDER_TESTING_MODE" to "File Provider Testing Mode",
        "GROUP_ACTIVITIES" to "Group Activities",
        "EXTENDED_VIRTUAL_ADDRESSING" to "Extended Virtual Addressing",
        "INCREASED_MEMORY_LIMIT" to "Increased Memory Limit",
        "WEATHERKIT" to "WeatherKit",
        "MUSICKIT" to "MusicKit",
        "SHALLOW_DEPTH_AND_PRESSURE" to "Shallow Depth and Pressure",
        "JOURNALING_SUGGESTIONS" to "Journaling Suggestions",
        "MATTER" to "Matter",
        "MEDIA_DEVICE_DISCOVERY" to "Media Device Discovery",
        "ON_DEMAND_INSTALL_CAPABLE" to "On Demand Resources / App Clips",
        "BACKGROUND_ASSETS" to "Background Assets",
        "MANAGED_APP_INSTALLATION" to "Managed App Installation",
        "SHARED_WITH_YOU" to "Shared with You",
    )
}
