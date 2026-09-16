package dev.yunuskorkmaz.evtile.shared.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Telefon ile saat arasında taşınan yapılandırma (düzen v2, SPEC §7). Alan ve
// "type" adları JSON şemasıdır; yeniden adlandırma kayıtlı config'leri bozar.
@Serializable
data class AppConfig(
    val version: Int = CURRENT_VERSION,
    val connection: Connection,
    val tiles: List<TileConfig> = listOf(TileConfig()),
    val refreshMinutes: Int = 15,
) {
    // Dışa aktarma ve saatteki DataStore kopyası token taşımaz.
    fun withoutToken(): AppConfig = copy(connection = connection.copy(token = ""))

    fun tile(index: Int): TileConfig? = tiles.getOrNull(index)

    companion object {
        const val CURRENT_VERSION = 2
        const val MAX_TILES = 3
    }
}

// Tek bir tile'ın düzeni: üstten alta satırlar.
@Serializable
data class TileConfig(
    val rows: List<TileRow> = emptyList(),
    val accentColor: String = DEFAULT_ACCENT,
    // Tile'daki tüm yazıların ölçeği; küçültünce ekrana daha çok satır sığar.
    val textSize: TextSize = TextSize.NORMAL,
    // Tile'a dokununca açılan kaydırmalı ekranın satırları. Boşsa tile dokunulduğunda
    // hiçbir şey açılmaz. Aynı satır tipleri kullanılır, sığma sınırı yoktur.
    val detail: List<TileRow> = emptyList(),
) {
    // Detay ekranını, tile çiziminde kullanılan aynı içerik üreticisine verebilmek için.
    fun asDetailTile(): TileConfig = copy(rows = detail, detail = emptyList())

    companion object {
        const val DEFAULT_ACCENT = "#854F0B"

        // Değer ve düğme satırında en fazla öğe.
        const val MAX_ROW_ITEMS = 3

        // Saatte (226dp, 10-11sp) ölçülen sığma sınırları; aşan etiket "…" ile kesilir
        // ya da kelime ortasından bölünür. Düğme etiketi en fazla iki satırdır.
        const val LABEL_MAX_WORD_LENGTH = 9
        const val BUTTON_LABEL_MAX_LENGTH = 16
        const val ROW_LABEL_MAX_LENGTH = 9
    }
}

@Serializable
sealed interface TileRow

// Tek etiket altında 1-3 değer: "Salon 25.4° 36%". Etiket boşsa değerler ortalanır.
@Serializable
@SerialName("values")
data class ValueRow(
    val label: String = "",
    val values: List<ValueItem> = emptyList(),
    // null: tile'ın yazı boyutu. Öğedeki boyut bunu da ezer.
    val textSize: TextSize? = null,
    // Yuvarlatılmış kart arka planı; kapalıyken değerler düz çizilir.
    val card: Boolean = true,
) : TileRow

@Serializable
data class ValueItem(
    // Boş: şablondan gelen, henüz seçilmemiş yer; saatte çizilmez.
    val entityId: String = "",
    val decimals: Int = 1,
    val unit: UnitStyle = UnitStyle.SHORT,
    val textSize: TextSize? = null,
)

// FULL "25.4 °C", SHORT "25.4°", NONE "25.4"
enum class UnitStyle { FULL, SHORT, NONE }

// Tek büyük değer, altında küçük etiket: "21.5°" / "Dışarısı".
@Serializable
@SerialName("big_value")
data class BigValueRow(
    val label: String = "",
    val value: ValueItem = ValueItem(),
    val textSize: TextSize? = null,
) : TileRow

// Sabit başlık metni: "Salon", "Işıklar".
@Serializable
@SerialName("title")
data class TitleRow(val text: String = "", val textSize: TextSize? = null) : TileRow

@Serializable
@SerialName("buttons")
data class ButtonRow(
    val buttons: List<ButtonItem> = emptyList(),
    val style: ButtonStyle = ButtonStyle.SQUARE,
    val textSize: TextSize? = null,
    // null: stilin varsayılanı (SQUARE → TOP, PILL → START).
    val iconPosition: IconPosition? = null,
) : TileRow {
    val effectiveIconPosition: IconPosition
        get() = iconPosition ?: if (style == ButtonStyle.PILL) IconPosition.START else IconPosition.TOP
}

// SQUARE: kare düğme, simge üstte. PILL: geniş hap, simge solda etiket yanında
// (uzun etiketler için; satırda 1-3 hap satır genişliğini paylaşır).
enum class ButtonStyle { SQUARE, PILL }

@Serializable
data class ButtonItem(
    val entityId: String = "",
    val label: String = "",
    val action: ActionType = ActionType.AUTO,
    val icon: TileIcon = TileIcon.AUTO,
    val textSize: TextSize? = null,
)

// Yazı ölçeği. Düğme boyutu (dokunma hedefi) ölçekten etkilenmez.
// Etkin boyut: öğe → satır → tile (ilk tanımlı olan).
enum class TextSize(val scale: Float) {
    XXSMALL(0.7f),
    XSMALL(0.8f),
    SMALL(0.9f),
    NORMAL(1f),
    LARGE(1.15f),
    XLARGE(1.3f),
}

// Düğme simgesi. AUTO entity domain'inden seçilir, NONE simgesiz (etiket iki satır).
enum class TileIcon {
    AUTO,
    NONE,

    // Aydınlatma ailesi: aynı domain'deki farklı lambaları ayırt etmek için.
    LIGHT,
    FLOOR_LAMP,
    TABLE_LAMP,
    CEILING_LIGHT,
    WALL_LIGHT,
    LED_STRIP,
    SPOTLIGHT,
    NIGHT_LIGHT,

    POWER,
    FAN,
    BLINDS,
    LOCK,
    DOOR,
    SCENE,
    PLAY,
    TV,
    SPEAKER,
    BUTTON,
    HOME,
}

// Düğmede simgenin yeri. Varsayılan stile göre seçilir: kare düğmede TOP,
// hapta START. ONLY etiketi çizmez (dar hapta okunabilirlik için); etiket
// erişilebilirlik açıklaması olarak kalır.
enum class IconPosition { TOP, START, ONLY }

@Serializable
@SerialName("text")
data class TextRow(
    val entityId: String = "",
    val mode: TextMode = TextMode.LAST_CHANGED,
    val prefix: String = "",
    val textSize: TextSize? = null,
) : TileRow

@Serializable
data class Connection(
    val internalUrl: String,
    val externalUrl: String,
    val token: String,
) {
    // Varsayılan data class toString'i token'ı düz basar; config
    // loglandığında token loga düşmesin.
    override fun toString(): String =
        "Connection(internalUrl=$internalUrl, externalUrl=$externalUrl, token=${if (token.isEmpty()) "" else "***"})"
}

// OPEN_DETAIL entity gerektirmez: düğme servis çağırmaz, detay ekranını açar.
enum class ActionType { AUTO, TOGGLE, TURN_ON, TURN_OFF, PRESS, OPEN_DETAIL }

enum class TextMode { LAST_CHANGED, STATE }

// Satırdaki doldurulmuş entity id'leri (boş yerler hariç).
val TileRow.entityIds: List<String>
    get() = when (this) {
        is ValueRow -> values.map { it.entityId }
        is BigValueRow -> listOf(value.entityId)
        is ButtonRow -> buttons.map { it.entityId }
        is TextRow -> listOf(entityId)
        is TitleRow -> emptyList()
    }.filter { it.isNotEmpty() }

val TileConfig.entityIds: List<String>
    get() = (rows + detail).flatMap { it.entityIds }.distinct()
