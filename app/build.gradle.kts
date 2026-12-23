import java.security.MessageDigest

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
        // the test phone can ask him things without speaking; a release can't be asked this way
        buildConfigField("boolean", "TRY", "${System.getenv("NAAL_TEST_PHONE") == "true"}")
        resourceConfigurations += listOf("en", "ta")
        // phones are arm64; the test phone on GitHub is x86_64 and only gets its part in test builds
        ndk { abiFilters += if (System.getenv("NAAL_TEST_PHONE") == "true") listOf("arm64-v8a", "x86_64") else listOf("arm64-v8a") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // smaller to download, and unpacked when it is installed
    packaging { jniLibs.useLegacyPackaging = true }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

// The Tamil listening model is kept in pieces, because GitHub takes no file over 100 MB. See app/model/README.md.
abstract class JoinModel : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val pieces: ConfigurableFileCollection
    @get:OutputDirectory abstract val out: DirectoryProperty

    @TaskAction fun join() {
        val file = out.get().file("tamil/tamil.onnx").asFile
        file.parentFile.mkdirs()
        val sum = MessageDigest.getInstance("SHA-256")
        file.outputStream().use { o -> pieces.files.sortedBy { it.name }.forEach { p -> val b = p.readBytes(); sum.update(b); o.write(b) } }
        val found = sum.digest().joinToString("") { "%02x".format(it) }
        check(found == "e50759af4ef7ccec24bf484aad0305c38c8834efd3903ee4dbb44762c17d3cef") { "The Tamil model is damaged: $found" }
    }
}
val joinModel = tasks.register<JoinModel>("joinModel") { pieces.from(fileTree("model") { include("tamil.onnx.*") }) }
androidComponents { onVariants { v -> v.sources.assets?.addGeneratedSourceDirectory(joinModel, JoinModel::out) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // 1.24.1 on purpose: some later versions send usage data to Microsoft
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.24.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("org.json:json:20240303")
}
