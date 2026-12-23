plugins {
    id("stackconnect.kmp.compose")
}

kotlin {
    android {
        // Compose resources travel as Android assets.
        androidResources { enable = true }
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.analytics)
            api(projects.shared.core.model)
            api(projects.shared.core.resources)
            api(libs.compose.material3)
            api(libs.compose.adaptive)
            api(libs.compose.adaptive.layout)
            api(libs.compose.adaptive.navigation)
            api(libs.compose.ui.tooling.preview)
            implementation(libs.navigationevent.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.material.color.utilities)
            implementation(libs.coil.compose)
            implementation(libs.markdown)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
        }
        getByName("desktopTest").dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.compose.ui.test.junit4)
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "one.zerosixteen.stackconnect.core.designsystem.resources"
    generateResClass = always
}
