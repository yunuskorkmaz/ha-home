package dev.yunuskorkmaz.evtile.wear.net

import okhttp3.OkHttpClient

// Süreç başına tek bağlantı havuzu. Tile durumu değil; yalnızca soket yeniden
// kullanımı için. Zaman aşımlarını HaClient kendi kopyasında ayarlar.
object WearHttp {
    val client: OkHttpClient by lazy { OkHttpClient() }
}
