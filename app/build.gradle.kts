plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.richard.survival"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.richard.survival"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir("src/main/assets")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/jni/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    lint {
        // SQLiteDatabase is deprecated in favor of androidx wrappers; we deliberately use the
        // framework API here so FTS5 availability stays verifiable per device.
        disable += "Deprecated"
    }
}

dependencies {
    implementation(libs.kotlin.stdlib)

    // JVM target consistency (Java task defaults to 1.8, so Kotlin must match).
    kotlin.compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
    implementation(libs.okhttp)
    implementation("androidx.core:core-ktx:1.12.0")
    // compose-bom 2025.03.00: compatible with compileSdk/targetSdk 34 + AGP 8.13 (verified empirically)
    implementation(platform("androidx.compose:compose-bom:2025.03.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose")

    testImplementation("junit:junit:4.13.2")
}
