plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.model)
            api(projects.shared.core.resources)
            // Its records are part of the interfaces: Remote Config, analytics reports, webhooks.
            api(projects.shared.core.rustcore)
            implementation(projects.shared.core.analytics)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.flags)
            api(projects.shared.core.network)
            api(projects.shared.core.networkaudit)
            api(projects.shared.core.preferences)
            api(projects.shared.core.secrets)
            implementation(libs.koin.core)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
