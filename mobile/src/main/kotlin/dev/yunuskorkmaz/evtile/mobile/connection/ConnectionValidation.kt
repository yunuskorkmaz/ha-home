package dev.yunuskorkmaz.evtile.mobile.connection

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class UrlError { INVALID, HTTPS_REQUIRED }

data class ConnectionValidation(
    val internalUrlError: UrlError? = null,
    val externalUrlError: UrlError? = null,
    val noAddress: Boolean = false,
    val tokenMissing: Boolean = false,
) {
    val isValid: Boolean
        get() = internalUrlError == null && externalUrlError == null && !noAddress && !tokenMissing

    companion object {
        // Boş adres geçerlidir (o adres kullanılmaz), ama en az biri dolu olmalı.
        // Dış adres internetten geçtiği için yalnızca https kabul edilir.
        fun of(internalUrl: String, externalUrl: String, token: String): ConnectionValidation {
            val internal = internalUrl.trim()
            val external = externalUrl.trim()
            return ConnectionValidation(
                internalUrlError = urlError(internal, httpsOnly = false),
                externalUrlError = urlError(external, httpsOnly = true),
                noAddress = internal.isEmpty() && external.isEmpty(),
                tokenMissing = token.isBlank(),
            )
        }

        fun urlError(url: String, httpsOnly: Boolean): UrlError? {
            if (url.isEmpty()) return null
            val parsed = url.toHttpUrlOrNull() ?: return UrlError.INVALID
            if (parsed.host.isEmpty()) return UrlError.INVALID
            if (httpsOnly && !parsed.isHttps) return UrlError.HTTPS_REQUIRED
            return null
        }
    }
}
