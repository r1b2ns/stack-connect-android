plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.appstoreui)
            implementation(projects.shared.core.catalog)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.files)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.network)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.secrets)
            implementation(projects.shared.core.security)
            implementation(projects.shared.core.sync)
            implementation(libs.coil.compose)
        }
        getByName("desktopTest").dependencies {
            // The screens are tested on the services of the demo, which keep the rules of the real ones.
            implementation(projects.shared.core.fakedata)
        }
    }
}
