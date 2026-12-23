plugins {
    id("stackconnect.kmp.compose")
}

kotlin {
    // The paths of the FileProvider.
    android { androidResources { enable = true } }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.common)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            implementation(projects.shared.core.security)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.koin.android)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.play.review)
        }
        getByName("androidHostTest").dependencies {
            implementation(projects.shared.core.testing)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
        }
    }
}
