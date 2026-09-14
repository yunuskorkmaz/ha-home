package dev.yunuskorkmaz.evtile.shared.config

import kotlinx.serialization.Serializable

// Telefon ile saat arasında taşınan tek yapılandırma. Alan adları JSON
// şemasıdır; yeniden adlandırma eski config'leri okunamaz yapar.
@Serializable
data class TileConfig(
    val version: Int = 1,
    val connection: Connection,
    val header: List<HeaderItem> = emptyList(),
    val buttons: List<ButtonItem> = emptyList(),
    val footer: FooterItem? = null,
    val accentColor: String = "#854F0B",
    val refreshMinutes: Int = 15,
) {
    // Dışa aktarma ve saatteki DataStore kopyası token taşımaz.
    fun withoutToken(): TileConfig = copy(connection = connection.copy(token = ""))

    companion object {
        const val MAX_HEADER_ITEMS = 2
        const val MAX_BUTTONS = 6
    }
}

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
    val mode: FooterMode,
    val prefix: String = "",
)

enum class ActionType { AUTO, TOGGLE, TURN_ON, TURN_OFF, PRESS }

enum class FooterMode { LAST_CHANGED, STATE }
