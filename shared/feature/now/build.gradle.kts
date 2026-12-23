import java.time.Duration

plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.appstoreui)
            implementation(projects.shared.core.catalog)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.deliveries)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.now)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.providers)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.sync)
        }
        getByName("desktopTest").dependencies {
            // The screens are tested on the services of the demo, which keep the rules of the real ones.
            implementation(projects.shared.core.fakedata)
            implementation(projects.shared.core.secrets)
        }
    }
}

// A screen that never gets idle would hold the build for ever.
tasks.withType<Test>().configureEach { timeout = Duration.ofMinutes(5) }
