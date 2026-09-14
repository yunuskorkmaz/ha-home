package dev.yunuskorkmaz.evtile.mobile.datalayer

import dev.yunuskorkmaz.evtile.shared.config.TileConfig

enum class SendResult {
    // Saat config'i kaydetti ve onay gönderdi.
    DELIVERED,

    // Data Layer item'ı tuttu ama saat onay vermedi (bağlı değil ya da geç kaldı);
    // saat bağlanınca uygulanır.
    QUEUED,

    // Data Layer'a yazılamadı (ör. telefonda Wear OS uygulaması yok).
    FAILED,
}

fun interface ConfigSender {
    suspend fun send(config: TileConfig): SendResult
}
