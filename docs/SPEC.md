# SPEC — Ev Tile

## Özet

> **Düzen v2 (§7) §1'deki header/düğmeler/footer modelinin, §2.2-2.3'teki
> editörün ve §3.3'teki çizimin yerini alır.** Bu bölümler v1'in kaydı
> olarak duruyor; çelişki varsa §7 geçerli.

Saatte tile(lar): sensör değerleri, dokunmatik aksiyon düğmeleri ve durum
satırları. İçeriğin tamamı telefondan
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
- Yanında **canlı önizleme** (v2'de değişti, §7.9): ProtoLayout layout'u
  telefonda `tiles-renderer` ile çizilir; cihazdaki çizimin kendisidir.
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

Durum önbelleği 30 saniye; bu süre içinde tile açılırsa ağa çıkılmaz.
İstisna: `onTileEnterEvent` önbelleği geçersiz kılar, yani tile göz önüne
her gelişinde süreye bakılmadan okunur — bakarken görülen değer güncel
olmalıdır. Önbellek bayatsa tile en fazla 3 sn ağı bekler; yetişmezse son
bilinen değerlerle çizilir. Dokunuş isteğinde hiç ağa çıkılmaz.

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
- Entity HA tarafından (başka bir uygulama, fiziksel anahtar, otomasyon)
  değiştirildikten sonra tile'a bakılınca güncel durum görünüyor:
  `onTileEnterEvent` önbelleği geçersiz kılıp yenileme ister, değerler
  yeniden okunur. Tazelik aralığı (`refreshMinutes`) tek başına yeterli
  değildir; o yalnızca tile'a bakılmadığı zamanki üst sınırdır.
- On/off entity'lerinde düğme `toggle` gönderir (`ActionType.AUTO`), asla
  `turn_on`/`turn_off` değil: saatteki değer eskimiş olabilir, gerçek
  durumu HA bilir. Kullanıcı editörde açıkça "Aç"/"Kapat" seçerse mutlak
  komut gider, bu bilinçli bir tercihtir.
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

---

## 7. Düzen v2: satır tabanlı, çoklu tile

v1'in sabit kalıbı (2 header + 6 düğme + footer) yetmedi: bir cihazın
sıcaklık ve nemini tek etiketle göstermek ya da iki odanın iklimini
aynı anda vermek mümkün değildi. v2'de tile istenen sırada satırlardan
oluşur ve 3 tile'a kadar çıkılır.

### 7.1 Model

```kotlin
@Serializable
data class AppConfig(
    val version: Int = 2,
    val connection: Connection,
    val tiles: List<TileConfig>,          // 1-3; sıra = saatteki "Ev", "Ev 2", "Ev 3"
    val refreshMinutes: Int = 15,
)

@Serializable
data class TileConfig(
    val rows: List<TileRow> = emptyList(),
    val accentColor: String = "#854F0B",
)

@Serializable
sealed interface TileRow

@Serializable @SerialName("values")
data class ValueRow(
    val label: String = "",               // boşsa değerler ortalanır
    val values: List<ValueItem>,          // 1-3
) : TileRow

@Serializable
data class ValueItem(
    val entityId: String,
    val decimals: Int = 1,
    val unit: UnitStyle = UnitStyle.SHORT,
)

enum class UnitStyle { FULL, SHORT, NONE }   // "25.4 °C" / "25.4°" / "25.4"

@Serializable @SerialName("buttons")
data class ButtonRow(val buttons: List<ButtonItem>) : TileRow   // 1-3

@Serializable @SerialName("big_value")
data class BigValueRow(val label: String = "", val value: ValueItem) : TileRow

@Serializable @SerialName("title")
data class TitleRow(val text: String = "") : TileRow

@Serializable @SerialName("text")
data class TextRow(
    val entityId: String,
    val mode: FooterMode = FooterMode.LAST_CHANGED,
    val prefix: String = "",
) : TileRow
```

- JSON'da satır tipi `"type"` alanıyla ayırt edilir.
- `entityId` boş olabilir: şablondan gelen, henüz doldurulmamış yer.
  Saat boş öğeleri atlar, tamamen boş satırı çizmez.
- Kısa birim: `°C`/`°F` → `°`, `%` boşluksuz yapışır, diğer birimler
  boşluklu kalır.
- v1 config (header/buttons/footer) okunurken v2'ye çevrilir: her
  header öğesi kendi etiketiyle bir değer satırı, düğmeler 3'erli düğme
  satırları (4 düğme → 2+2), footer bir metin satırı olur. Saatteki ve
  telefondaki kayıtlı v1 veri kaybolmaz.

### 7.2 Saatte çizim

- Satırlar üstten alta çizilir, yığın dikeyde ortalanır; yuvarlak ekrana
  sığdırma §3.3'teki kurallarla (düğme 56→48dp, 20dp'ye kadar aşağı
  kaydırma) genelleştirilir.
- Değer satırı tek satır: solda küçük gri etiket, yanında kalın değerler.
  Değerler önceliklidir: etiket, değerlerin tahmini genişliğinden kalan
  alana sığdırılır ("…"), yer kalmazsa çizilmez.
- Büyük değer: 28sp değer, altında etiket. Başlık: 15sp kalın metin.
- Hâlâ sığmayan satırlar alttan başlayarak gizlenir; telefon önizlemesi
  aynı hesabı kullandığı için editör bunu "saate sığmıyor" diye gösterir.
- Her tile ayrı bir `TileService` (`Ev`, `Ev 2`, `Ev 3`); tanımlanmamış
  tile "Telefondan ayarlayın" gösterir. Değer önbelleği ve optimistik
  durum tile'lar arasında paylaşılır (aynı entity iki tile'da olabilir).
- Tıklama kimliği satır ve düğme sırasını taşır: `row:<satır>:<düğme>`.

### 7.3 Telefonda editör

- Üstte tile sekmeleri (Ev / Ev 2 / Ev 3, ekle-sil).
- Büyük önizleme; önizlemedeki satıra dokunulunca o satır seçilir ve
  altta ayar paneli açılır: öğe ekle/çıkar, entity değiştir, etiket,
  ondalık, birim biçimi, aksiyon, yukarı/aşağı taşı, satırı sil.
- "Satır ekle": başlık / değerler / büyük değer / düğmeler / metin.
- Önizlemenin altında satır çipleri; saate sığmayan satırlar ⚠ ile
  işaretlenir ve panelde uyarı çıkar. Metni kesilebilecek satır için de
  uyarı gösterilir.
- Entity seçilince: değer için "%" ve tam sayılarda ondalık 0 önerilir;
  düğme etiketi entity adından, sığmazsa sondan kelime düşülerek önerilir.
- **Hazır şablonlar**: yeni tile ya da mevcut tile'ı değiştirmek için;
  şablon boş entity yerleri olan satırlar üretir, kullanıcı doldurur.
  Liste §7.5'te.
- **Cihaza göre ekleme** ("Satır ekle" → "Cihazdan ekle…"): entity yerine
  HA cihazı seçilir, alttaki sayfada değer ve düğme olarak eklenecek
  entity'ler işaretlenir (her biri en fazla 3), onayda satırlar tile'ın
  sonuna eklenir.
  - Cihaz ve alan bilgisi REST'te olmadığı için telefonda tek
    `POST /api/template` ile alınır (`DeviceCatalog.TEMPLATE`:
    `device_id()`, `device_attr()`, `area_name()`, `device_class`).
    Gerçek HA'da doğrulandı.
  - Ön seçim: sıcaklık, nem, CO₂, güç sensörleri; ışık/fan/perde ya da adı
    cihazla aynı olan ana entity. Aç/kapa cihazında ayar değerleri
    (`number`, sinyal gücü) ön seçili gelmez.
  - Satır etiketi alan adı, yoksa cihaz adı (9 karakteri aşarsa ilk
    kelime). Entity adlarından cihaz adı öneki atılır ("… Nem" → "Nem").
  - Adı adres olan cihazlar ("0x14c1…") entity adlarının ortak başıyla
    gösterilir. Gösterilebilir değeri ya da aksiyonu olmayan cihazlar
    listelenmez. Sıralama alan, sonra ad (Türkçe alfabe).

### 7.4 Görev sırası (v2)

9. adımdan önce yapılır:

- **v2-1 `:shared`**: model, JSON ayırıcı, v1→v2 çeviri, kısa birim,
  satır içeriği (`TileContent` v2), genelleştirilmiş yerleşim hesabı.
  Birim testleriyle.
- **v2-2 `:wear`**: satır çizimi, 3 `TileService`, tıklama kimliği,
  debug alıcısı. Emülatörde sahte sunucuyla doğrulama.
- **v2-3 `:mobile` editör**: tile sekmeleri, önizlemeden seçim, satır
  paneli, satır ekleme, şablonlar, birim biçimi.
- **v2-4 Cihaza göre ekleme**: cihaz/alan template sorgusu ve öneri. (Tamam)
- **v2-5 Gerçek cihaz testi**, sonra 9. adım. (Tamam: Watch7 + gerçek HA'da
  değer okuma ve dokunma doğrulandı; dokunuş isteği 73-210 ms.)

### 7.6 Sertleştirme (9. adım)

- Saat: değerler 10 dk'dan eskiyse (HA'ya ulaşılamıyor) soluk çizilir;
  son bilinen değer kalır.
- Saat: HA 401 dönerse tile "Token reddedildi…" gösterir; bayat her
  istekte ve 5 dk'da bir yeniden dener, başarılı okuma ya da telefondan
  gelen yeni config durumu temizler.
- Saat: tile isteğinde beklenmeyen hata tile'ı çökertmez; mesaj gösterir,
  1 dk sonra yeniden istenir.
- Erişilebilirlik: aç/kapa düğmeleri "anahtar, açık/kapalı", sahne/buton
  "düğme" rolüyle; değer satırları "Salon: 25.4°, 36%" olarak okunur.
  Telefon önizlemesindeki satırlar "Satır N: …" ve seçili durumuyla.
- Tile listesi önizlemeleri: örnek düzenlerin (İklim, Işıklar, Dışarısı)
  emülatör görüntüleri, `drawable-nodpi` ve `drawable-round-nodpi`.
- Telefon: ⋮ menüsünden düzeni JSON olarak paylaşma ve dosyadan içe
  aktarma (onaylı; bağlantı/token dosyaya girmez, dosyadaki bağlantı
  yok sayılır).
- Sonraya: ilk dokunuş gecikmesi için baseline profile (macrobenchmark
  modülü ve cihazda profil üretimi gerektirir).

### 7.5 Hazır şablonlar

Google'ın tile düzen rehberi (düğme ağırlıklı / 3 sütuna kadar bilgi /
tek metrik), HA dashboard'larındaki oda kartı kalıbı ("Salon 25° | 36%")
ve HA resmi Wear OS tile'larının sınırları incelenerek seçildi. Hepsi
226dp saate tüm satırlarıyla sığar (birim testi var).

| Şablon | Satırlar |
|---|---|
| Oda özeti | Başlık + Değerler(2) + Düğmeler(3) + Metin |
| Evin iklimi | Değerler(2) × 3 (Salon/Yatak/Mutfak) |
| İklim ve düğmeler | Değerler(2) × 2 + Düğmeler(3) + Metin |
| Işıklar ve sahneler | Başlık + Düğmeler(3) × 2 |
| Dışarısı | Başlık + Büyük değer + Değerler(2) + Metin(durum) |
| Güvenlik | Metin("Kapı ") + Metin("Alarm ", durum) + Düğmeler(2) |
| Perde / garaj | Başlık + Metin(durum) + Düğmeler(3) |
| Tek sensör | Büyük değer + Metin |
| Boş | — |

Sonraya bırakılanlar (araştırmada öne çıktı, ek iş gerektiriyor):
- İlerleme halkası (Arc) ile tek metrik (enerji hedefi, pil).
- Kenar düğmesi (`primaryLayout` `bottomSlot`, ör. "Hepsini kapat").
- Değer yanında simge (resource gerekir).
- Termostat +/- (sayısal servis çağrısı: `climate.set_temperature`).
- Sayaç başlığı ("3 ışık açık"; template ifadesi).

Yapılmayacaklar: geçmiş grafiği ve kaydırıcı (serbest çizim yok),
satır başına 4+ öğe (48dp dokunma hedefiyle sığmaz), kaydırılabilir
liste (tile'da kaydırma yok).

### 7.7 Görünüm, yazı boyutu, baseline profile

- **Yazı boyutu** (`TileConfig.textSize`): Çok küçük 0.8, Küçük 0.9,
  Normal 1.0, Büyük 1.15. Yazılar ve yazıya bağlı satır yükseklikleri
  ölçeklenir (`TileMetrics`); yerleşim hesabı aynı ölçekle çalıştığı için
  küçük yazıda ekrana daha çok satır sığar. Düğme boyutu (48-56dp dokunma
  hedefi), köşe ve boşluklar ölçeklenmez.
- **Düğme simgeleri** (`ButtonItem.icon`): AUTO domain'den (ışık, priz,
  fan, perde, kilit, sahne, script, buton, medya), NONE simgesiz (etiket
  iki satır), ya da elle seçim. Simge varsa etiket tek satır. Vektörler
  `:shared` kaynaklarında; saat ProtoLayout resource, telefon önizlemesi
  aynı çizimleri kullanır.
- **Görünüm**: değer satırları yuvarlatılmış kart (#1B1C1F) içinde,
  düğmeler kenarlıksız (pasif #2A2B2F, aksiyon almayan #1B1C1F), ikincil
  metin #9AA0A6.
- **Baseline profile**: `wear/src/main/baseline-prof.txt` (uygulama kodu ve
  kotlinx.serialization için elle kurallar) + `profileinstaller`. Ölçüm
  için `benchmark` derleme tipi (release gibi, debug imzalı).
  Emülatörde soğuk dokunuş isteği: profilsiz ortanca ~88 ms, profille
  ~109 ms; fark gürültü içinde, kazanç ölçülemedi. Asıl fark derleme
  tipinde: debug (hata ayıklanabilir) derlemede soğuk dokunuş 280-380 ms,
  hata ayıklanamaz derlemede ~90 ms. Gerçek saatte (daha yavaş işlemci)
  profilin etkisi ayrıca ölçülmeli.

### 7.8 Öğe başına yazı boyutu, hap düğme, kartsız değer

- Yazı boyutu 6 kademe: En küçük 0.7, Çok küçük 0.8, Küçük 0.9, Normal 1.0,
  Büyük 1.15, Çok büyük 1.3. Tile, satır (`textSize`) ve öğe
  (`ValueItem.textSize`, `ButtonItem.textSize`) seviyesinde; etkin boyut
  öğe → satır → tile sırasıyla ilk tanımlı olan. Editörde "Tile ile aynı" /
  "Satır ile aynı" seçenekleri null'dur.
- Değer satırının yüksekliği en büyük yazılı öğesine göre; her değer kendi
  boyutunda çizilir ("25.4°" büyük, "83%" küçük olabilir).
- `ValueRow.card`: yuvarlatılmış (hap biçimli) kart arka planı açık/kapalı.
- `ButtonRow.style`: `SQUARE` (kare, simge üstte) ya da `PILL` (48dp yüksek
  hap, simge solda, etiket iki satıra kadar; satır genişliği haplar
  arasında paylaşılır, 64-150dp). Uzun etiketler için.
- Yuvarlak ekrana sığdırma hesabı hap uçlarını (yarım daire) ve her satırın
  kendi ölçeğini hesaba katar.
- Emülatörde doğrulandı: en küçük yazıyla 5 oda iklimi + tam genişlik hap
  düğme tek tile'a sığıyor.

### 7.9 Önizleme = cihaz

Tile çizimi `:shared`'a taşındı (`TileLayout.kt`, `TileResources`).
Telefon önizlemesi artık Compose taklidi değil: aynı `LayoutElement`
`androidx.wear.tiles:tiles-renderer` ile 226dp'lik sanal ekrana çizilip
önizleme kutusuna ölçekleniyor. Editör modunda her satır `sel:<satır>`
kimlikli tıklanabilir sarmalayıcıya alınır; dokunuş `LoadAction` olarak
çiziciden geri gelir ve satırı seçer, seçili satır vurgu renginde
çerçevelenir.

Doğrulama: aynı config saat emülatöründe ve telefon önizlemesinde
çizildi; satır yapısı, kart biçimleri, düğme boyutları ve footer birebir
aynı çıktı (değerler farklıydı, çünkü saat sahte sunucuya bağlıydı).

Kalan tek fark yazı tipi: çizim motoru aynı, ama yazı tipi cihazın
sistem yazı tipidir (saatte One UI, telefonda Roboto). Metin genişliği
bu yüzden birkaç piksel oynayabilir.

### 7.10 Editör: tuval + denetçi

Editör ekranı sabit bölgelere ayrıldı; önizleme kaydırmayla kaybolmuyor:

- Üstte tile sekmeleri, altında **Tile / Detay ekranı** seçici.
- Ortada **tuval**: önizleme + tek satırlık, yatay kaydırılan satır
  şeridi. Saate sığmayan satırlar şeritte `⚠` ile işaretlenir. Şeridin
  sağında sabit `+ Ekle` menüsü (satır tipleri, cihazdan ekle, şablonlar).
- Altında **denetçi**: yalnızca seçili satırın ayarları kaydırılır; tile
  geneli ayarlar (yazı boyutu, vurgu rengi, tile'ı sil) katlanabilir
  "Tile ayarları" bölümünde.
- En altta sabit **Saate gönder** çubuğu.

### 7.11 Kaydırmalı detay ekranı

Her tile'ın, tile düzeninden bağımsız ikinci bir satır listesi var:
`TileConfig.detail`. Sığma sınırı yoktur, kaydırılır.

- Saatte `DetailActivity` (Compose for Wear OS, `ScalingLazyColumn`)
  çizer. **Tile'lar yine ProtoLayout'tur**; Compose yalnızca bu ekranda.
- Çizim kodu `:shared/detail/DetailScreen.kt`'te: saat ve telefon
  önizlemesi aynı composable'ı kullanır, yani §7.9'daki "önizleme =
  cihaz" garantisi detay ekranı için de geçerli.
- İçerik aynı `TileContent.from()` üreticisinden gelir; değer biçimleme,
  simge çözümü, yazı ölçeği ve aktiflik kuralları tile ile birebir aynı.
- Detay ekranı `ActionType.OPEN_DETAIL` aksiyonlu bir düğmeden açılır.
  Bu düğme entity gerektirmez, servis çağırmaz; ProtoLayout'ta
  `LaunchAction` taşır. Tile'ın **kök öğesine** bağlanan tıklama Wear
  tarafından yutuluyor (emülatörde denendi, hiç tetiklenmedi), bu yüzden
  açık bir düğme kullanılıyor.
- Detay ekranındaki dokunuşlar tile ile aynı yolu izler: optimistik
  durum + `ServiceCallWorker`.
- Değerler `TileConfig.entityIds`'e detay satırları da eklendiği için
  aynı tek template çağrısıyla gelir.

### 7.12 Editör düzeni: küçülen önizleme + satır kartları

Dört konsept karşılaştırıldı (doğrudan tuval, küçülen önizleme, anahat
editörü, çalışma tezgahı); seçilen B+C birleşimi.

- **Tuval** ekranın üstünde, kaydırmaya göre küçülür: boştayken 204dp
  (önizleme 168dp), gövde kaydırılınca 86dp'lik sabit şeride iner
  (önizleme 64dp). Küçülmüş önizlemeye dokunmak başa döndürür.
  Oran `bodyScroll.value / canvasCollapseDistance` ile hesaplanır.
- Tuvalin sağında yüzey seçici (Tile / Detay), satır ekleme düğmesi ve
  sığma özeti durur.
- **Gövde** tam genişlik satır kartları: üstte satırın adı, altında
  saatte gerçekten gösterdiği değer (`TileContent`'ten, biçimlenmiş).
  Saate sığmayan kart uyarı ikonu alır.
- Karta dokunmak ayarlarını kartın içinde açar (`RowPanel` kendi
  çerçevesini çizmez). Ayrı denetçi bölgesi ve "satır seçin" boş durumu
  yoktur.

Neden: önizleme + ayrı satır şeridi dikey yığıldığında tuval ekranın
yarısını kaplıyordu. Bu düzende önizleme hiç kaybolmuyor ama ayarlara
geçince kendiliğinden yer açıyor; satır kartları detay ekranının 12
satırında da okunur kalıyor.
