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

// The Rust core is not published anywhere yet: `just publish-kotlin` in its repository writes this folder.
val coreRepository = file(providers.gradleProperty("stackconnect.coreMaven").getOrElse("../stack-connect-core/build/maven"))
check(coreRepository.resolve("io/github/r1b2ns/stackconnect/stack-core").isDirectory) {
    "The Rust core was not found in $coreRepository. Clone stack-connect-core next to this repository and run " +
        "`just publish-kotlin` there, or point -Pstackconnect.coreMaven at its Maven repository. See README.md."
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        exclusiveContent {
            forRepository { maven(coreRepository) }
            filter { includeGroup("io.github.r1b2ns.stackconnect") }
        }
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

include(":androidApp")
include(":desktopApp")
include(":shared:core:analytics")
include(":shared:core:appstoreui")
include(":shared:core:backup")
include(":shared:core:billing")
include(":shared:core:catalog")
include(":shared:core:common")
include(":shared:core:database")
include(":shared:core:deliveries")
include(":shared:core:designsystem")
include(":shared:core:fakedata")
include(":shared:core:files")
include(":shared:core:flags")
include(":shared:core:model")
include(":shared:core:navigation")
include(":shared:core:network")
include(":shared:core:networkaudit")
include(":shared:core:now")
include(":shared:core:preferences")
include(":shared:core:providers")
include(":shared:core:push")
include(":shared:core:resources")
include(":shared:core:rustcore")
include(":shared:core:secrets")
include(":shared:core:security")
include(":shared:core:sync")
include(":shared:core:testing")
include(":shared:feature:accounts")
include(":shared:feature:appstore")
include(":shared:feature:appstoreteam")
include(":shared:feature:authenticator")
include(":shared:feature:billing")
include(":shared:feature:code")
include(":shared:feature:firebase")
include(":shared:feature:gallery")
include(":shared:feature:googleplay")
include(":shared:feature:now")
include(":shared:feature:onboarding")
include(":shared:feature:projects")
include(":shared:feature:push")
include(":shared:feature:settings")
include(":shared:feature:shell")
