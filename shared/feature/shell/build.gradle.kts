plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.security)
            implementation(projects.shared.core.sync)
            implementation(libs.compose.material3.navigationSuite)
            // Coil finds it on its own: icons and avatars come over the network.
            implementation(libs.coil.network.ktor3)
            implementation(libs.ktor.client.okhttp)
        }
    }
}
