plugins {
    id("com.android.application")
}

android {
    namespace = "dev.klym.watchprobe"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.klym.watchprobe"
        minSdk = 29 // the call redirection role appeared in Android 10
        targetSdk = 34
        versionCode = 3
        versionName = "0.1.2"
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
