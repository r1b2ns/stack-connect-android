import java.time.Duration

plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    // The paths of the FileProvider.
    android { androidResources { enable = true } }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.backup)
            implementation(projects.shared.core.common)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.networkaudit)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.secrets)
            implementation(projects.shared.core.security)
            implementation(projects.shared.core.sync)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.koin.android)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.fakedata)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.robolectric)
        }
    }
}

// A screen that never gets idle would hold the build for ever.
tasks.withType<Test>().configureEach { timeout = Duration.ofMinutes(5) }
