package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.ha.ServiceCall

// Dokunuşta ağ cevabı beklenmeden düğmenin hemen alacağı görünüm.
object OptimisticState {

    // toggle çevirir, turn_on/press açık gösterir (durumsuz sahne/buton için
    // kısa bir "basıldı" geri bildirimi; iş bitince gerçek duruma döner).
    fun expectedActive(call: ServiceCall, currentlyActive: Boolean): Boolean = when (call.service) {
        "toggle" -> !currentlyActive
        "turn_off" -> false
        else -> true
    }
}
