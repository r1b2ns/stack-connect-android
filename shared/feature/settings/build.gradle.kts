plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.backup)
            implementation(projects.shared.core.files)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.networkaudit)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.secrets)
            implementation(projects.shared.core.security)
            implementation(projects.shared.core.sync)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.fakedata)
            implementation(projects.shared.core.providers)
        }
    }
}
