plugins {
    id("stackconnect.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.model)
            api(libs.navigation.compose)
        }
    }
}
