plugins {
    id("stackconnect.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.billing)
            implementation(projects.shared.core.files)
            implementation(projects.shared.core.flags)
            implementation(projects.shared.core.preferences)
            implementation(projects.shared.core.push)
            implementation(projects.shared.core.sync)
        }
        getByName("desktopTest").dependencies {
            implementation(projects.shared.core.fakedata)
        }
    }
}
