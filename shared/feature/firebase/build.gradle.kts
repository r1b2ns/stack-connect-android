plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Copying, sharing and the base of a ViewModel.
            implementation(projects.shared.core.appstoreui)
            implementation(projects.shared.core.catalog)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.flags)
            // The dashboard leaves its numbers there for the Now tab and the widgets.
            implementation(projects.shared.core.now)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.secrets)
            implementation(projects.shared.core.sync)
        }
        getByName("desktopTest").dependencies {
            // The screens are tested on the services of the demo, which keep the rules of the real ones.
            implementation(projects.shared.core.fakedata)
        }
    }
}
