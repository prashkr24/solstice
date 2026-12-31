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
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "solstice"

include(":app")

include(":core:model")
include(":core:designsystem")
include(":core:datastore")
include(":core:database")
include(":core:network")
include(":core:data")
include(":core:player")

include(":feature:auth")
include(":feature:home")
include(":feature:library")
include(":feature:details")
include(":feature:player")
include(":feature:livetv")
include(":feature:search")
include(":feature:discover")
include(":feature:settings")
