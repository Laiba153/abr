/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * Settings Gradle file - Configures project structure and repositories
 */

pluginManagement {
    repositories {
        google()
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

rootProject.name = "QoELivePlayer"
include(":app")
