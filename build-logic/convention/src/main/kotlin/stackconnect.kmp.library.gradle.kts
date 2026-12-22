import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Every shared module: Android + desktop JVM, serialization, tests on both.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        namespace = moduleNamespace
        compileSdk {
            version = release(libs.int("android-compileSdk")) {
                minorApiLevel = libs.int("android-compileSdkMinor")
            }
        }
        minSdk = libs.int("android-minSdk")
        buildToolsVersion = libs.version("android-buildTools")
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
        withHostTest { isIncludeAndroidResources = true }
    }
    jvm("desktop") {
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        allWarningsAsErrors = true
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.library("kotlinx-coroutines-test"))
        }
    }
}
