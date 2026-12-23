plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Copying, sharing and the base of a ViewModel.
            implementation(projects.shared.core.appstoreui)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.files)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.push)
            implementation(projects.shared.core.sync)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.work.runtime)
            implementation(libs.koin.android)
        }
        getByName("desktopTest").dependencies {
            // The screens are tested on the services of the demo, which keep the rules of the real ones.
            implementation(projects.shared.core.fakedata)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.secrets)
        }
    }
}
