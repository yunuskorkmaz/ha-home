package dev.yunuskorkmaz.evtile.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.shared.ha.HaError

@Composable
fun haErrorText(error: HaError): String = when (error) {
    HaError.Unauthorized -> stringResource(R.string.check_unauthorized)
    HaError.Timeout -> stringResource(R.string.check_timeout)
    HaError.Unreachable -> stringResource(R.string.check_unreachable)
    HaError.InvalidResponse -> stringResource(R.string.check_invalid_response)
    HaError.NotConfigured -> stringResource(R.string.check_skipped)
    is HaError.Http -> stringResource(R.string.check_http, error.code)
}
