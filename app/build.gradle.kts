plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tailgunner450.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tailgunner450.app"
        minSdk = 34
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            // Shizuku loads PrivilegedService by class name and that class uses hidden APIs.
            // Keep it unshrunk for personal sideloaded builds; proguard-rules.pro is prepared for
            // future store/release builds (see docs/PLAY_STORE.md).
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }

    androidResources {
        // Keep the bundled theme films uncompressed so MediaPlayer / MediaExtractor can stream
        // them from res/raw via a file descriptor without copying 48 MB into app storage.
        noCompress += "mp4"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric needs Android resources/manifest for the off-device theme render harness.
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        // Tried and reverted: the newest AndroidX releases (core-ktx 1.20, activity-compose 1.13,
        // lifecycle 2.11, Compose BOM 2026.12) refuse to build below AGP 9.1.0 and compileSdk 37.
        // This app stays on the tested AGP 8.11.1 / compileSdk 36 toolchain, so the "newer version
        // available" notice is expected until that deliberate toolchain upgrade is done.
        disable += "GradleDependency"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    // Shizuku gives us a shell-privileged helper for the trusted virtual display and Maps hand-off.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation("junit:junit:4.13.2")

    // Off-device rendering harness (JVM, no phone): Robolectric native graphics paints the real
    // DashRenderer and Compose theme cards into build/theme-sheet/ PNGs. Test-only.
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // On-device contract for the MediaCodec theme-film decoder (runs without a motorcycle).
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
