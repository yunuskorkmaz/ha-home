package dev.yunuskorkmaz.evtile.mobile

import android.app.Application
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionRepository
import dev.yunuskorkmaz.evtile.shared.secure.SecretStore
import okhttp3.OkHttpClient

// Uygulama ömrü boyunca tek örnek olması gereken bağımlılıklar.
class EvTileApp : Application() {

    // Bağlantı havuzu tüm HaClient örnekleri arasında paylaşılır.
    val httpClient: OkHttpClient by lazy { OkHttpClient() }

    val connectionRepository: ConnectionRepository by lazy {
        ConnectionRepository(this, SecretStore(this))
    }
}
