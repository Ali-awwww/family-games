plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.aistudio.familygames"
    // compileSdk 36: the highest platform published in the public Android SDK
    // repository as of 2026-12-04. Google's Compose November '26 post says
    // "compileSdk 37.1", but no platforms;android-37 package exists in
    // repository2-1.xml (max is android-36) and AGP accepts only integer
    // SDK levels, so 37/37.1 is not buildable today. See BUILD-1.0.0.md.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.familygames"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Signing is provided ONLY by the publish flow via environment variables.
    // No keystore is committed or invented by the builder (SPEC §8.2).
    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("STORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
                keyPassword = System.getenv("KEY_PASSWORD")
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
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    // No native code in this app, so the 16 KB page-size requirement
    // (API 35+) is a non-issue: nothing to align. Recorded in BUILD-1.0.0.md.
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Core pin (fix round 4, see BUILD-1.0.0-COMPOSEFIX.md §5): the 1.19.0
    // pull is removed by the BOM downgrade (composeBom 2026.11.01 ->
    // 2026.06.01 in gradle/libs.versions.toml) — foundation-android 1.13.0
    // required androidx.core:core 1.19.0, and core 1.19.0's own
    // dependencyConstraint then upgraded core-ktx 1.17.0 -> 1.19.0.
    // These constraints record the intended versions and align any LOWER
    // transitive requirement up to 1.17.0 (minCompileSdk 36, verified live).
    // They do NOT cap a higher requirement: if a future dependency ever
    // requires core/core-ktx > 1.17.0 again, resolution will still pick the
    // higher version and checkDebugAarMetadata will fail again.
    constraints {
        implementation("androidx.core:core-ktx:1.17.0")
        implementation("androidx.core:core:1.17.0")
    }

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
}
