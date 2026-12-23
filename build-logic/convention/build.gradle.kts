plugins {
    `kotlin-dsl`
}

group = "one.zerosixteen.stackconnect.buildlogic"

dependencies {
    implementation(libs.gradlePlugin.android)
    implementation(libs.gradlePlugin.kotlin)
    implementation(libs.gradlePlugin.kotlin.serialization)
    implementation(libs.gradlePlugin.kotlin.compose)
    implementation(libs.gradlePlugin.compose)
    implementation(libs.gradlePlugin.google.services)
    implementation(libs.gradlePlugin.crashlytics)
    implementation(libs.gradlePlugin.roborazzi)
}
