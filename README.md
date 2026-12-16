# Ev Tile

Home Assistant için Wear OS tile'ı ve onu yöneten telefon uygulaması.

## Özellikler

- Saatte en fazla 3 tile; başlık, değer, büyük değer, düğme ve metin satırları
- Dokunarak aksiyon tetikleme ve kaydırmalı detay ekranı
- Telefonda entity seçimi, cihazdan ekleme, hazır şablonlar, saatteki çizimle aynı önizleme
- Düzeni JSON olarak dışa ve içe aktarma (token dosyaya girmez)

## Teknolojiler

Kotlin, Jetpack Compose, Compose for Wear OS, ProtoLayout Tiles, Wear Data Layer, kotlinx.serialization.

## Kurulum ve çalıştırma

Android SDK gerekir. Minimum SDK 30; hedef cihazlar Galaxy S25 Ultra ve Galaxy Watch 7.

```sh
./gradlew :mobile:installDebug   # telefon
./gradlew :wear:installDebug     # saat
```

Birden fazla cihaz varsa `ANDROID_SERIAL` ile seçin. Kendi imza anahtarınızı `local.properties` içinde `release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword` ile verin; iki uygulama aynı anahtarla imzalanmalıdır.

Uygulamada iç adres (`http://<ha-ip>:8123`), dış adres ve HA uzun ömürlü erişim token'ı girilir. Modüller: `shared/`, `mobile/`, `wear/`. Ürün tanımı: [docs/SPEC.md](docs/SPEC.md).

## Test

```sh
./gradlew test
```

## Ekran görüntüsü

<!-- ![Ekran görüntüsü](docs/screenshot.png) -->
_Eklenecek._

## Durum ve lisans

Kişisel kullanım. Lisans dosyası yok.
