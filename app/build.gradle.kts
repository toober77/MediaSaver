plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.github.toober77.appupdater.android-app")
}
// flavor（github／play）、release 簽章、releaseGithub／releasePlay、play manifest 權限檢查都由 AppUpdater build-logic 外掛提供。
// 簽章：由 shell 匯出 MEDIASAVER_STORE_FILE／MEDIASAVER_STORE_PASSWORD／MEDIASAVER_KEY_ALIAS／MEDIASAVER_KEY_PASSWORD（不寫進 repo）。
appUpdaterApp {
    signingEnvPrefix.set("MEDIASAVER")
}
android {
    namespace = "com.github.toober77.mediasaver"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "com.github.toober77.mediasaver"
        minSdk = 28
        targetSdk = 36
        versionCode = 20
        versionName = "2.2.1"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.testLogging { events("passed", "failed", "skipped"); showStandardStreams = true } }
    }
}
dependencies {
    implementation("androidx.core:core:1.15.0")
    // 影片連續精準裁切（v1.10.0）
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    // 共用更新 lib AppUpdater：github 版查 GitHub Releases 下載 APK；play 版用 Play In-App Updates（不含 APK 下載）
    "githubImplementation"(project(":updater-github"))
    "playImplementation"(project(":updater-play"))
}
