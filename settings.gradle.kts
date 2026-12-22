// «Японский фермер»: open THIS folder in Android Studio.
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
rootProject.name = "YaponskiyFarmer"
include(":app")   // the screens (Android, Jetpack Compose)
include(":core")  // the logic and the pictures, without Android
