package dev.yunuskorkmaz.evtile.mobile.datalayer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens

@Composable
fun SendToWatchSection(viewModel: SendToWatchViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        FilledTonalButton(
            onClick = viewModel::onSend,
            enabled = state != SendState.SENDING,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.send_to_watch))
        }
        val message = when (state) {
            SendState.IDLE -> null
            SendState.SENDING -> stringResource(R.string.send_sending)
            SendState.DELIVERED -> stringResource(R.string.send_delivered)
            SendState.QUEUED -> stringResource(R.string.send_queued)
            SendState.FAILED -> stringResource(R.string.send_failed)
            SendState.NO_CONNECTION -> stringResource(R.string.send_no_connection)
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = when (state) {
                    SendState.DELIVERED -> MaterialTheme.colorScheme.primary
                    SendState.FAILED, SendState.NO_CONNECTION -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
