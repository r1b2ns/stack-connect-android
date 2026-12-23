plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.billing)
            api(projects.shared.core.common)
            api(projects.shared.core.database)
            api(projects.shared.core.model)
            api(projects.shared.core.network)
            api(projects.shared.core.providers)
            api(projects.shared.core.push)
            api(projects.shared.core.secrets)
            implementation(projects.shared.core.catalog)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
