plugins {
    id("stackconnect.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.deliveries)
            api(projects.shared.core.designsystem)
            api(projects.shared.core.model)
            api(projects.shared.core.providers)
            api(projects.shared.core.resources)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
