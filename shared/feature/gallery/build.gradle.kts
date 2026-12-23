plugins {
    id("stackconnect.kmp.feature")
    id("io.github.takahirom.roborazzi")
}

kotlin {
    sourceSets {
        getByName("androidHostTest").dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.compose.ui.test)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
        }
    }
}
