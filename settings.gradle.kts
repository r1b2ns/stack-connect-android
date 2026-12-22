pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "stack-connect-android"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":shared:core:analytics")
include(":shared:core:common")
include(":shared:core:database")
include(":shared:core:flags")
include(":shared:core:model")
include(":shared:core:preferences")
include(":shared:core:resources")
include(":shared:core:secrets")
include(":shared:core:testing")
