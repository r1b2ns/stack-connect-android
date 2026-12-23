plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    // The paths of the FileProvider.
    android { androidResources { enable = true } }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.appstoreui)
            implementation(projects.shared.core.catalog)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.deliveries)
            implementation(projects.shared.core.files)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.now)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.sync)
        }
        androidMain.dependencies {
            implementation(projects.shared.core.security)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.exifinterface)
        }
        getByName("desktopTest").dependencies {
            // The screens are tested on the services of the demo, which keep the rules of the real ones.
            implementation(projects.shared.core.fakedata)
            implementation(projects.shared.core.secrets)
        }
    }
}
