import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

// Opt-in donation ads. Off by default, and "off" means the ads SDK is not a
// dependency and its source is not compiled — not merely that a flag is false.
// See docs/ADS_SETUP.md.
val adsEnabled = localProperties.getProperty("ADS_ENABLED", "false").toBoolean()

android {
    namespace = "com.astroweather"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.astroweather"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"

        buildConfigField(
            "String",
            "METEOBLUE_API_KEY",
            "\"${localProperties.getProperty("METEOBLUE_API_KEY", "")}\""
        )
        buildConfigField(
            "String",
            "STORMGLASS_API_KEY",
            "\"${localProperties.getProperty("STORMGLASS_API_KEY", "")}\""
        )
        buildConfigField(
            "String",
            "DEEPSEEK_API_KEY",
            "\"${localProperties.getProperty("DEEPSEEK_API_KEY", "")}\""
        )

        // Optional, opt-in donation ads. Off unless local.properties turns it on
        // and an ads provider is installed; see docs/ADS_SETUP.md. With it off the
        // app ships with no ads SDK and the support section never appears.
        buildConfigField(
            "boolean",
            "ADS_ENABLED",
            localProperties.getProperty("ADS_ENABLED", "false")
        )
        buildConfigField(
            "String",
            "ADMOB_REWARDED_UNIT_ID",
            "\"${localProperties.getProperty("ADMOB_REWARDED_UNIT_ID", "")}\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            if (adsEnabled) {
                java.srcDir("src/ads/java")
            }
        }
    }
}

dependencies {
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    // Compose
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")

    // ViewModel + Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Retrofit + OkHttp
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Moshi
    implementation("com.squareup.moshi:moshi:1.15.1")
    implementation("com.squareup.moshi:moshi-kotlin:1.15.1")

    // Location
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Astronomy calculations (on-device ephemeris)
    implementation("com.github.cosinekitty:astronomy:v2.1.19")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // DataStore for recents
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Glance (home screen widget)
    implementation("androidx.glance:glance-appwidget:1.0.0")
    implementation("androidx.glance:glance-material3:1.0.0")

    // Google Fonts for Compose
    implementation("androidx.compose.ui:ui-text-google-fonts")

    // Google Mobile Ads and the certified consent flow, added only when the
    // build opts in. Nothing else in the project references either.
    if (adsEnabled) {
        implementation("com.google.android.gms:play-services-ads:23.6.0")
        implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
