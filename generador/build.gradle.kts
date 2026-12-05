plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cu.cubmobile.licencias"
    compileSdk = 35
    defaultConfig {
        applicationId = "cu.cubmobile.licencias"
        minSdk = 21
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        getByName("debug") { System.getenv("FIRMA")?.let { storeFile = file(it) } }
    }
    buildTypes {
        release { signingConfig = signingConfigs.getByName("debug") }
    }
    sourceSets.getByName("main").java.srcDir("../shared")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
