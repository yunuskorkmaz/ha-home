import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // AGP 9 Kotlin'i kendisi uygular; bu satır yalnızca KGP sürümünü sabitler.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Wearable Data Layer telefon ve saat uygulamasını applicationId + imza
// üzerinden eşleştirir; ikisi farklıysa hata vermeden veri gitmez.
// Bu yüzden ikisi de modüllerde değil, burada tek yerden atanır.
val sharedApplicationId = "dev.yunuskorkmaz.evtile"

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> {
            defaultConfig.applicationId = sharedApplicationId

            // Debug: iki modül de varsayılan ~/.android/debug.keystore ile imzalanır.
            // Release: anahtar bilgisi local.properties'ten okunur, repoya girmez.
            val releaseStoreFile = localProperties.getProperty("release.storeFile")
            buildTypes.getByName("release").signingConfig = if (releaseStoreFile != null) {
                signingConfigs.create("release") {
                    storeFile = rootProject.file(releaseStoreFile)
                    storePassword = localProperties.getProperty("release.storePassword")
                    keyAlias = localProperties.getProperty("release.keyAlias")
                    keyPassword = localProperties.getProperty("release.keyPassword")
                }
            } else {
                // Release anahtarı tanımlı değilse kendi cihazına kurulabilsin diye
                // debug anahtarıyla imzalanır. İkisi de aynı anahtarı kullandığı
                // için Data Layer çalışmaya devam eder; bu APK mağazaya yüklenmez.
                signingConfigs.getByName("debug")
            }
        }
    }
}
