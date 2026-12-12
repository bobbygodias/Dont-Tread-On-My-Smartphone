plugins {
    id("com.android.application")
}

android {
    namespace = "org.donttreadonmysmartphone.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.donttreadonmysmartphone.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "0.3.5-integration-dev"
    }

    buildFeatures {
        aidl = true
        buildConfig = true
    }

    buildTypes {
        create("integrationLab") {
            initWith(getByName("debug"))
            isDebuggable = false
            applicationIdSuffix = ".lab"
            versionNameSuffix = "-lab"
            matchingFallbacks += listOf("debug")
        }
        // One-time physical diagnostic channel: separate installation, no phone permission.
        create("fieldTest") {
            initWith(getByName("integrationLab"))
            applicationIdSuffix = ".fieldtestmeasure"
            versionNameSuffix = "-fieldtest"
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = false
            isDebuggable = false
        }
        // Stable preview channel: distinct from the ephemeral debug-signed .lab.
        // Unsigned by Gradle; only the owner's persistent signing key may sign it.
        create("publicLab") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            matchingFallbacks += listOf("release", "debug")
            signingConfig = null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":modules:sos"))
    implementation(project(":modules:soberania"))
    implementation(project(":modules:localadb"))
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("org.bouncycastle:bcprov-jdk15to18:1.81")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    testImplementation("junit:junit:4.13.2")
}
