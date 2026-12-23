plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.networkaudit)
            api(libs.ktor.client.core)
            implementation(projects.shared.core.resources)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.coil.network.ktor3)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.secrets)
            implementation(projects.shared.core.testing)
            implementation(libs.ktor.client.mock)
        }
    }
}
