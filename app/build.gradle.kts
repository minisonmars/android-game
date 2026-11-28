plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sparkbots"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sparkbots"
        minSdk = 26
        // Android only allows updates without the confirm screen for apps that target a
        // recent API level, so keep this current
        targetSdk = 35
        // Goes up with every GitHub build so each APK counts as an update
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = System.getenv("APP_VERSION") ?: "0.1.0"
    }

    // A fixed key kept in the repo, so every build is signed the same way. CI then re-signs
    // with the apps' own key (see .github/scripts/sign.sh).
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    lint {
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
