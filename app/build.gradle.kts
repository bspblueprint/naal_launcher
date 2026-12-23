plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
// The permanent key: the workflow puts the file's path and its password here for main builds. Without them the build is signed with a throwaway key.
val keyFile: String? = System.getenv("NAAL_KEYSTORE")?.takeIf { it.isNotEmpty() }

android {
    namespace = "com.bspblueprint.naal"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bspblueprint.naal"
        minSdk = 26
        targetSdk = 35
        versionCode = build
        versionName = "1.0.$build"
        buildConfigField("String", "REPO", "\"${System.getenv("GITHUB_REPOSITORY") ?: "bspblueprint/naal_launcher"}\"")
        resourceConfigurations += listOf("en", "ta")
    }

    signingConfigs {
        if (keyFile != null) create("fixed") {
            storeFile = file(keyFile)
            storeType = "PKCS12"
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "naal"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (keyFile != null) "fixed" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources { noCompress += listOf("webp", "pak") }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
