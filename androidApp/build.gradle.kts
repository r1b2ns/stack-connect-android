import java.util.Properties

plugins {
    id("stackconnect.android.application")
}

fun privateProperties(file: String) = Properties().apply {
    providers
        .fileContents(rootProject.layout.projectDirectory.file(file))
        .asText.orNull
        ?.let { load(it.reader()) }
}

// Private values never reach the repository: they are optional and come from local.properties.
val privateValues = privateProperties("local.properties")

// The key of the releases. Without signing.properties the release build is not signed.
val signing = privateProperties("signing.properties")

fun privateValue(name: String): String = "\"${privateValues.getProperty("stackconnect.$name").orEmpty()}\""

// Without a google-services.json the app has no Firebase: no analytics, no crash reports, default flags.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

android {
    namespace = "one.zerosixteen.stackconnect.android"
    defaultConfig {
        applicationId = "one.zerosixteen.stackconnect"
        versionCode = 2
        versionName = "0.0.2"
        // The Rust core has no other natives: without this the app would install on x86 and crash.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        buildConfigField("String", "PUSH_RELAY_URL", privateValue("pushRelayUrl"))
        buildConfigField("String", "GOOGLE_OAUTH_CLIENT_ID", privateValue("googleOAuthClientId"))
    }
    buildFeatures { buildConfig = true }
    // PreviewAccessibilityTest draws every screen of the app.
    testOptions { unitTests.all { it.maxHeapSize = "3g" } }
    if (signing.isNotEmpty()) {
        signingConfigs.create("release") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword") ?: storePassword
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(projects.shared.core.analytics)
    implementation(projects.shared.core.appstoreui)
    implementation(projects.shared.core.backup)
    implementation(projects.shared.core.billing)
    implementation(projects.shared.core.common)
    implementation(projects.shared.core.database)
    implementation(projects.shared.core.deliveries)
    implementation(projects.shared.core.files)
    implementation(projects.shared.core.flags)
    implementation(projects.shared.core.model)
    implementation(projects.shared.core.navigation)
    implementation(projects.shared.core.network)
    implementation(projects.shared.core.preferences)
    implementation(projects.shared.core.providers)
    implementation(projects.shared.core.push)
    implementation(projects.shared.core.resources)
    implementation(projects.shared.core.rustcore)
    implementation(projects.shared.core.secrets)
    implementation(projects.shared.core.security)
    implementation(projects.shared.core.sync)
    implementation(projects.shared.feature.accounts)
    implementation(projects.shared.feature.appstore)
    implementation(projects.shared.feature.appstoreteam)
    implementation(projects.shared.feature.authenticator)
    implementation(projects.shared.feature.billing)
    implementation(projects.shared.feature.code)
    implementation(projects.shared.feature.firebase)
    implementation(projects.shared.feature.googleplay)
    implementation(projects.shared.feature.now)
    implementation(projects.shared.feature.onboarding)
    implementation(projects.shared.feature.projects)
    implementation(projects.shared.feature.push)
    implementation(projects.shared.feature.settings)
    implementation(projects.shared.feature.shell)
    debugImplementation(projects.shared.core.fakedata)
    debugImplementation(projects.shared.core.designsystem)
    debugImplementation(projects.shared.feature.gallery)
    // The debug inspector. Named only in src/debug: release builds get no part of it, not even its no-op artifacts.
    debugImplementation(projects.shared.core.networkaudit)
    debugImplementation(libs.stackaudit.core)
    debugImplementation(libs.stackaudit.ktor)
    debugImplementation(libs.stackaudit.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.coil.compose)
    implementation(libs.koin.android)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.accessibility.checks)
    testImplementation(libs.junit)
    testImplementation(libs.koin.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}
