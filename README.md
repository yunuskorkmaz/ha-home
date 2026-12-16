# Ev Tile

Home Assistant için Wear OS tile'ı ve onu yöneten telefon uygulaması. Telefonda HA bağlantısı kurulur, entity'ler seçilir ve tile düzeni ayarlanır; saat yapılandırmayı alır, durumu gösterir ve dokunmayla aksiyon tetikler.

Hedef cihazlar: Galaxy S25 Ultra ve Galaxy Watch 7 (Wear OS 6). Minimum SDK 30.

## Modüller

| Modül | İçerik |
|---|---|
| `shared/` | Yapılandırma modeli, HA REST istemcisi, tile ve detay ekranı çizimi |
| `mobile/` | Telefon uygulaması (bağlantı, entity seçici, düzen editörü) |
| `wear/` | Saat uygulaması (TileService, detay ekranı) |

Ürün tanımı: [docs/SPEC.md](docs/SPEC.md).

## Kurulum

Android SDK gerekir.

```sh
./gradlew :mobile:installDebug   # telefona
./gradlew :wear:installDebug     # saate
```

Cihaz birden fazlaysa `ANDROID_SERIAL` ile seçin. Kendi imza anahtarınızı `local.properties` içinde `release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword` ile verin; iki uygulama aynı anahtarla imzalanmalıdır.

Uygulamada iç adres (`http://<ha-ip>:8123`), dış adres ve HA uzun ömürlü erişim token'ı girilir.

## Ekran görüntüsü

<!-- docs/screenshot.png ya da GIF ekleyin: ![Ekran görüntüsü](docs/screenshot.png) -->
_Eklenecek._

## Teknolojiler

Kotlin, Jetpack Compose, Compose for Wear OS, ProtoLayout Tiles, Wear Data Layer, kotlinx.serialization.

## Lisans

Bu repoda lisans dosyası yok.
