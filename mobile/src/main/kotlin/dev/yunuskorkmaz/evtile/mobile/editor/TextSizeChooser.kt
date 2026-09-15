package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.shared.config.TextSize

// Yazı boyutu seçimi. inheritLabel null değilse listenin başında "üst seviyeden al"
// seçeneği (null) bulunur; tile seviyesinde yoktur. Her seçenek kendi boyutunda yazılır.
@Composable
fun TextSizeChooser(label: String, selected: TextSize?, inheritLabel: String?, onSelect: (TextSize?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(selected?.let { textSizeName(it) } ?: inheritLabel.orEmpty())
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (inheritLabel != null) {
                    DropdownMenuItem(text = { Text(inheritLabel) }, onClick = {
                        onSelect(null)
                        expanded = false
                    })
                }
                TextSize.entries.forEach { size ->
                    DropdownMenuItem(
                        text = { Text(textSizeName(size), fontSize = (BASE_SP * size.scale).sp) },
                        onClick = {
                            onSelect(size)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private const val BASE_SP = 16f

@Composable
fun textSizeName(size: TextSize): String = stringResource(
    when (size) {
        TextSize.XXSMALL -> R.string.text_size_xxsmall
        TextSize.XSMALL -> R.string.text_size_xsmall
        TextSize.SMALL -> R.string.text_size_small
        TextSize.NORMAL -> R.string.text_size_normal
        TextSize.LARGE -> R.string.text_size_large
        TextSize.XLARGE -> R.string.text_size_xlarge
    },
)
