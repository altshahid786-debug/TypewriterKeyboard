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
        versionCode = 14
        versionName = "2.2.4"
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
