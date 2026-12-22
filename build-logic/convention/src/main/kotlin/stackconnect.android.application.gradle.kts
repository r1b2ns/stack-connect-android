import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    compileSdk {
        version = release(libs.int("android-compileSdk")) {
            minorApiLevel = libs.int("android-compileSdkMinor")
        }
    }
    buildToolsVersion = libs.version("android-buildTools")
    defaultConfig {
        minSdk = libs.int("android-minSdk")
        targetSdk = libs.int("android-targetSdk")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Robolectric starts the real Application of the manifest.
    testOptions { unitTests { isIncludeAndroidResources = true } }
    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
        // A new release somewhere must not break a build that did not change.
        informational += listOf("OldTargetApi", "GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}
