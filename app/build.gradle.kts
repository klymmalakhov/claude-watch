import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// GitHub Actions takes the key from repository secrets. Without it the debug build uses the usual debug key.
val signingKeyFile: String? = System.getenv("SIGNING_KEY_FILE")?.takeIf { it.isNotEmpty() }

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

    val constantKey = signingKeyFile?.let { path ->
        signingConfigs.create("constant") {
            storeFile = file(path)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "claude-watch"
            keyPassword = storePassword // PKCS12 has one password for the store and the key
        }
    }

    buildTypes {
        debug {
            // Installs next to the release build. Only one of them can hold the call redirection role.
            applicationIdSuffix = ".dev"
            if (constantKey != null) signingConfig = constantKey
        }
        release {
            signingConfig = constantKey
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8 // the same as for Java above
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
