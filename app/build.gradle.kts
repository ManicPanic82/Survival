import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

android {
    namespace = "com.richard.survival"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.richard.survival"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    sourceSets {
        getByName("main") {
            assets.srcDir("src/main/assets")
        }
    }

    androidResources {
        // corpus.db is length-checked, GGUF models are read by llama.cpp, MBTiles is
        // opened through AssetFileDescriptor: all three must stay uncompressed.
        noCompress += listOf("db", "gguf", "mbtiles")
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // android.util.Log calls in plain JVM tests become no-ops.
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

kapt {
    correctErrorTypes = true
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.compose.bom))
    androidTestImplementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    implementation(libs.maplibre.android)

    testImplementation(libs.junit)
    testImplementation(kotlin("test"))
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation("androidx.test:core:1.5.0")
    androidTestImplementation(libs.compose.ui.test.junit4)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}

// ---------------------------------------------------------------------------
// Fast arm64 native variant (dotprod).
//
// The baseline build above stays generic. A second, self-contained (static
// llama.cpp) library is compiled with dotprod kernels and packaged next to it;
// NativeLib picks it at runtime only when /proc/cpuinfo advertises ASIMD dot
// product support, so older CPUs keep using the baseline library.
// ---------------------------------------------------------------------------
val dotprodAbi = "arm64-v8a"
val injectedAbi = providers.gradleProperty("android.injected.build.abi").orNull
val buildDotprod = injectedAbi == null ||
    injectedAbi.split(",").map { it.trim() }.contains(dotprodAbi)
val dotprodJniDir = layout.buildDirectory.dir("generated/dotprodJniLibs")

val buildDotprodNative = tasks.register("buildDotprodNative") {
    onlyIf { buildDotprod }
    inputs.file("src/main/jni/survival_native.cpp")
    inputs.dir("src/main/jni/dotprod")
    outputs.dir(dotprodJniDir)
    doLast {
        val sdk = android.sdkDirectory
        val ndk = android.ndkDirectory
        val cmake = File(sdk, "cmake/3.22.1/bin/cmake.exe")
        val ninja = File(sdk, "cmake/3.22.1/bin/ninja.exe")
        val buildDir = layout.buildDirectory.dir("dotprod-native/$dotprodAbi").get().asFile
        val outDir = dotprodJniDir.get().dir(dotprodAbi).asFile
        outDir.mkdirs()
        providers.exec {
            workingDir = projectDir
            commandLine(
                cmake.absolutePath, "-S", "src/main/jni/dotprod", "-B", buildDir.absolutePath,
                "-G", "Ninja",
                "-DCMAKE_MAKE_PROGRAM=${ninja.absolutePath}",
                "-DCMAKE_TOOLCHAIN_FILE=${File(ndk, "build/cmake/android.toolchain.cmake").absolutePath}",
                "-DANDROID_ABI=$dotprodAbi",
                "-DANDROID_PLATFORM=android-29",
                "-DCMAKE_BUILD_TYPE=Release",
                "-DLLAMA_DIR=${rootProject.projectDir.resolve("llama.cpp").absolutePath}",
            )
        }.result.get()
        providers.exec {
            workingDir = projectDir
            commandLine(
                cmake.absolutePath, "--build", buildDir.absolutePath, "--target", "survival_native_dp",
            )
        }.result.get()
        copy {
            from(buildDir.resolve("libsurvival_native_dp.so"))
            into(outDir)
        }
    }
}

android.sourceSets.getByName("main").jniLibs.srcDir(dotprodJniDir)
tasks.matching { it.name == "mergeDebugJniLibFolders" || it.name == "mergeReleaseJniLibFolders" }
    .configureEach { dependsOn(buildDotprodNative) }
