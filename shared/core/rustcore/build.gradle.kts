plugins {
    id("stackconnect.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.common)
            api(libs.stack.core)
            implementation(projects.shared.core.secrets)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
