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
            api(libs.compose.resources)
        }
        // Reading a resource outside a screen asks Skia for the system's theme.
        getByName("desktopTest").dependencies {
            implementation(compose.desktop.currentOs)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "one.zerosixteen.stackconnect.core.resources"
    generateResClass = always
}
