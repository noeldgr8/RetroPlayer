pluginManagement {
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

rootProject.name = "RetroPlayer"

include(":app")
include(":core:theme")
include(":core:media")
include(":feature:player")
include(":core:settings")
include(":widget")
include(":feature:share")
include(":feature:crate")
include(":core:history")
include(":core:audioviz")
