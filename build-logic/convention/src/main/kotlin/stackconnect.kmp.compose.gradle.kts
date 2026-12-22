// A shared module with composables or Compose resources.
plugins {
    id("stackconnect.kmp.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.library("compose-runtime"))
            implementation(libs.library("compose-foundation"))
            implementation(libs.library("compose-ui"))
        }
    }
}
