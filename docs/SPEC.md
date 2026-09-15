# SPEC — Ev Tile

## Özet

Saatte tek bir tile: üstte sensör değerleri, ortada dokunmatik aksiyon
düğmeleri, altta bir durum satırı. İçeriğin tamamı telefondan
yapılandırılır — hangi entity nerede görünecek, ne yazacak, kaç düğme
olacak. Saate yeniden derleme yüklemeden değiştirilebilmeli.

---

## 1. Yapılandırma modeli

`:shared` içinde, kotlinx.serialization ile. Data Layer üzerinden JSON
olarak taşınır.

```kotlin
@Serializable
data class TileConfig(
    val version: Int = 1,
    val connection: Connection,
    val header: List<HeaderItem> = emptyList(),   // en fazla 2
    val buttons: List<ButtonItem> = emptyList(),  // en fazla 6
    val footer: FooterItem? = null,
    val accentColor: String = "#854F0B",
    val refreshMinutes: Int = 15,
)

@Serializable
data class Connection(
    val internalUrl: String,      // http://192.168.1.10:8123
    val externalUrl: String,      // https://ha.ornek.com
    val token: String,
)

@Serializable
data class HeaderItem(
    val entityId: String,
    val label: String,
    val decimals: Int = 1,
    val showUnit: Boolean = true,
)

@Serializable
data class ButtonItem(
    val entityId: String,
    val label: String,
    val action: ActionType = ActionType.AUTO,
)

@Serializable
data class FooterItem(
    val entityId: String,
    val mode: FooterMode,         // LAST_CHANGED | STATE
    val prefix: String = "",
)

enum class ActionType { AUTO, TOGGLE, TURN_ON, TURN_OFF, PRESS }
enum class FooterMode { LAST_CHANGED, STATE }
```

`ActionType.AUTO` entity'nin domain'inden türetilir:

| Domain | Servis |
|---|---|
| `light`, `switch`, `fan`, `input_boolean`, `cover` | `toggle` |
| `scene`, `script` | `turn_on` |
| `button`, `input_button` | `press` |
| diğer | düğme pasif, sadece durum gösterir |

### 1.1 Token

- `Connection.toString()` ezilir, token'ı maskeler (`token=***`).
  `data class`'ın varsayılan `toString()`'i token'ı düz basar; config
  loglanırsa token loga düşer.
- Dışa aktarılan JSON'da token bulunmaz (§2.4). İçe aktarmada token
  telefonun şifreli deposundan doldurulur.
- Saatte DataStore'a yazılan config'te token boş tutulur; token ayrı
  şifreli depodadır (§3.1).

### 1.2 Şifreli depo

DataStore + Tink AEAD; anahtar seti Android Keystore'da
(`AndroidKeysetManager`). `EncryptedSharedPreferences`
(`androidx.security:security-crypto`) deprecated olduğu için
kullanılmaz. İki tarafta da lazım olduğu için `:shared`'da yaşar.

---

## 2. Telefon uygulaması (`:mobile`)

Üç ekran, Compose.

### 2.1 Bağlantı

- İç adres, dış adres, token alanları.
- **Bağlantıyı test et** düğmesi: `GET /api/config` çağırır, yanıttaki
  `version` alanından HA sürümünü ve ölçülen gecikmeyi gösterir.
  (`GET /api/` sürüm döndürmez, yalnızca `{"message":"API running."}`.)
  401 ise "token geçersiz" denir. İki adresi ayrı ayrı test eder ve
  hangisinin çalıştığını ayrı ayrı bildirir.
- Dış adres `https://` olmak zorunda; form bunu doğrular. İç adres
  `http://` olabilir (§6, cleartext).
- Token alanı maskeli, yapıştırmayı destekler.
- Kaydedince şifreli depoya yazılır (§1.2).

### 2.2 Entity seçici

- `GET /api/states` ile HA'daki tüm entity'ler çekilir.
- Arama kutusu: entity id ve `friendly_name` üzerinde filtreler.
- Domain'e göre gruplu liste (light, switch, sensor, binary_sensor…).
- Her satırda: friendly name, entity id (küçük gri), anlık durum.
- Seçilen entity bir slota atanır. Slot tipine göre filtre uygulanır —
  header slotu sayısal `sensor`'leri öne alır, düğme slotu aksiyon
  alabilen domain'leri.
- Etiket alanı friendly name ile önceden doldurulur, kullanıcı
  kısaltabilir (alanda temizle düğmesi var). Saatte ölçülen sığma
  sınırları uyarı olarak gösterilir: düğme etiketi 10sp ve en fazla iki
  satır, kelime başına 9, toplam 16 karakter; header etiketi tek satır,
  9 karakter. (Önceki "8 karakter" tahmini ölçümle tutmadı.)

### 2.3 Düzen editörü

- Üç bölge üst üste: header / düğmeler / footer.
- Düğmeler ☰ tutamacından sürükle-bırak ile sıralanabilir, uzun basınca
  silme onayı sorulur; dokununca etiket/aksiyon penceresi açılır.
- Header öğesinde ondalık basamak ve birim, footer'da gösterim biçimi
  (son değişim / durum) ve önek düzenlenir.
- Düzen telefonda DataStore'da saklanır (bağlantı hariç); "Saate gönder"
  kayıtlı bağlantıyla birleştirip gönderir.
- Yanında **canlı önizleme**: gerçek tile'ın telefon ekranındaki
  yuvarlak taklidi. Compose ile çizilir, ProtoLayout değil — birebir
  aynı olması gerekmiyor, oranlar ve renkler tutsun yeter.
- Düğme sayısına göre ızgara: 1-3 → tek satır, 4 → 2×2, 5-6 → 2×3.
  6'dan fazlasına izin verme.
- Vurgu rengi için 5-6 hazır seçenek, serbest renk seçici yok.

### 2.4 Gönderme

- **Saate gönder** düğmesi: `TileConfig`'i JSON'a çevirip
  `DataClient.putDataItem` ile `/config` yoluna yazar. DataMap'te iki
  anahtar: `json` ve `sentAt` (epoch ms). İstek `setUrgent()` ile
  gönderilir.
  - `sentAt` zorunlu: Data Layer içeriği değişmeyen item için
    `onDataChanged` tetiklemez; aynı config'i yeniden göndermek aksi
    halde saatte hiçbir şey yapmaz.
- `putDataItem`'in başarılı dönmesi yalnızca telefondaki yerel yazma
  demektir, saatin aldığını göstermez. Onay ayrı kanaldan gelir: saat
  config'i DataStore'a yazdıktan sonra `MessageClient` ile kaynak
  düğüme `/config-ack` mesajı gönderir (yük: alınan `sentAt`). Telefon
  bu mesajı görünce "gönderildi" gösterir.
- `NodeClient.connectedNodes` boşsa Data Layer item'ı kuyrukta tutar;
  kullanıcıya "saat bağlanınca uygulanacak" denir. Düğüm bağlı ama ack
  makul sürede (ör. 10 sn) gelmezse aynı mesaj gösterilir.
- Yapılandırmayı JSON olarak dışa/içe aktarma (paylaş menüsü). Token
  dışa aktarılmaz (§1.1).

---

## 3. Saat uygulaması (`:wear`)

### 3.1 Yapılandırmayı alma

- `WearableListenerService`, `onDataChanged` → `/config` okunur,
  token ayrılıp şifreli depoya (§1.2), token'sız config DataStore'a
  yazılır.
- Ardından `/config-ack` gönderilir (§2.4) ve
  `TileService.getUpdater().requestUpdate()` çağrılır.
- Yapılandırma yoksa tile "Telefondan ayarlayın" yazar.

### 3.2 Durum okuma

Tek istek. Yapılandırmadaki entity listesinden Jinja şablonu üretilir ve
`POST /api/template` ile tek JSON alınır. Sensörler için değer ve
`unit_of_measurement`, footer için `last_changed` da aynı çağrıda gelir.

Önce iç adres denenir (1.2 sn timeout), olmazsa dış adrese düşülür
(6 sn). Başarılı olan adres bir sonraki çağrı için hatırlanır.

Durum önbelleği 60 saniye; bu süre içinde tile açılırsa ağa çıkılmaz.
Önbellek bayatsa tile en fazla 3 sn ağı bekler; yetişmezse son bilinen
değerlerle çizilir. Dokunuş isteğinde hiç ağa çıkılmaz.

Dış adrese düşüldükten 10 dk sonra iç adres yeniden önce denenir; aksi
halde eve dönülünce dış adres kalıcı olurdu.

Template çıktısı: `{"<entity_id>": {"s": durum, "u": birim, "c":
last_changed}}`. Şablona yalnızca `^[a-z0-9_]+\.[a-z0-9_]+$` biçimindeki
id'ler girer.

Önbellek, hatırlanan adres ve optimistik durum (§3.4) bellekte değil
DataStore'da tutulur. `TileService` istekler arasında yaşamaz; bellekte
tutulan her şey bir sonraki istekte kaybolmuş olabilir.

### 3.3 Çizim

- Üst: header item'ları yan yana, değer büyük ve açık renk, altında
  küçük gri etiket.
- Orta: düğme ızgarası. 56dp kare, 14dp köşe, 8dp aralık. Aktifken
  vurgu rengi dolgu, pasifken koyu dolgu + 1dp gri kenarlık.
- Alt: footer satırı, tek satır küçük metin.
- Dış kenarlardan 14dp padding.

Yuvarlak ekranda 56dp'lik 3 sütunlu ızgara (184×120dp) header ve footer
olmadan bile köşelerden taşar. Bu yüzden yerleşim ekran boyutuna göre
hesaplanır (`TileGeometryFitter`):

- Yığın (header / ızgara / footer) dikeyde ortalanır; yuvarlak ekranda
  sığmazsa 20dp'ye kadar aşağı kaydırılır (header geniş, footer dar
  olduğu için header'a dairenin geniş kısmı kalır). Yuvarlak ekranda
  her düğme satırının uç köşesi (14dp yuvarlatma dahil) daire kenarından
  6dp içeride kalmalı; metin satırları bulundukları yükseklikteki kiriş
  genişliğine sığdırılır, taşan metin "…" ile kısalır.
- Header hücresi 68dp'den dar olamaz ("21.5 °C" 18sp kalın yazıda ~64dp).
- Sığmazsa sırasıyla: düğmeler 56dp'den 2dp adımlarla 48dp'ye küçülür →
  footer gizlenir → header gizlenir. Footer header'sız gösterilmez.
  Düğme hiçbir koşulda 48dp'nin altına inmez.
- Dikdörtgen ekranda 14dp kenar boşluğu kullanılır.

Emülatörde görülen sonuç (2 header + footer ile):

| Ekran | 6 düğme | 4 düğme | 3 düğme | düğmesiz |
|---|---|---|---|---|
| 192dp (küçük yuvarlak) | yalnız ızgara (48dp) | yalnız ızgara | tam | header + footer |
| 227dp (büyük yuvarlak, Watch7 44mm'ye yakın) | tam (52dp) | tam (54dp) | tam | header + footer |

### 3.4 Dokunma

`Clickable` + `LoadAction`. Yeni istekte
`requestParams.currentState.lastClickableId` okunur, entity bulunur:

1. Optimistik durum DataStore'a yazılır (entity, beklenen durum, zaman),
   layout bu durumla hemen döndürülür.
2. HA servis çağrısı ve gecikmeli yenileme `TileService` içinde
   yapılmaz: layout döndükten sonra sistem servisi her an
   kapatabilir, başlatılan coroutine'ler de onunla ölür. İkisi tek bir
   `WorkManager` işine verilir (expedited `OneTimeWorkRequest`,
   entity başına unique work; kota dolarsa normal iş olarak çalışır).
3. İş: servis çağrısını yapar → 1.5 sn bekler → durum önbelleğini
   geçersizleştirir → optimistik durumu siler → `requestUpdate()`.
   Servis çağrısı başarısızsa da optimistik durum silinir, böylece tile
   gerçek duruma geri döner.

Sistem `requestUpdate()` çağrılarını seyreltebilir. Bu yüzden optimistik
durum DataStore'da tutulur ve silinene kadar tile her istekte onu
kullanır. İş hiç çalışmazsa optimistik durum 15 sn sonra geçersiz sayılır.

`turn_on` / `press` (sahne, script, buton) düğmeyi iş bitene kadar açık
gösterir; durumu olmayan domain'lerde "basıldı" geri bildirimi budur.

İş 1.5 sn bekledikten sonra değerleri kendisi okuyup önbelleğe yazar;
böylece `requestUpdate()` seyreltilse bile bir sonraki tile isteği ağa
çıkmadan doğru durumu çizer.

---

## 4. Görev sırası

Her adım tek oturumda bitecek büyüklükte.

1. **İskelet** — üç modül, Gradle yapılandırması, ortak applicationId ve
   imza. Boş `TileService` saatte "Ev" adıyla listelensin, boş bir
   telefon ekranı açılsın.
2. **`:shared`** — `TileConfig` modeli, JSON serileştirme, HA istemcisi
   (`GET /api/config`, `GET /api/states`, `POST /api/template`,
   `POST /api/services/...`), iç/dış adres fallback'i, domain→servis
   eşlemesi, Tink'li şifreli depo, token maskeleme. Birim testleriyle.
3. **Telefon: bağlantı ekranı** — form, test düğmesi (`/api/config`),
   şifreli saklama, cleartext için `network_security_config`.
4. **Data Layer köprüsü** — telefondan sabit bir örnek config gönder
   (`sentAt` + `setUrgent()`), saatte DataStore'a düştüğünü logla,
   `/config-ack` ile telefonda onayı göster. Bu adım ayrı tutuldu çünkü
   imza/applicationId sorunları burada patlar.
5. **Saat: statik çizim** — DataStore'daki config'i ProtoLayout ile çiz,
   sahte değerlerle. `@Preview` kur.
6. **Saat: veri + dokunma** — template çağrısı, DataStore'da önbellek ve
   optimistik durum, `WorkManager` ile servis çağrısı ve yenileme,
   cleartext için `network_security_config`.
7. **Telefon: entity seçici** — liste, arama, slot atama.
8. **Telefon: düzen editörü** — sürükle-bırak, canlı önizleme, renk.
9. **Sertleştirme** — hata durumları, erişilebilirlik etiketleri, tile
   önizleme görseli, config dışa/içe aktarma.

---

## 5. Kabul kriterleri

- Telefonda bir entity'yi değiştirip gönderdikten sonra saatteki tile
  yeniden derleme olmadan güncelleniyor.
- Tile açılışı önbellek sıcakken ağ isteği yapmıyor, anında çiziliyor.
- Düğmeye dokunuşta renk 100 ms içinde değişiyor.
- Ev Wi-Fi'ında, saat Wi-Fi'a doğrudan bağlıyken, dokunuştan cihazın
  gerçekten tepki vermesine < 1 sn. Telefon bağlıyken saat trafiği
  genellikle Bluetooth üzerinden telefona yollar; bu durumda süre
  garanti edilmez, ölçülüp not edilir.
- Telefon kapalıyken ve saat kendi Wi-Fi'ındayken tile çalışıyor.
- HA erişilemezken tile çökmüyor, son bilinen değerleri gösteriyor.
- Token hiçbir log satırında görünmüyor.

---

## 6. Bilinen tuzaklar

- Data Layer sessizce başarısız olur. İki modülün applicationId'si ve
  imzası farklıysa hiçbir hata almazsın, veri gitmez. 4. adımı ayrı
  tutmamızın sebebi bu.
- Saat uygulaması standalone kurulabilir; telefon uygulaması onun
  çalışması için ön koşul değil.
- `POST /api/template` uzun şablonlarda yavaşlar; entity sayısını 10
  civarında tut.
- `last_changed` UTC gelir; yerel saate çevirme saatte `ValueFormatter`'da
  yapılır (HA'nın değil saatin saat dilimi geçerli).
- Android 9+ düz HTTP'yi varsayılan olarak engeller. `http://` iç adres
  için iki modülde de `network_security_config` gerekir. İç adres
  kullanıcı girdiği için alan adına göre kısıtlanamaz,
  `base-config cleartextTrafficPermitted="true"` kullanılır. Bu
  eksikse iç adres her seferinde başarısız olur ve istek sessizce dış
  adrese düşer; hata görünmez, sadece yavaşlık.
- `TileService` layout döndükten sonra her an kapatılabilir. Ağ işi
  ve gecikmeli yenileme `WorkManager`'da yapılır (§3.4).
- Data Layer içeriği aynı olan item için `onDataChanged` çağırmaz;
  `sentAt` bunun için var (§2.4).
- `androidx.security:security-crypto` (`EncryptedSharedPreferences`)
  deprecated; şifreli depo Tink ile (§1.2).
- Emülatörde Data Layer için telefon emülatörü ile saat emülatörünün
  eşleştirilmesi gerekir; bu sancılıdır, 4. adımı gerçek cihazlarda yap.
