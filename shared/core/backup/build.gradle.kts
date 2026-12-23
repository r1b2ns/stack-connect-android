plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.model)
            api(projects.shared.core.resources)
            api(projects.shared.core.sync)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.secrets)
            implementation(libs.koin.core)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
