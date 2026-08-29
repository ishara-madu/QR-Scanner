plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

import java.util.Properties
import java.io.FileInputStream

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}
val admobAppId = localProperties.getProperty("admob.app.id") ?: "ca-app-pub-3940256099942544~3347511713"
val adBannerUnitId = localProperties.getProperty("ad.banner.unit.id") ?: "ca-app-pub-3940256099942544/9214589225"
val adInterstitialUnitId = localProperties.getProperty("ad.interstitial.unit.id") ?: "ca-app-pub-3940256099942544/1033173712"
val adRewardedUnitId = localProperties.getProperty("ad.rewarded.unit.id") ?: "ca-app-pub-3940256099942544/5224354917"
val adAppOpenUnitId = localProperties.getProperty("ad.appopen.unit.id") ?: "ca-app-pub-3940256099942544/9257395921"


android {
    namespace = "com.pixeleye.qrscanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pixeleye.qrscanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.3"

        resourceConfigurations.add("en")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        manifestPlaceholders["admobAppId"] = admobAppId
        buildConfigField("String", "AD_BANNER_UNIT_ID", "\"$adBannerUnitId\"")
        buildConfigField("String", "AD_INTERSTITIAL_UNIT_ID", "\"$adInterstitialUnitId\"")
        buildConfigField("String", "AD_REWARDED_UNIT_ID", "\"$adRewardedUnitId\"")
        buildConfigField("String", "AD_APP_OPEN_UNIT_ID", "\"$adAppOpenUnitId\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    // Jetpack Compose BOM - 2025 stable version
    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    
    // AndroidX Core
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    
    // CameraX
    implementation("androidx.camera:camera-core:1.4.0")
    implementation("androidx.camera:camera-camera2:1.4.0")
    implementation("androidx.camera:camera-lifecycle:1.4.0")
    implementation("androidx.camera:camera-view:1.4.0")
    
    // ML Kit Barcode Scanning (Thin version using Google Play Services)
    implementation("com.google.android.gms:play-services-mlkit-barcode-scanning:18.3.1")
    
    // Google Mobile Ads
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    
    // Accompanist for permissions
    implementation("com.google.accompanist:accompanist-permissions:0.36.0")
    
    // Guava (required for ListenableFuture in CameraX)
    implementation("com.google.guava:guava:33.3.1-android")

    // Room components
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // ZXing for QR Generation
    implementation("com.google.zxing:core:3.5.3")

    // Google Play In-App Updates
    implementation("com.google.android.play:app-update-ktx:2.1.0")

    // Debug
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
