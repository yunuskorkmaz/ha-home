package dev.yunuskorkmaz.evtile.shared.datalayer

// Telefon ile saat arasındaki Data Layer sözleşmesi. İki taraf da yolları
// ve anahtarları buradan okur; birinde değişip diğerinde değişmezse veri
// sessizce kaybolur.
object DataLayerProtocol {

    // DataItem: telefon yazar, saat onDataChanged ile okur.
    const val CONFIG_PATH = "/config"
    const val KEY_CONFIG_JSON = "json"

    // Her gönderimde değişir. Data Layer içeriği aynı kalan item için
    // onDataChanged çağırmaz; aynı config'in yeniden gönderilebilmesi için şart.
    const val KEY_SENT_AT = "sentAt"

    // Message: saat config'i yazdıktan sonra kaynak düğüme gönderir.
    const val CONFIG_ACK_PATH = "/config-ack"

    fun encodeAck(sentAt: Long): ByteArray = sentAt.toString().toByteArray(Charsets.UTF_8)

    fun decodeAck(payload: ByteArray): Long? = String(payload, Charsets.UTF_8).toLongOrNull()
}
