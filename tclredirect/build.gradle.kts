plugins {
    id("com.android.application")
}

val yamahaTvName = providers.gradleProperty("go3YamahaTvName").orElse("").get()

android {
    namespace = "ee.local.go3tvplus.tclredirect"
    compileSdk = 37
    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "ee.local.go3tvplus.tclredirect"
        minSdk = 28
        targetSdk = 35
        versionCode = 5
        versionName = "1.3.0"
        val escapedTvName = yamahaTvName.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "YAMAHA_TV_NAME", "\"$escapedTvName\"")
        manifestPlaceholders["yamahaCleartext"] = yamahaTvName.isNotBlank()
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.tananaev:adblib:1.3")
}
