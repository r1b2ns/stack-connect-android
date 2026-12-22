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
    implementation(projects.shared.core.common)
    implementation(projects.shared.core.database)
    implementation(projects.shared.core.resources)
    implementation(projects.shared.core.rustcore)
    implementation(projects.shared.core.secrets)
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.koin.core)
    implementation(libs.kotlinx.coroutines.swing)
}
