plugins {
    id("com.android.application")
}

android {
    namespace = "com.typewriter.keyboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.typewriter.keyboard"
        minSdk = 24
        targetSdk = 35
        versionCode = 6
        versionName = "1.5.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
