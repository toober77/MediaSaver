pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "MediaSaver"
include(":app")
// 共用更新 lib（git submodule AppUpdater，固定在 tag v1.0.2）；不 include sample
include(":updater-core", ":updater-github", ":updater-play")
project(":updater-core").projectDir = file("AppUpdater/updater-core")
project(":updater-github").projectDir = file("AppUpdater/updater-github")
project(":updater-play").projectDir = file("AppUpdater/updater-play")
