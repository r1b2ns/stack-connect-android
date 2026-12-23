plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.deliveries)
            api(projects.shared.core.model)
            api(projects.shared.core.sync)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.fakedata)
            implementation(projects.shared.core.secrets)
        }
    }
}
