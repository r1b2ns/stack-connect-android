plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.analytics)
            api(projects.shared.core.common)
            api(projects.shared.core.database)
            api(projects.shared.core.flags)
            api(projects.shared.core.model)
            api(projects.shared.core.providers)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.resources)
            implementation(projects.shared.core.secrets)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            api(libs.androidx.work.runtime)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.work.testing)
            implementation(libs.robolectric)
        }
        getByName("desktopTest").dependencies {
            // Its services answer like the real ones: how the app looks in demo mode is tested here too.
            implementation(projects.shared.core.fakedata)
            implementation(libs.turbine)
        }
    }
}
