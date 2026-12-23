import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

compose.desktop {
    application {
        mainClass = "one.zerosixteen.stackconnect.desktop.MainKt"
    }
}

dependencies {
    implementation(projects.shared.core.analytics)
    implementation(projects.shared.core.backup)
    implementation(projects.shared.core.billing)
    implementation(projects.shared.core.common)
    implementation(projects.shared.core.database)
    implementation(projects.shared.core.deliveries)
    implementation(projects.shared.core.flags)
    implementation(projects.shared.core.preferences)
    implementation(projects.shared.core.providers)
    implementation(projects.shared.core.push)
    implementation(projects.shared.core.resources)
    implementation(projects.shared.core.rustcore)
    implementation(projects.shared.core.secrets)
    implementation(projects.shared.core.sync)
    implementation(projects.shared.feature.accounts)
    implementation(projects.shared.feature.appstore)
    implementation(projects.shared.feature.appstoreteam)
    implementation(projects.shared.feature.authenticator)
    implementation(projects.shared.feature.billing)
    implementation(projects.shared.feature.code)
    implementation(projects.shared.feature.firebase)
    implementation(projects.shared.feature.googleplay)
    implementation(projects.shared.feature.now)
    implementation(projects.shared.feature.onboarding)
    implementation(projects.shared.feature.projects)
    implementation(projects.shared.feature.push)
    implementation(projects.shared.feature.settings)
    implementation(projects.shared.feature.shell)
    implementation(compose.desktop.currentOs)
    implementation(libs.koin.core)
    implementation(libs.kotlinx.coroutines.swing)
    testImplementation(projects.shared.core.navigation)
    testImplementation(kotlin("test"))
}
