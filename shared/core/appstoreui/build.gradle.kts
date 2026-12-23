plugins {
    id("stackconnect.kmp.compose")
}

// What the screens of App Store Connect share: features never depend on each other.
kotlin {
    // The paths of the FileProvider.
    android { androidResources { enable = true } }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.analytics)
            implementation(projects.shared.core.catalog)
            implementation(projects.shared.core.common)
            implementation(projects.shared.core.designsystem)
            implementation(projects.shared.core.model)
            implementation(projects.shared.core.network)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.resources)
            implementation(projects.shared.core.sync)
            implementation(libs.coil.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.compose)
        }
        androidMain.dependencies {
            implementation(projects.shared.core.security)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
        }
    }
}
