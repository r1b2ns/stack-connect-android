plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            implementation(projects.shared.core.model)
            api(libs.androidx.datastore.preferences)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.turbine)
        }
    }
}
