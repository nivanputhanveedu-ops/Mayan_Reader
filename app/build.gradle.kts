plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mayankode.mayanreader"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mayankode.mayanreader.installfix"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.1-installfix"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
}
