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

rootProject.name = "VijayAiPhone"

include(":app")
include(":core")
include(":domain")
include(":data")
include(":ai")
include(":voice")
include(":phonecontrol")
include(":calls")
include(":messaging")
include(":screenvision")
include(":floatingassistant")
include(":memory")
include(":security")
include(":settings")
include(":creatorassistant")
include(":testing")
