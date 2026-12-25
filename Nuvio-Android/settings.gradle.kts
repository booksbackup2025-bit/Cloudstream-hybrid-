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
        maven("https://jitpack.io")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "Nuvio-Android"

include(
    ":app",
    ":core:model",
    ":core:common",
    ":data:network",
    ":data:local",
    ":catalog:stremio",
    ":identity",
    ":cloudstream:runtime",
    ":resolver",
    ":streams",
    ":player",
    ":diagnostics",
    ":backup",
)
