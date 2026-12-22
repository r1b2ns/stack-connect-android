plugins {
    id("stackconnect.kmp.library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.model)
            implementation(projects.shared.core.common)
            api(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
        }
        // The bundled SQLite library only loads on the desktop JVM and on devices, not in Android host tests.
        getByName("desktopTest").dependencies {
            implementation(libs.turbine)
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

// Exported schemas are the base of migrations and their tests: commit them.
room3 {
    schemaDirectory("$projectDir/schemas")
}
