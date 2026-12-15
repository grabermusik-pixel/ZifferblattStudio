plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Watch Face Push gibt es erst ab Wear OS 6 (API 36).
android {
    namespace = "de.grabermusik.zifferblatt"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.grabermusik.zifferblatt"
        minSdk = 36
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
    }

    signingConfigs {
        // Fester Schlüssel im Repository, damit sich jede neue Version über die alte installieren lässt.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        // Ausgeliefert wird die optimierte Variante: deutlich flüssiger und kleiner als der Debug-Build.
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.wear.compose:compose-material3:1.6.1")
    implementation("androidx.wear.compose:compose-foundation:1.6.1")
    implementation("androidx.wear.compose:compose-navigation:1.6.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Zifferblatt auf der Uhr installieren
    implementation("androidx.wear.watchfacepush:watchfacepush:1.0.0")
    // Paket prüfen (liefert das Token für die Installation)
    implementation("com.google.android.wearable.watchface.validator:validator-push-android:1.0.0-alpha09") {
        exclude(group = "com.google.guava", module = "listenablefuture")
    }
    // Paket signieren
    implementation("com.android.tools.build:apksig:9.2.1")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.84")
}
