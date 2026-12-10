import java.util.Properties

plugins {
    id("com.android.application")
}

/** Release key from an untracked signing.properties or the environment, never the repo. */
val signingProps = Properties().apply {
    val file = rootProject.file("signing.properties")
    if (file.exists()) file.reader().use { load(it) }
}

fun signingValue(key: String, env: String): String? =
    signingProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "dev.herbert.quicktools"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "dev.herbert.quicktools"
        minSdk = 30
        targetSdk = 37
        versionCode = 7
        versionName = "1.3.0"
    }

    signingConfigs {
        create("release") {
            val store = signingValue("storeFile", "QUICKTOOLS_KEYSTORE")
            if (store != null) {
                storeFile = rootProject.file(store)
                storePassword = signingValue("storePassword", "QUICKTOOLS_STOREPASS")
                keyAlias = signingValue("keyAlias", "QUICKTOOLS_KEYALIAS")
                keyPassword = signingValue("keyPassword", "QUICKTOOLS_KEYPASS")
            }
        }
    }

    buildTypes {
        release {
            // No release key configured: fall back to the debug key so a local
            // `assembleRelease` still produces an installable APK.
            signingConfig = signingConfigs.getByName("release")
                .takeIf { it.storeFile != null } ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
}
