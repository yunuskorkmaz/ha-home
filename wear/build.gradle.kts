plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.yunuskorkmaz.evtile.wear"
    compileSdk = 37

    defaultConfig {
        // applicationId kök build.gradle.kts'te atanır.
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }

        // Ölçüm için: release gibi (debuggable değil, profil derlemesi uygulanır) ama
        // debug anahtarıyla imzalı; release anahtarı gerektirmeden cihaza kurulur.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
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
    implementation(project(":shared"))
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.wear.tiles)
    // Detay ekranı Compose for Wear OS; tile'lar yine ProtoLayout ile çizilir.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    // src/main/baseline-prof.txt'yi ilk çalıştırmada ART profiline yazar (Play dışı kurulumda da).
    implementation(libs.androidx.profileinstaller)
    implementation(libs.wear.tiles.tooling.preview)
    implementation(libs.wear.tooling.preview)
    debugImplementation(libs.wear.tiles.tooling)

    testImplementation(libs.junit)
}
