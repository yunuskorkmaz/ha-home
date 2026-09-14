package dev.yunuskorkmaz.evtile.mobile.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.mobile.ui.theme.EvTileTheme
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import kotlinx.coroutines.launch

@Composable
fun ConnectionScreen(
    viewModel: ConnectionViewModel,
    footer: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.connection_saved)
    val saveFailedMessage = stringResource(R.string.connection_save_failed)

    LaunchedEffect(state.saveState) {
        when (state.saveState) {
            SaveState.SAVED -> snackbarHostState.showSnackbar(savedMessage)
            SaveState.FAILED -> snackbarHostState.showSnackbar(saveFailedMessage)
            else -> Unit
        }
    }

    ConnectionContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onInternalUrlChange = viewModel::onInternalUrlChange,
        onExternalUrlChange = viewModel::onExternalUrlChange,
        onTokenChange = viewModel::onTokenChange,
        onTokenVisibilityToggle = viewModel::onTokenVisibilityToggle,
        onCheck = viewModel::onCheck,
        onSave = viewModel::onSave,
        footer = footer,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionContent(
    state: ConnectionUiState,
    snackbarHostState: SnackbarHostState,
    onInternalUrlChange: (String) -> Unit,
    onExternalUrlChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onTokenVisibilityToggle: () -> Unit,
    onCheck: () -> Unit,
    onSave: () -> Unit,
    footer: @Composable () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.connection_title)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (!state.loaded) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
        ) {
            UrlField(
                value = state.internalUrl,
                onValueChange = onInternalUrlChange,
                label = stringResource(R.string.connection_internal_url),
                hint = stringResource(R.string.connection_internal_url_hint),
                error = state.validation.internalUrlError?.let { urlErrorText(it) }
                    ?: if (state.validation.noAddress) stringResource(R.string.connection_error_no_address) else null,
            )
            UrlField(
                value = state.externalUrl,
                onValueChange = onExternalUrlChange,
                label = stringResource(R.string.connection_external_url),
                hint = stringResource(R.string.connection_external_url_hint),
                error = state.validation.externalUrlError?.let { urlErrorText(it) },
            )
            TokenField(
                value = state.token,
                visible = state.tokenVisible,
                missing = state.validation.tokenMissing,
                onValueChange = onTokenChange,
                onVisibilityToggle = onTokenVisibilityToggle,
            )

            Spacer(Modifier.height(Dimens.inlineSpacing))

            OutlinedButton(
                onClick = onCheck,
                enabled = !state.isChecking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.connection_test))
            }
            CheckRow(stringResource(R.string.check_internal), state.internalCheck)
            CheckRow(stringResource(R.string.check_external), state.externalCheck)

            Spacer(Modifier.height(Dimens.sectionSpacing))

            Button(
                onClick = onSave,
                enabled = state.saveState != SaveState.SAVING,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.connection_save))
            }

            Spacer(Modifier.height(Dimens.sectionSpacing))

            footer()
        }
    }
}

@Composable
private fun UrlField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    hint: String,
    error: String?,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(hint) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TokenField(
    value: String,
    visible: Boolean,
    missing: Boolean,
    onValueChange: (String) -> Unit,
    onVisibilityToggle: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(R.string.connection_token)) },
            isError = missing,
            supportingText = if (missing) {
                { Text(stringResource(R.string.connection_error_token_missing)) }
            } else {
                null
            },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
            TextButton(
                onClick = {
                    scope.launch {
                        val text = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)?.text?.toString()
                        if (!text.isNullOrBlank()) onValueChange(text.trim())
                    }
                },
            ) {
                Text(stringResource(R.string.connection_token_paste))
            }
            TextButton(onClick = onVisibilityToggle) {
                Text(
                    stringResource(if (visible) R.string.connection_token_hide else R.string.connection_token_show),
                )
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, check: CheckState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        when (check) {
            CheckState.Idle -> Unit
            CheckState.Running -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.progressIndicatorSize),
                    strokeWidth = Dimens.progressIndicatorStroke,
                )
                Text(stringResource(R.string.check_running), style = MaterialTheme.typography.bodyMedium)
            }
            CheckState.Skipped -> Text(
                stringResource(R.string.check_skipped),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is CheckState.Success -> Text(
                stringResource(R.string.check_success, check.version, check.latencyMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            is CheckState.Failed -> Text(
                haErrorText(check.error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun urlErrorText(error: UrlError): String = when (error) {
    UrlError.INVALID -> stringResource(R.string.connection_error_invalid_url)
    UrlError.HTTPS_REQUIRED -> stringResource(R.string.connection_error_https_required)
}

@Composable
private fun haErrorText(error: HaError): String = when (error) {
    HaError.Unauthorized -> stringResource(R.string.check_unauthorized)
    HaError.Timeout -> stringResource(R.string.check_timeout)
    HaError.Unreachable -> stringResource(R.string.check_unreachable)
    HaError.InvalidResponse -> stringResource(R.string.check_invalid_response)
    HaError.NotConfigured -> stringResource(R.string.check_skipped)
    is HaError.Http -> stringResource(R.string.check_http, error.code)
}

@Preview(showBackground = true)
@Composable
private fun ConnectionContentPreview() {
    EvTileTheme {
        ConnectionContent(
            state = ConnectionUiState(
                loaded = true,
                internalUrl = "http://192.168.1.10:8123",
                externalUrl = "http://ha.example.com",
                token = "abc",
                validation = ConnectionValidation(externalUrlError = UrlError.HTTPS_REQUIRED),
                internalCheck = CheckState.Success("2026.9.1", 42),
                externalCheck = CheckState.Failed(HaError.Unauthorized),
            ),
            snackbarHostState = SnackbarHostState(),
            onInternalUrlChange = {},
            onExternalUrlChange = {},
            onTokenChange = {},
            onTokenVisibilityToggle = {},
            onCheck = {},
            onSave = {},
            footer = {},
        )
    }
}
