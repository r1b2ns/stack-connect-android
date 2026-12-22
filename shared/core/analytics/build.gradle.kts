plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            implementation(projects.shared.core.model)
            implementation(projects.shared.core.preferences)
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.crashlytics)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
