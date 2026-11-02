# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# Ev Tile

Ayrıntılı ürün tanımı, veri modeli, ekranlar, görev sırası ve kabul
kriterleri: `docs/SPEC.md`. Bir göreve başlamadan önce ilgili bölümünü
oku; bu dosya o belgeyi tekrarlamaz, yalnızca kısıtları ve büyük resmi
özetler.

## Proje nedir

Home Assistant için özel bir Wear OS tile'ı ve onu yöneten bir telefon
uygulaması. Kullanıcı telefondan HA bağlantısını kurar, entity'leri
seçer, tile'ın düzenini ayarlar; saat bu yapılandırmayı alır ve tek
ekranda hem durum gösterir hem dokunmayla aksiyon tetikler.

Hedef cihazlar: Galaxy S25 Ultra (telefon) + Galaxy Watch 7, Wear OS 6 /
One UI 8 Watch.

## Modüller

```
:shared   Kotlin, Android kütüphanesi. Yapılandırma veri modeli,
          JSON serileştirme, HA REST istemcisi, entity→servis eşlemesi,
          tile çizimi (ProtoLayout) ve detay ekranı çizimi (Wear
          Compose). Her iki tarafın da kullandığı tek gerçek kaynağı
          burasıdır; telefon önizlemesi saatteki çizimin ta kendisidir.

:mobile   Telefon uygulaması. Jetpack Compose. Bağlantı kurulumu,
          entity seçici, düzen editörü. Yapılandırmayı Data Layer ile
          saate gönderir.

:wear     Saat uygulaması. TileService + ProtoLayout ile tile'lar,
          Compose for Wear OS ile kaydırmalı detay ekranı
          (DetailActivity). Yapılandırmayı dinler, ona göre çizer.
```

`:shared` hiçbir zaman `:mobile` veya `:wear`'a bağımlı olmaz. Bir kod
iki tarafta da lazımsa `:shared`'a taşı, kopyalama.

`applicationId` (`dev.yunuskorkmaz.evtile`) ve release imzası modüllerde
değil, kök `build.gradle.kts`'te iki uygulama modülüne birlikte atanır.
Modül `build.gradle.kts`'lerine `applicationId` veya `signingConfig`
ekleme. Release anahtar bilgisi `local.properties`'teki
`release.storeFile/storePassword/keyAlias/keyPassword` anahtarlarından
okunur. Anahtar varsa **debug derlemesi de aynı anahtarla imzalanır**:
aksi halde debug ↔ release geçişinde imza uyuşmazlığı çıkar, uygulamayı
kaldırmak ve HA token'ını yeniden girmek gerekir. Anahtar tanımlı
değilse release, kendi cihazına kurulabilsin diye debug anahtarıyla
imzalanır. Her iki modül de her zaman aynı anahtarı kullanır, yoksa
Data Layer sessizce çalışmaz.

`ha-home-release.jks` ve `local.properties` `.gitignore`'da. **Anahtar
kaybolursa kurulu uygulamanın üstüne yükseltme yapılamaz**; yedeğini
repo dışında sakla.

Release'te R8 ve kaynak küçültme açık (`proguard-rules.pro` serileştirme
modellerini ve WorkManager işçilerini korur). Hata ayıklama yayın
alıcıları yalnızca debug derlemesinde vardır. Sürümler `gradle/libs.versions.toml`'da. AGP 9 Kotlin'i kendisi
uygular; modüllere `kotlin-android` eklenmez.

İki APK'nın eşleştiğini doğrulamak için:

```bash
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging <apk> | grep ^package
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs <apk> | grep SHA-256
```

## Veri akışı

Birden fazla dosyaya yayılan uçtan uca akış:

Düzen v2 (SPEC §7): `AppConfig` → 1-3 `TileConfig` → satırlar
(`TitleRow`, `ValueRow`, `BigValueRow`, `ButtonRow`, `TextRow`). v1 JSON
(header/buttons/footer) `ConfigJson.decode` içinde v2'ye çevrilir. Saatte
her tile ayrı servis (`HomeTileService`, `HomeTile2Service`,
`HomeTile3Service`); değişiklikte `TileUpdates.requestAll`.

1. `:mobile`: bağlantı `ConnectionRepository`'de (token Tink), düzen
   `LayoutRepository`'de (bağlantısız). Editör entity'leri `/api/states`
   ile çeker; önizleme saatle aynı `TileContent` + `TileGeometryFitter` +
   `TileDimens`/`TileTheme`'i (`:shared`) kullanır. "Saate gönder" düzen
   ile bağlantıyı birleştirip `DataClient.putDataItem` ile `/config`'e yazar.
2. `:wear` `WearableListenerService.onDataChanged` → config DataStore'a,
   token şifreli depoya → telefona `MessageClient` ile `/config-ack` →
   `TileService.getUpdater().requestUpdate()`.
3. Tile isteğinde config'teki entity'lerden Jinja şablonu üretilir,
   tek `POST /api/template` ile tüm değerler alınır. Önce iç adres
   (1.2 sn), sonra dış adres (6 sn); başarılı adres hatırlanır. Sonuç
   30 sn önbelleklenir.
4. Dokunuş: `Clickable` + `LoadAction` → yeni istekte
   `currentState.lastClickableId` ile entity bulunur → optimistik durum
   DataStore'a yazılıp layout döner → `WorkManager` işi: servis çağrısı
   → 1.5 sn → önbellek ve optimistik durum silinir → `requestUpdate()`.

Servis seçimi (`ActionType.AUTO`) domain'den türetilir; tablo
`docs/SPEC.md` §1'de, kodu `ServiceMapping`. Yeni domain desteği bu
eşlemeye eklenir, UI'ya değil.

Tile çizimi (`TileLayout.kt`), ölçüler (`TileDimens`), renkler
(`TileTheme`) ve simge kaynakları (`TileResources`) `:shared`'dadır.
Telefon önizlemesi taklit değil: aynı layout `tiles-renderer` ile
çiziliyor (`DeviceTilePreview`), yani telefonda görünen cihazdaki
çizimin kendisi. Editör önizlemesinde satırlar `sel:<satır>` kimlikli
tıklanabilir sarmalayıcıya alınır (`tileLayout(selectableRows = true)`).

Telefonda cihaz/alan bilgisi `DeviceCatalog` (tek template çağrısı),
öneri `DeviceSuggestion` (`:mobile`) ile üretilir.

`:shared` giriş noktaları: `ConfigJson` (config ↔ JSON, token'sız dışa
aktarma), `HaClient` (REST + iç/dış fallback, sonuç `HaResult`),
`AddressPreference` (hatırlanan adres; saatte DataStore'lu uygulaması
verilmeli), `SecretStore` (Tink ile token). `HaClient` yalnızca
`Timeout`/`Unreachable`'da diğer adrese düşer; HTTP hata kodu sunucuya
ulaşıldığı anlamına gelir, fallback yapılmaz.

## Kritik kısıtlar

Bunlar tartışmaya açık değil, atlanırsa proje sessizce bozulur:

- **Her iki modül aynı `applicationId` ve aynı imza anahtarıyla
  derlenmeli.** Wearable Data Layer aksi halde çalışmaz ve hata da
  vermez, sadece veri gitmez. Debug imzası ikisinde de aynı olmalı.
- **Tile'lar ProtoLayout ile çizilir; tile kodunda Compose yok.** Compose
  for Wear OS ayrı bir şeydir ve tile'da işe yaramaz. Saatteki normal
  uygulama ekranları (kaydırmalı detay ekranı) Compose for Wear OS ile
  yazılır; kural yalnızca tile'ları bağlar.
- **`TileService` kısa ömürlüdür.** Kalıcı bağlantı, uzun süren iş,
  bellekte state yok. Her dokunuş tek atımlık bir istektir. Layout
  döndükten sonra yapılacak ağ işi `WorkManager`'a verilir; istekler
  arası durum (önbellek, optimistik durum, hatırlanan adres)
  DataStore'dadır.
- **Tile'da serbest çizim yok.** Sadece `Column`, `Row`, `Box`, `Text`,
  `Image`, `Arc`, `Spacer` ve `protolayout-material` bileşenleri.
- **Dokunma hedefi minimum 48dp.** Yuvarlak ekranda köşeler kırpılır.
- **Optimistik güncelleme zorunlu.** Dokunuşta yerel durum hemen
  çevrilir ve layout hemen döndürülür. Ağ cevabı beklenmez. Bu bir
  optimizasyon değil, ürünün çalışma şartı.

## Teknoloji

- Kotlin, Gradle Kotlin DSL, minimum SDK 30.
- HTTP: OkHttp. JSON: kotlinx.serialization.
- Coroutine ↔ ListenableFuture: `kotlinx-coroutines-guava`.
- Yerel saklama: DataStore. Token: DataStore + Tink AEAD, anahtar
  Android Keystore'da. `EncryptedSharedPreferences` deprecated,
  kullanılmaz.
- Arka plan işi (saat): WorkManager.
- Telefon UI: Compose Material 3.
- Data Layer: `com.google.android.gms:play-services-wearable`.

## Kod tarzı

- Yorum satırlarını Türkçe yaz, kod tanımlayıcılarını İngilizce.
- Her dosya tek bir sorumluluk. `HomeTileService` sadece tile yaşam
  döngüsü; layout `TileLayout.kt`'te, HA çağrıları `:shared`'ta.
- Sihirli sabit yok. Renkler `Theme.kt`, ölçüler `Dimens.kt`.
- Ağ hataları exception fırlatmaz, `Result` veya null döner. Tile asla
  çökmemeli; veri yoksa son bilinen değeri veya `--` gösterir.

## Sırlar

Token repoya girmez. `:mobile` kullanıcıdan alır, şifreli depoya
yazar, Data Layer üzerinden saate gönderir. `Connection.toString()`
token'ı maskeler; dışa aktarılan JSON token içermez. Hiçbir
`Config.kt` içinde gömülü token bulunmayacak. `.gitignore`'a
`local.properties` ve `*.jks` ekli olsun.

## Derleme ve test

```bash
./gradlew :wear:assembleDebug
./gradlew :mobile:assembleDebug
# günlük kullanım için kurulacak sürüm (debuggable değil, hata ayıklama
# yayın alıcıları yok, ART profili uygulanır)
./gradlew :wear:assembleRelease :mobile:assembleRelease
./gradlew test                      # shared + mobile birim testleri
# tek test sınıfı (`test` toplu görevi --tests kabul etmez)
./gradlew :shared:testDebugUnitTest --tests "dev.yunuskorkmaz.evtile.shared.ha.HaClientTest"
# Keystore gerektiren testler (SecretStore) cihazda/emülatörde koşar
ANDROID_SERIAL=emulator-5554 ./gradlew :shared:connectedDebugAndroidTest
./gradlew lint                      # Android lint
./gradlew :wear:assembleBenchmark   # release gibi, debug imzalı; gecikme ölçümü bununla

adb devices                         # saat ve telefon ayrı ayrı
adb -s <telefon> install -r mobile/build/outputs/apk/debug/mobile-debug.apk
adb -s <saat>    install -r wear/build/outputs/apk/debug/wear-debug.apk
```

Telefon eşleşmesi olmayan emülatörde yapılandırmayı doğrudan yazmak için
(yalnızca debug derleme; dosyadaki bağlantı yok sayılır, cihazda kayıtlı
bağlantı korunur):

```bash
adb -s <saat> shell "run-as dev.yunuskorkmaz.evtile sh -c 'cat > files/config.json'" < config.json
adb -s <saat> shell am broadcast \
  -n dev.yunuskorkmaz.evtile/dev.yunuskorkmaz.evtile.wear.debug.DebugConfigReceiver \
  --es file config.json
```

Saat emülatörü (Wear OS 6, küçük yuvarlak) ve tile'ı yükleyip göstermek:

```bash
$ANDROID_HOME/emulator/emulator -avd wear_small_round_api36 &
adb -s emulator-5554 install -r wear/build/outputs/apk/debug/wear-debug.apk
adb -s emulator-5554 shell am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE \
  --es operation add-tile \
  --ecn component dev.yunuskorkmaz.evtile/dev.yunuskorkmaz.evtile.wear.tile.HomeTileService
adb -s emulator-5554 shell am broadcast -a com.google.android.wearable.app.DEBUG_SYSUI \
  --es operation show-tile --ei index 0
```

Data Layer yolları ve anahtarları `:shared`'daki `DataLayerProtocol`'da;
manifestteki `ConfigListenerService` intent-filter yolu da onunla aynı
olmalı. Köprüyü izlemek için:

```bash
adb -s <telefon> logcat -s EvTileSend   # gönderim hatası
adb -s <saat>    logcat -s EvTileConfig # alındı/kaydedildi/onay
```

Emülatörler Data Layer'ı test edemez: `phone_api36` Play Store'suz
imaj, Wear OS uygulaması yok (`API_UNAVAILABLE`). Köprü gerçek
cihazlarda denenir.

İkinci saat emülatörü `wear_large_round_api36` (227dp, Watch7 44mm'ye
yakın). Emülatörde Data Layer olmadığı için düzen denemelerinde örnek
config debug alıcısıyla yazılır (yalnızca debug APK'da; mevcut
bağlantıyı korur):

```bash
# örnek 3 tile
adb -s <saat> shell am broadcast \
  -n dev.yunuskorkmaz.evtile/dev.yunuskorkmaz.evtile.wear.debug.DebugConfigReceiver
# kendi AppConfig JSON'u
adb -s <saat> shell "run-as dev.yunuskorkmaz.evtile sh -c 'cat > files/debug.json'" < config.json
adb -s <saat> shell am broadcast -n ... --es file debug.json
```

Tile ve dokunma zincirini gerçek HA olmadan denemek için host'ta
`POST /api/template` ve `POST /api/services/...`'e yanıt veren sahte bir
sunucu açılır ve debug alıcısına `--es internalUrl http://10.0.2.2:<port>
--es token <sahte-token>` verilir. Gerçek token adb komutuna yazılmaz.
`adb shell` komutlarını heredoc içinden çalıştırırken `</dev/null` ekle;
yoksa adb betiğin geri kalanını stdin'den yutar.

Dokunuş gecikmesini debug derlemeyle ölçme: hata ayıklanabilir derlemede
ART AOT uygulamaz, soğuk istek 3-4 kat yavaş çıkar. `benchmark` derlemesi
`baseline-prof.txt`'yi içerir (profileinstaller).

Saatteki hata durumları: soluk değer (10 dk), "token reddedildi" ekranı
(`TileStateStore.authRejected`, yeni config ya da başarılı okuma temizler),
beklenmeyen hatada mesaj tile'ı. Ayrıntı SPEC §7.6.

Saat log etiketleri: `EvTileRequest` (istek süresi, dokunuş), `EvTileValues`
(template okuma), `EvTileAction` (servis çağrısı ve kullanılan adres).

Sistem art arda gelen `requestUpdate()` çağrılarını seyreltir; config
değiştirip hemen ekran görüntüsü alınırsa eski tile görünebilir.
Aralarda ~20-25 sn bekle.

Tile önizlemeleri `wear/.../tile/TilePreviews.kt`'te (Android Studio'da
görünür; komut satırında çizilmez).

Telefon emülatörü `phone_api36` (genelde `emulator-5556`). Emülatörden
host makineye `10.0.2.2` ile erişilir; bağlantı ekranını gerçek HA
olmadan denemek için host'ta `/api/config`'e yanıt veren bir sunucu
açıp iç adresi `http://10.0.2.2:<port>` girmek yeterli.
Geliştirme sırasında Wear OS emülatörü kullan; emülatör host'un ağını
kullandığı için evdeki HA'ya doğrudan erişir. Gerçek saate sadece
düzen ve dokunma hedefi testleri için yükle.

Layout üzerinde çalışırken `androidx.wear.tiles.tooling.preview` ile
`@Preview` kullan — her değişiklikte cihaza yüklemek iterasyonu
öldürür.

## Yapma

- Telefon uygulamasını saatin çalışması için zorunlu kılma. Telefon
  sadece yapılandırma aracı; yapılandırma bir kez gittikten sonra saat
  kendi başına çalışır.
- Entity id'lerini koda gömme. Hepsi yapılandırmadan gelir.
- Lamba özelinde kod yazma. Aksiyon eşlemesi entity'nin domain'inden
  türetilir, böylece switch/scene/script/cover de bedavaya çalışır.
- `/api/states` ile tüm entity'leri saatte çekme. Saat sadece kendi
  yapılandırmasındaki entity'leri, tek template çağrısıyla okur.

## İş takibi: GitHub Project panosu

Bu reponun işleri tek panoda tutulur: https://github.com/users/yunuskorkmaz/projects/5
Yapılacak işin kaynağı panodur; doküman ve plan dosyalarındaki checkbox'lar değil.
Gereken: `gh` girişi ve `project` yetkisi (`gh auth refresh -s project`).

Sabitler (değişmez):
- Project: `5`, owner `yunuskorkmaz`, project ID `PVT_kwHOAE0cAs4Bp0x8`
- Status alanı `PVTSSF_lAHOAE0cAs4Bp0x8zhoOlh8`: Backlog `56177274`, Planlandı `87026363`,
  Yapılıyor `2c324072`, Review `a80ffcc5`, Bitti `1af6467d`
- Öncelik alanı `PVTSSF_lAHOAE0cAs4Bp0x8zhoOlpE`: Yüksek `39db99ea`, Orta `ad7122a3`, Düşük `131a13ad`

Komutlar:
```sh
# Bu reponun panodaki işleri
gh project item-list 5 --owner yunuskorkmaz --format json -L 500 \
  --jq ".items[] | select(.repository | endswith(\"/$(gh repo view --json name -q .name)\")) | \"\(.status)\t#\(.content.number)\t\(.title)\""

# Durum değiştir (item-add, kart zaten varsa mevcut item ID'sini döndürür)
ITEM=$(gh project item-add 5 --owner yunuskorkmaz --url <issue-url> --format json --jq .id)
gh project item-edit --id "$ITEM" --project-id PVT_kwHOAE0cAs4Bp0x8 \
  --field-id PVTSSF_lAHOAE0cAs4Bp0x8zhoOlh8 --single-select-option-id <durum-id>

# Yeni iş: issue aç, sonra yukarıdaki iki komutla panoya ekleyip durumunu ver
gh issue create -t "<başlık>" -b "<gövde>"
```

Akış:
- **İş verildiğinde:** bu reponun işlerine bak. İş bir issue'ya karşılık geliyorsa onu
  kullan. Karşılığı yoksa ve iş tek adımlık değilse issue aç, panoya ekle.
- **Başlarken:** durum `Yapılıyor`. Branch adında issue numarası olsun (`feat/12-short-name`).
- **Yalnız plan yazıldıysa:** durum `Planlandı`, planın yolunu issue'ya yorum olarak yaz.
- **Önemli adımda ve oturum sonunda:** `gh issue comment <no> -b "..."` ile kısa not:
  ne yapıldı, ne kaldı, engel var mı.
- **PR açınca:** gövdeye `Closes #<no>` yaz, durum `Review`. İş bittiğinde `Bitti`.
- **Fark edilen ama istenmeyen işler:** kendiliğinden yapma ve issue açma;
  kullanıcıya listele, isterse `Backlog` olarak ekle.
