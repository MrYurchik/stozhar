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

rootProject.name = "stozhar"

include(":app")

include(":core:model")
include(":core:ui")
include(":core:database")
include(":core:sources")
include(":core:download")
include(":core:device")
include(":core:llm")
include(":core:rag")
include(":core:zim")

include(":feature:map")
include(":feature:library")
include(":feature:guides")
include(":feature:tools")
include(":feature:assistant")
include(":feature:packs")
include(":benchmark-llm")
