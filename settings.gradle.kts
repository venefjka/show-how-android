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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ShowHow"
include(":app")
include(":core:designsystem")
include(":core:model")
include(":core:data")
include(":core:render")
include(":feature:library")
include(":feature:onboarding")
include(":feature:step")
include(":feature:photoeditor")
include(":feature:constructor")
include(":feature:reader")
include(":feature:pdf")
include(":feature:settings")
include(":feature:capture")
