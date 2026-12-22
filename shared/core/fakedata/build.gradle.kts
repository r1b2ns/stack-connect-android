plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.database)
            api(projects.shared.core.model)
            api(projects.shared.core.secrets)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
