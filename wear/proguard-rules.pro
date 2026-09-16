# Data Layer ve HA istemcisinin kullandığı model sınıfları kotlinx.serialization
# ile üretilen serializer'lar üzerinden çalışır. Kütüphane kendi R8 kurallarını
# getiriyor; aşağıdakiler bu projeye özel güvenlik ağı.
-keep class dev.yunuskorkmaz.evtile.shared.config.** { *; }
-keepclassmembers class dev.yunuskorkmaz.evtile.** {
    *** Companion;
}
-keepclasseswithmembers class dev.yunuskorkmaz.evtile.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp'nin isteğe bağlı platform sınıfları.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# WorkManager işçileri isimle örneklenir.
-keep class dev.yunuskorkmaz.evtile.wear.action.** { *; }
