pluginManagement {
    repositories {
        // Google's mirror of Maven Central first: Maven Central rate-limits shared CI runners (HTTP 429).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Google's mirror of Maven Central first: Maven Central rate-limits shared CI runners (HTTP 429).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
    }
}

rootProject.name = "popcorntime-android-tv"
include(":app")
