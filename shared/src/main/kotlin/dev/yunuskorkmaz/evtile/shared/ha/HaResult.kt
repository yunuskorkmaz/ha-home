package dev.yunuskorkmaz.evtile.shared.ha

// Ağ katmanı exception fırlatmaz; her çağrı bunlardan birini döner.
sealed interface HaResult<out T> {
    data class Success<T>(val value: T, val address: AddressKind) : HaResult<T>
    data class Failure(val error: HaError) : HaResult<Nothing>
}

sealed interface HaError {
    // Hiçbir adres girilmemiş ya da girilenler URL olarak geçersiz.
    data object NotConfigured : HaError

    // Sunucuya ulaşıldı, token reddedildi.
    data object Unauthorized : HaError

    // Sunucuya ulaşıldı, 2xx dışı bir kod döndü.
    data class Http(val code: Int) : HaError

    // Süre doldu. Adres fallback'i tetikler.
    data object Timeout : HaError

    // Bağlantı kurulamadı (DNS, reddedilen port, TLS...). Adres fallback'i tetikler.
    data object Unreachable : HaError

    // Yanıt beklenen biçimde değil.
    data object InvalidResponse : HaError
}

enum class AddressKind { INTERNAL, EXTERNAL }

inline fun <T, R> HaResult<T>.map(transform: (T) -> R): HaResult<R> = when (this) {
    is HaResult.Success -> HaResult.Success(transform(value), address)
    is HaResult.Failure -> this
}
