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
        versionCode = 3
        versionName = "0.3.0-integration-dev"
    }

    buildFeatures {
        aidl = true
        buildConfig = true
    }

    buildTypes {
        create("integrationLab") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".lab"
            versionNameSuffix = "-lab"
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = false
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
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
}
