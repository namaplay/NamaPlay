import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * App version.
 *
 * The version can be injected from CI (GitHub Actions) so the installed APK
 * always reports the same version as the release tag used for the build:
 *
 *   ./gradlew assembleRelease -PappVersionName=v2.3.0
 *
 * When no property is provided (local builds) the fallback below is used:
 * versionName 1.0.5, which derives versionCode 40005 below
 * (30000 offset + 10005).
 */
val fallbackVersionName = "1.0.5"

val resolvedVersionName: String = (project.findProperty("appVersionName") as String?)
    ?.trim()
    ?.removePrefix("v")
    ?.removePrefix("V")
    ?.takeIf { it.isNotBlank() }
    ?: fallbackVersionName

/**
 * Derive a monotonically increasing versionCode from the version name
 * (e.g. 2.3.1 -> 20301). Can also be overridden with -PappVersionCode=123
 * (the release workflow computes the same value and passes it explicitly).
 *
 * Public-release renumbering: Jason's local builds reached 2.85.0
 * (versionCode 28500), but the first public GitHub release restarts
 * numbering at v1.0.0. A plain semver-derived code for 1.0.0 (10000)
 * would be LOWER than the installed 28500, so Android would refuse it
 * as a downgrade. The public 1.x line therefore carries a +30000
 * offset: code = 30000 + (major * 10000 + minor * 100 + patch), i.e.
 * 1.0.0 -> 40000, 1.0.1 -> 40001, 1.2.3 -> 40203 — monotonic across
 * the whole 1.x line and always above 28500, so public releases
 * install in place over local 2.85.0. The offset applies ONLY when
 * major == 1; every other major keeps the plain derivation. The
 * local default is now 1.0.4, so a plain local build derives
 * 30000 + 10005 = 40005. Before
 * any future public 2.x line this scheme must be extended first —
 * plain 2.x codes would fall below the offset 1.x codes.
 * The release workflow writes the computed code into the release
 * body as a "Version code: N" line, which the in-app update check
 * parses to compare codes instead of version names (AppUpdate.kt).
 */
val resolvedVersionCode: Int = (project.findProperty("appVersionCode") as String?)
    ?.trim()
    ?.toIntOrNull()
    ?: run {
        val parts = resolvedVersionName
            .split(".", "-")
            .mapNotNull { it.filter { c -> c.isDigit() }.toIntOrNull() }
        val major = parts.getOrNull(0) ?: 1
        val minor = parts.getOrNull(1) ?: 0
        val patch = parts.getOrNull(2) ?: 0
        val semverCode = (major * 10000) + (minor * 100) + patch
        if (major == 1) 30000 + semverCode else semverCode
    }

android {
    namespace = "com.namaplay.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.namaplay.app"
        // Supported: Android 6.0 (API 23) and higher (round 127).
        minSdk = 23
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        // Add memory management options
        multiDexEnabled = true
    }
    
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildFeatures {
        compose = true
        buildConfig = true // Add this line to enable BuildConfig generation
    }

    signingConfigs {
        create("release") {
            val keystorePropertiesFile = rootProject.file("key.properties")
            val keystoreProperties = Properties()
            if (keystorePropertiesFile.exists()) {
                keystoreProperties.load(FileInputStream(keystorePropertiesFile))
            }
            
            keyAlias = keystoreProperties.getProperty("keyAlias") ?: ""
            keyPassword = keystoreProperties.getProperty("keyPassword") ?: ""
            storeFile = file(keystoreProperties.getProperty("storeFile") ?: "keystore.jks")
            storePassword = keystoreProperties.getProperty("storePassword") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Move keystoreProperties declaration to correct scope
            val keystorePropertiesFile = rootProject.file("key.properties")
            val keystoreProperties = Properties()
            if (keystorePropertiesFile.exists()) {
                keystoreProperties.load(FileInputStream(keystorePropertiesFile))
            }
            val storeFilePath = keystoreProperties.getProperty("storeFile") ?: "keystore/debug.keystore"
            signingConfig = if (file(storeFilePath).exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        
        debug {
            isDebuggable = true
        }
    }
    
    // Name the single release APK "app-universal-release.apk" so the
    // existing CI release workflow keeps working with one APK output
    applicationVariants.all {
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            if (buildType.name == "release") {
                output.outputFileName = "app-universal-release.apk"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    
    kotlinOptions {
        jvmTarget = "11"
    }
    
    // Add compatibility configurations for older Android versions
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    
    // Add support for different screen sizes including TV
    sourceSets {
        getByName("main") {
            res {
                srcDirs("src/main/res", "src/main/res/values-television")
            }
        }
    }
    
    // Lint configuration to handle missing default resource issue
    lint {
        // Use baseline to ignore existing lint errors
        baseline = file("lint-baseline.xml")
        // Round 112: lint is a release gate. The baseline covers
        // pre-existing findings; any NEW lint error fails the
        // build (and the release workflow runs lintRelease
        // explicitly before assembling).
        abortOnError = true
        checkReleaseBuilds = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.material.icons.core)
    implementation(libs.androidx.material.icons.extended)
    // Round 43 (E): Haze — real backdrop blur for the floating bottom nav
    // pill in glass styles (see ui/theme/HazeGlass.kt). 1.1.1 pinned in
    // libs.versions.toml: Haze >= 1.2.0 needs Kotlin 2.1 metadata.
    implementation(libs.haze.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg) // Round 22 (G): SVG Live TV logos
    
    // ExoPlayer for video playback
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    
    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")
    
    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    
    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // App lock: device biometric / device-credential prompt (BiometricPrompt).
    // 1.2.0-alpha05 is the newest release; the stable 1.1.0 has no
    // PromptInfo.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL),
    // which the lock needs, so the alpha is required. It also pulls in
    // androidx.fragment, which is what makes FragmentActivity (the
    // BiometricPrompt host) available to MainActivity/VideoPlayerActivity.
    implementation("androidx.biometric:biometric:1.2.0-alpha05")

    // App lock: ProcessLifecycleOwner for app foreground/background detection.
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    
    // TV support is Compose-only; the deprecated leanback /
    // leanback-preference libraries were unused and removed
    // (round 112). The android.software.leanback uses-feature
    // in the manifest is what marks the app TV-capable.

    // Round 48 (item 5): WorkManager periodic check for new episodes of
    // followed series (device-only local notifications, no push service).
    implementation(libs.androidx.work.runtime.ktx)
    
    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.14.1")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
