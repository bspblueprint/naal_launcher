plugins { id("com.android.application") }
android {
    namespace = "s"
    compileSdk = 35
    defaultConfig { applicationId = "com.bspblueprint.samples"; minSdk = 26; targetSdk = 30 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
