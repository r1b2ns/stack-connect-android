plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(projects.shared.core.resources)
            implementation(projects.shared.core.model)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.rustcore)
            implementation(projects.shared.core.secrets)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
