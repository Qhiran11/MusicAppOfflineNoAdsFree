// ============================================================================
// QPulse Music — Android Application Module Build Script
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropsFile = rootProject.file("../signing/keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

val authorName = keystoreProps.getProperty("authorName", "Muhammad Qhiran (Qhiran11)")
val authorEmail = keystoreProps.getProperty("authorEmail", "muhammadqhiran@gmail.com")
val expectedSha256 = keystoreProps.getProperty(
    "expectedSha256",
    "F3:25:78:68:67:88:B1:9D:43:A3:54:A0:AE:3A:7A:FE:03:1C:C7:C8:3A:70:B5:A2:AE:43:0F:27:01:77:8A:CD"
)

android {
    namespace = "com.qhiran.qpulse"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.qhiran.qpulse"
        minSdk = 26
        targetSdk = 35
        versionCode = 10000
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        buildConfigField("String", "AUTHOR_SIGNATURE", "\"$authorName\"")
        buildConfigField("String", "AUTHOR_EMAIL", "\"$authorEmail\"")
        buildConfigField("String", "EXPECTED_SIGNING_SHA256", "\"$expectedSha256\"")
        buildConfigField("String", "SIGNING_OWNER_DN", "\"CN=Muhammad Qhiran, OU=Qhiran11 Engineering, O=QPulse Music, L=Indonesia, ST=Indonesia, C=ID\"")
        buildConfigField("String", "RUST_CORE_LIB", "\"qpulse_core\"")
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                val storeRelPath = keystoreProps.getProperty("storeFile", "../../signing/qpulse-release.jks")
                storeFile = file(storeRelPath)
                storePassword = keystoreProps.getProperty("storePassword", "")
                keyAlias = keystoreProps.getProperty("keyAlias", "qpulse-qhiran11")
                keyPassword = keystoreProps.getProperty("keyPassword", "")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    implementation(libs.androidx.palette.ktx)
    implementation(libs.coil.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
