plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.yunuskorkmaz.evtile.shared"
    compileSdk = 37

    defaultConfig {
        minSdk = 30
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
    api(libs.okhttp)
    // Tile çizimi :shared'da: saat ProtoLayout ile çiziyor, telefon aynı layout'u önizlemede gösteriyor.
    api(libs.wear.protolayout)
    api(libs.wear.protolayout.material3)
    // Detay ekranı Compose for Wear OS ile çizilir; saat ve telefon önizlemesi aynı kodu kullanır.
    api(platform(libs.compose.bom))
    api(libs.wear.compose.foundation)
    api(libs.wear.compose.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.tink.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
