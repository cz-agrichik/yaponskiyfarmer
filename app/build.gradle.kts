plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "angr.yaponskiyfarmer"
    compileSdk = 36

    defaultConfig {
        applicationId = "angr.yaponskiyfarmer"   // can't be changed once the app is in a store
        minSdk = 26          // Android 8.0
        targetSdk = 36
        versionCode = 25         // each upload to Google Play — one more (docs/RELEASE.md)
        versionName = "0.13.0"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}
