plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    // The pictures and colors of the notifications.
    android { androidResources { enable = true } }
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.analytics)
            api(projects.shared.core.common)
            api(projects.shared.core.database)
            api(projects.shared.core.deliveries)
            api(projects.shared.core.model)
            api(projects.shared.core.navigation)
            api(projects.shared.core.network)
            api(projects.shared.core.preferences)
            api(projects.shared.core.providers)
            api(projects.shared.core.resources)
            api(projects.shared.core.secrets)
            api(projects.shared.core.sync)
            implementation(projects.shared.core.catalog)
            implementation(libs.koin.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.work.runtime)
            implementation(libs.firebase.messaging)
            implementation(libs.koin.android)
            implementation(libs.play.integrity)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.work.testing)
            implementation(libs.robolectric)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.fakedata)
        }
    }
}
