pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        mavenCentral()
    }
}

rootProject.name = "LuxFileManager"

include(":app")
include(":core")
include(":domain")
include(":data")
include(":feature:home")
include(":feature:browse")
include(":feature:categories")
include(":feature:recents")
include(":feature:player")
include(":feature:pdfviewer")
include(":feature:archive")
include(":feature:settings")
include(":feature:tools")
