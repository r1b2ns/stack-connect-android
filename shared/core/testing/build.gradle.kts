plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.model)
            api(projects.shared.core.preferences)
            api(projects.shared.core.secrets)
            api(libs.kotlinx.coroutines.test)
        }
    }
}
