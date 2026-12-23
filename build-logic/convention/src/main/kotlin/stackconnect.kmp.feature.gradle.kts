// A feature: screens, ViewModels and their repositories. Features never depend on each other.
plugins {
    id("stackconnect.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:core:analytics"))
            implementation(project(":shared:core:common"))
            implementation(project(":shared:core:designsystem"))
            implementation(project(":shared:core:model"))
            implementation(project(":shared:core:navigation"))
            implementation(project(":shared:core:resources"))
            implementation(libs.library("koin-compose-viewmodel"))
            implementation(libs.library("lifecycle-runtime-compose"))
            implementation(libs.library("lifecycle-viewmodel-compose"))
            implementation(libs.library("navigation-compose"))
        }
        commonTest.dependencies {
            implementation(project(":shared:core:testing"))
            implementation(libs.library("turbine"))
        }
        // `libs` is not there for a source set that is created by name.
        val composeUiTest = libs.library("compose-ui-test")
        val desktop = compose.desktop.currentOs
        getByName("desktopTest").dependencies {
            implementation(desktop)
            implementation(composeUiTest)
        }
    }
}
